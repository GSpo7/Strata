package dev.cluvex.strata.core.plugin

import android.content.Context
import android.util.Log
import dev.cluvex.strata.BuildConfig
import dev.cluvex.strata.core.text.StgxParser
import dev.cluvex.strata.core.text.StgxRegistry
import kotlinx.serialization.Serializable
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.IOException
import java.util.UUID
import java.util.zip.ZipInputStream

enum class PluginError {
    INVALID_ARCHIVE,
    MISSING_MANIFEST,
    INVALID_MANIFEST,
    INVALID_CONFIG,
    INVALID_SIGNATURE,
    EXISTS,
    UNSAFE_PATH,
    TOO_LARGE,
    IO,
    SIGNER_CHANGED,
    UNSUPPORTED_API,
    NOT_FOUND,
}

class PluginException(val error: PluginError, cause: Throwable? = null) : IOException(error.name, cause)

@Serializable
data class PluginMeta(
    val signerKind: String,
    val signerPublicKey: String? = null,
    val signerFingerprint: String? = null,
    val installedAt: Long,
)

data class InstalledPlugin(
    val manifest: PluginManifest,
    val dir: File,
    val enabled: Boolean,
    val signer: PluginSigner,
    val texts: Map<String, String>,
    val ui: PluginUi?,
    val actions: PluginActions,
    val installedAt: Long,
    val hasCode: Boolean,
) {
    val id: String get() = manifest.id

    val capabilities: List<String>
        get() = buildList {
            if (texts.isNotEmpty()) add("text")
            if (ui != null) add("ui")
            if (actions.open.isNotEmpty() || actions.archives.isNotEmpty()) add("open")
            if (hasCode) add("code")
        }
}

sealed interface PluginPreview {
    data class Invalid(val error: PluginError) : PluginPreview

    data class Ready(
        val manifest: PluginManifest,
        val signer: PluginSigner,
        val installed: InstalledPlugin?,
        val texts: Map<String, String>,
        val ui: PluginUi?,
        val actions: PluginActions,
        val signerChanged: Boolean,
        val hasCode: Boolean,
        val icon: File? = null,
        val previewImages: List<File> = emptyList(),
        val previewVideos: List<File> = emptyList(),
    ) : PluginPreview
}

object PluginStore {
    private const val MAX_ARCHIVE_BYTES = 64L * 1024 * 1024
    private const val MAX_EXTRACTED_BYTES = 256L * 1024 * 1024
    private const val MAX_MANIFEST_BYTES = 256L * 1024
    private const val MAX_CONFIG_BYTES = 2L * 1024 * 1024
    private const val MAX_ENTRIES = 2000
    private const val PLUGIN_DIR = "plugins"
    private const val GRAMMAR_DIR = "stgx_extensions"
    private const val DISABLED = ".disabled"
    private const val META = ".plugin-meta"
    private const val CODE_JAR = "classes.jar"
    private const val RAW_CODE = "classes.dex"

    fun pluginsDir(context: Context): File = File(context.filesDir, PLUGIN_DIR)

    fun dataDir(context: Context, pluginId: String): File = File(context.filesDir, "plugin-data/$pluginId")

    fun list(context: Context): List<InstalledPlugin> {
        val dirs = pluginsDir(context).listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") }
            .orEmpty()
        return dirs.mapNotNull { readInstalled(it) }
            .sortedBy { it.manifest.name.lowercase() }
    }

    fun find(context: Context, id: String): InstalledPlugin? =
        readInstalled(File(pluginsDir(context), id))

