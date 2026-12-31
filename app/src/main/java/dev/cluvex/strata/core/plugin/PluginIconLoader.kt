package dev.cluvex.strata.core.plugin

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import java.io.File
import java.util.zip.ZipFile

/** Reads the optional bundled icon from a `.strp` package without installing it. */
object PluginIconLoader {

    private const val MAX_ICON_BYTES = 2 * 1024 * 1024
    private val cache = LruCache<String, Bitmap>(48)

    fun load(file: File, stamp: Long): Bitmap? {
        val key = "${file.absolutePath}:${file.length()}:$stamp"
        cache.get(key)?.let { return it }
        val bitmap = runCatching {
            ZipFile(file).use { zip ->
                val names = zip.entries().asSequence().map { it.name }.toList()
                val manifestName = names.firstOrNull { it == "manifest.json" }
                    ?: names.firstOrNull { it.endsWith("/manifest.json") && it.count { c -> c == '/' } == 1 }
                val root = manifestName?.removeSuffix("manifest.json").orEmpty()
                val manifest = manifestName?.let { name ->
                    val entry = zip.getEntry(name) ?: return@let null
                    if (entry.size > 256 * 1024) return@let null
                    runCatching {
                        PluginManifest.parse(zip.getInputStream(entry).use { it.readBytes().decodeToString() })
                    }.getOrNull()
                }
                val explicit = manifest?.icon?.takeIf { it.isNotBlank() }
                val iconName = explicit ?: names.firstOrNull { name ->
                    name.startsWith(root) && name.indexOf('/', root.length) < 0 &&
                        iconBaseName(name.substring(root.length)) != null
                }?.removePrefix(root)
                if (iconName.isNullOrBlank()) return@use null
                val entry = zip.getEntry(root + iconName) ?: return@use null
                if (entry.size > MAX_ICON_BYTES) return@use null
                val bytes = zip.getInputStream(entry).use { input ->
                    val out = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(32 * 1024)
                    var total = 0
                    var tooLarge = false
                    while (true) {
                        val read = input.read(buffer)
                        if (read < 0) break
                        total += read
                        if (total > MAX_ICON_BYTES) {
                            tooLarge = true
                            break
                        }
                        out.write(buffer, 0, read)
                    }
                    if (tooLarge) null else out.toByteArray()
                } ?: return@use null
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }
        }.getOrNull()
        if (bitmap != null) cache.put(key, bitmap)
        return bitmap
    }

    private fun iconBaseName(name: String): String? {
        val dot = name.lastIndexOf('.')
        if (dot <= 0) return null
        val base = name.substring(0, dot)
        val ext = name.substring(dot + 1).lowercase()
        if (!base.equals("icon", ignoreCase = true)) return null
        return if (ext in setOf("png", "webp", "jpg", "jpeg", "bmp", "gif")) base else null
    }
}