    fun preview(context: Context, source: File): PluginPreview {
        if (!source.isFile) return PluginPreview.Invalid(PluginError.INVALID_ARCHIVE)
        if (source.length() > MAX_ARCHIVE_BYTES) return PluginPreview.Invalid(PluginError.TOO_LARGE)
        val staging = File(pluginsDir(context), ".preview-${UUID.randomUUID()}")
        return try {
            extract(source, staging)
            val root = locateRoot(staging) ?: return PluginPreview.Invalid(PluginError.MISSING_MANIFEST)
            val parsed = readPackage(root)
            val installed = File(pluginsDir(context), parsed.manifest.id).takeIf { it.isDirectory }?.let { readInstalled(it) }
            val changed = installed != null && !sameSigner(installed.signer, parsed.signer)
            val media = stagePreviewMedia(context, root, parsed.manifest)
            PluginPreview.Ready(
                manifest = parsed.manifest,
                signer = parsed.signer,
                installed = installed,
                texts = parsed.texts,
                ui = parsed.ui,
                actions = parsed.actions,
                signerChanged = changed,
                hasCode = File(root, RAW_CODE).isFile || File(root, CODE_JAR).isFile,
                icon = media.first,
                previewImages = media.second,
                previewVideos = media.third,
            )
        } catch (e: PluginException) {
            PluginPreview.Invalid(e.error)
        } catch (e: Throwable) {
            Log.w("PluginStore", "preview failed", e)
            PluginPreview.Invalid(PluginError.INVALID_ARCHIVE)
        } finally {
            staging.deleteRecursively()
        }
    }

    private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp")
    private val videoExtensions = setOf("mp4", "webm", "mkv", "mov", "m4v", "3gp")

    private fun resolveAsset(root: File, path: String): File? {
        val file = File(root, path)
        val rootPath = root.canonicalPath
        val pathCanonical = file.canonicalPath
        if (pathCanonical != rootPath && !pathCanonical.startsWith(rootPath + File.separator)) return null
        return file.takeIf { it.isFile }
    }

    private fun bundledIcon(root: File, manifest: PluginManifest): File? {
        manifest.icon?.let { path -> resolveAsset(root, path)?.let { return it } }
        return root.listFiles()?.filter { it.isFile && it.nameWithoutExtension.equals("icon", ignoreCase = true) && it.extension.lowercase() in imageExtensions }
            ?.sortedBy { it.name.length }
            ?.firstOrNull()
    }

    private fun previewCandidates(root: File): Pair<List<File>, List<File>> {
        val images = ArrayList<File>()
        val videos = ArrayList<File>()
        root.walkTopDown().filter { it.isFile }.forEach { file ->
            val relative = file.relativeTo(root).invariantSeparatorsPath
            val name = file.name.lowercase()
            val isPreview = relative.startsWith("preview/") || name.startsWith("preview")
            if (!isPreview) return@forEach
            when (file.extension.lowercase()) {
                in imageExtensions -> images += file
                in videoExtensions -> videos += file
            }
        }
        return images.sortedBy { it.name.lowercase() } to videos.sortedBy { it.name.lowercase() }
    }

    private fun stagePreviewMedia(context: Context, root: File, manifest: PluginManifest): Triple<File?, List<File>, List<File>> {
        val cacheRoot = File(context.cacheDir, "plugin-preview")
        cacheRoot.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
        val target = File(cacheRoot, UUID.randomUUID().toString()).apply { mkdirs() }
        fun copy(file: File, name: String): File? = runCatching {
            val out = File(target, name)
            out.parentFile?.mkdirs()
            file.inputStream().use { input -> out.outputStream().use { input.copyTo(it, 256 * 1024) } }
            out
        }.getOrNull()
        val icon = bundledIcon(root, manifest)?.let { copy(it, "icon." + it.extension.lowercase()) }
        val defaults = previewCandidates(root)
        val images = (manifest.previewImages.mapNotNull { resolveAsset(root, it) }.ifEmpty { defaults.first })
        val videos = (manifest.previewVideos.mapNotNull { resolveAsset(root, it) }.ifEmpty { defaults.second })
        val stagedImages = images.mapIndexedNotNull { index, file -> copy(file, "image-$index." + file.extension.lowercase()) }
        val stagedVideos = videos.mapIndexedNotNull { index, file -> copy(file, "video-$index." + file.extension.lowercase()) }
        return Triple(icon, stagedImages, stagedVideos)
    }

    fun install(context: Context, source: File, replace: Boolean): InstalledPlugin {
        if (!source.isFile) throw PluginException(PluginError.INVALID_ARCHIVE)
        if (source.length() > MAX_ARCHIVE_BYTES) throw PluginException(PluginError.TOO_LARGE)
        val plugins = pluginsDir(context).apply { mkdirs() }
        val staging = File(plugins, ".staging-${UUID.randomUUID()}")
        try {
            extract(source, staging)
            val root = locateRoot(staging) ?: throw PluginException(PluginError.MISSING_MANIFEST)
            val parsed = readPackage(root)
            val dest = File(plugins, parsed.manifest.id)
            val existing = if (dest.exists()) readInstalled(dest) else null
            if (existing != null && !replace) throw PluginException(PluginError.EXISTS)
            if (existing != null && !sameSigner(existing.signer, parsed.signer)) {
                throw PluginException(PluginError.SIGNER_CHANGED)
            }
            if (File(root, RAW_CODE).isFile) {
                runCatching { writeCodeJar(File(root, RAW_CODE), File(root, CODE_JAR)) }
                    .onFailure { throw PluginException(PluginError.INVALID_ARCHIVE, it) }
            }
            if (File(root, CODE_JAR).isFile) File(root, CODE_JAR).setReadOnly()
            val backup = if (dest.exists()) File(plugins, ".old-${parsed.manifest.id}-${UUID.randomUUID()}") else null
            if (backup != null && !dest.renameTo(backup)) throw PluginException(PluginError.IO)
            try {
                val moved = if (root == staging) {
                    staging.renameTo(dest)
                } else {
                    root.renameTo(dest)
                }
                if (!moved) throw PluginException(PluginError.IO)
            } catch (t: Throwable) {
                dest.deleteRecursively()
                backup?.renameTo(dest)
                throw t
            }
            backup?.deleteRecursively()
            if (root != staging) staging.deleteRecursively()
            writeMeta(
                dest,
                PluginMeta(
                    signerKind = parsed.signer.kind.name,
                    signerPublicKey = parsed.signer.publicKey,
                    signerFingerprint = parsed.signer.fingerprint,
                    installedAt = System.currentTimeMillis(),
                ),
            )
            removeGrammars(context, parsed.manifest.id)
            copyGrammars(context, parsed.manifest.id, dest)
            StgxRegistry.reload(context)
            PluginRuntime.reload(context)
            return readInstalled(dest) ?: throw PluginException(PluginError.INVALID_MANIFEST)
        } catch (e: PluginException) {
            throw e
        } catch (e: Throwable) {
            throw PluginException(PluginError.IO, e)
        } finally {
            if (staging.exists()) staging.deleteRecursively()
        }
    }

    fun uninstall(context: Context, id: String): List<String> {
        val dir = File(pluginsDir(context), id)
        if (dir.parentFile?.canonicalFile != pluginsDir(context).canonicalFile || !dir.isDirectory) {
            throw PluginException(PluginError.NOT_FOUND)
        }
        val installed = readInstalled(dir)
        val failures = ArrayList<String>()
        if (installed != null) {
            PluginRuntime.runUninstallHook(context, id)
            failures += PluginActionExecutor.runUninstallOperations(context, id, installed.manifest.preUninstall)
        }
        dir.deleteRecursively()
        dataDir(context, id).deleteRecursively()
        removeGrammars(context, id)
        StgxRegistry.reload(context)
        PluginRuntime.reload(context)
        return failures
    }

    fun setEnabled(context: Context, id: String, enabled: Boolean) {
        val dir = File(pluginsDir(context), id)
        if (!dir.isDirectory) return
        if (enabled) {
            File(dir, DISABLED).delete()
            removeGrammars(context, id)
            copyGrammars(context, id, dir)
        } else {
            File(dir, DISABLED).writeText("")
            removeGrammars(context, id)
        }
        StgxRegistry.reload(context)
        PluginRuntime.reload(context)
    }

    fun grammarsOwnedBy(context: Context, id: String): List<File> {
        val dir = File(context.filesDir, GRAMMAR_DIR)
        if (!dir.isDirectory) return emptyList()
        return dir.listFiles { file -> file.isFile && file.extension.equals("stgx", ignoreCase = true) }
            .orEmpty()
            .filter { file ->
                file.name.startsWith("${id}__") ||
                    runCatching { StgxParser.parse(file.readText()).getOrNull()?.plugin == id }.getOrDefault(false)
            }
    }

    private data class ParsedPackage(
        val manifest: PluginManifest,
        val signer: PluginSigner,
        val texts: Map<String, String>,
        val ui: PluginUi?,
        val actions: PluginActions,
    )

    private fun readPackage(root: File): ParsedPackage {
        val manifestFile = File(root, "manifest.json")
        if (!manifestFile.isFile) throw PluginException(PluginError.MISSING_MANIFEST)
        if (manifestFile.length() > MAX_MANIFEST_BYTES) throw PluginException(PluginError.TOO_LARGE)
        val manifest = try {
            PluginManifest.parse(readLimited(manifestFile, MAX_MANIFEST_BYTES))
        } catch (e: Throwable) {
            throw PluginException(PluginError.INVALID_MANIFEST, e)
        }
        if (manifest.minApp > BuildConfig.VERSION_CODE) {
            throw PluginException(PluginError.UNSUPPORTED_API)
        }
        val signer = try {
            PluginSignature.verify(root)
        } catch (e: Throwable) {
            throw PluginException(PluginError.INVALID_SIGNATURE, e)
        }
        val texts = parseConfig(root, "strings.json") { PluginJson.strings(it) } ?: emptyMap()
        val ui = parseConfig(root, "ui.json") { PluginJson.ui(it) }
        val actions = parseConfig(root, "actions.json") { PluginJson.actions(it) } ?: PluginActions()
        return ParsedPackage(manifest, signer, texts, ui, actions)
    }

    private fun <T> parseConfig(root: File, name: String, parser: (String) -> T): T? {
        val file = File(root, name)
        if (!file.isFile) return null
        if (file.length() > MAX_CONFIG_BYTES) throw PluginException(PluginError.TOO_LARGE)
        return try {
            parser(readLimited(file, MAX_CONFIG_BYTES))
        } catch (e: Throwable) {
            throw PluginException(PluginError.INVALID_CONFIG, e)
        }
    }

    private fun readLimited(file: File, max: Long): String {
        if (file.length() > max) throw PluginException(PluginError.TOO_LARGE)
        return file.readText()
    }

    private fun extract(source: File, dest: File) {
        if (!dest.mkdirs() && !dest.isDirectory) throw PluginException(PluginError.IO)
        var entries = 0
        var total = 0L
        val base = dest.canonicalFile
        ZipInputStream(BufferedInputStream(FileInputStream(source))).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                entries++
                if (entries > MAX_ENTRIES) throw PluginException(PluginError.TOO_LARGE)
                val rawName = entry.name ?: throw PluginException(PluginError.UNSAFE_PATH)
                if (rawName.indexOf('\u0000') >= 0) throw PluginException(PluginError.UNSAFE_PATH)
                val normalized = rawName.replace('\\', '/')
                if (normalized.startsWith("/")) throw PluginException(PluginError.UNSAFE_PATH)
                val parts = normalized.split('/').filter { it.isNotEmpty() && it != "." }
                if (parts.isEmpty() || parts.any { it == ".." }) {
                    if (entry.isDirectory && parts.isEmpty()) continue
                    throw PluginException(PluginError.UNSAFE_PATH)
                }
                val target = File(dest, parts.joinToString("/"))
                if (!target.canonicalFile.path.startsWith(base.path + File.separator)) {
                    throw PluginException(PluginError.UNSAFE_PATH)
                }
                if (entry.isDirectory) {
                    target.mkdirs()
                } else {
                    target.parentFile?.mkdirs()
                    target.outputStream().use { output ->
                        val buffer = ByteArray(64 * 1024)
                        while (true) {
                            val read = zip.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_EXTRACTED_BYTES) throw PluginException(PluginError.TOO_LARGE)
                            output.write(buffer, 0, read)
                        }
                    }
                }
                zip.closeEntry()
            }
        }
    }

    private fun locateRoot(staging: File): File? {
        if (File(staging, "manifest.json").isFile) return staging
        val children = staging.listFiles().orEmpty()
        val dir = children.singleOrNull()?.takeIf { it.isDirectory } ?: return null
        return dir.takeIf { File(it, "manifest.json").isFile }
    }

    private fun writeCodeJar(rawDex: File, target: File) {
        java.util.zip.ZipOutputStream(target.outputStream()).use { zip ->
            zip.putNextEntry(java.util.zip.ZipEntry("classes.dex"))
            rawDex.inputStream().use { it.copyTo(zip) }
            zip.closeEntry()
        }
    }

    private fun readInstalled(dir: File): InstalledPlugin? {
        if (!dir.isDirectory) return null
        val manifestFile = File(dir, "manifest.json")
        if (!manifestFile.isFile) return null
        val metaFile = File(dir, META)
        val meta = runCatching {
            PluginJson.json.decodeFromString<PluginMeta>(metaFile.readText())
        }.getOrNull() ?: return null
        val manifest = runCatching { PluginManifest.parse(manifestFile.readText()) }.getOrNull() ?: return null
        val signer = PluginSigner(
            kind = runCatching { PluginSignerKind.valueOf(meta.signerKind) }.getOrDefault(PluginSignerKind.UNSIGNED),
            publicKey = meta.signerPublicKey,
            fingerprint = meta.signerFingerprint,
        )
        val texts = runCatching {
            val file = File(dir, "strings.json")
            if (file.isFile) PluginJson.strings(file.readText()) else emptyMap()
        }.getOrDefault(emptyMap())
        val ui = runCatching {
            val file = File(dir, "ui.json")
            if (file.isFile) PluginJson.ui(file.readText()) else null
        }.getOrNull()
        val actions = runCatching {
            val file = File(dir, "actions.json")
            if (file.isFile) PluginJson.actions(file.readText()) else PluginActions()
        }.getOrDefault(PluginActions())
        return InstalledPlugin(
            manifest = manifest,
            dir = dir,
            enabled = !File(dir, DISABLED).exists(),
            signer = signer,
            texts = texts,
            ui = ui,
            actions = actions,
            installedAt = meta.installedAt,
            hasCode = File(dir, CODE_JAR).isFile || File(dir, RAW_CODE).isFile,
        )
    }

    private fun writeMeta(dir: File, meta: PluginMeta) {
        File(dir, META).writeText(PluginJson.json.encodeToString(PluginMeta.serializer(), meta))
    }

    private fun sameSigner(a: PluginSigner, b: PluginSigner): Boolean =
        a.kind == b.kind && a.fingerprint == b.fingerprint

    private fun copyGrammars(context: Context, id: String, dir: File) {
        val destDir = File(context.filesDir, GRAMMAR_DIR).apply { mkdirs() }
        val files = dir.walkTopDown()
            .onEnter { it.name != "build" }
            .filter { it.isFile && it.extension.equals("stgx", ignoreCase = true) }
            .toList()
        for (file in files) {
            if (file.length() > MAX_CONFIG_BYTES) continue
            val text = runCatching { file.readText() }.getOrNull() ?: continue
            val owned = runCatching { StgxParser.withPluginOwner(text, id) }.getOrNull() ?: continue
            if (StgxParser.parse(owned).isFailure) continue
            runCatching { File(destDir, "${id}__${file.name}").writeText(owned) }
        }
    }

    private fun removeGrammars(context: Context, id: String) {
        val dir = File(context.filesDir, GRAMMAR_DIR)
        if (!dir.isDirectory) return
        dir.listFiles { file -> file.isFile && file.extension.equals("stgx", ignoreCase = true) }
            ?.forEach { file ->
                val owned = file.name.startsWith("${id}__") ||
                    runCatching { StgxParser.parse(file.readText()).getOrNull()?.plugin == id }.getOrDefault(false)
                if (owned) file.delete()
            }
    }
}
