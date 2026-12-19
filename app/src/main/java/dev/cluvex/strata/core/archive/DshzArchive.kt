package dev.cluvex.strata.core.archive

import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.root.RootManager
import io.github.disbishxb.dshz.Archive
import io.github.disbishxb.dshz.Dshz
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import java.io.OutputStream

/**
 * Bridge between the app's archive pipeline and the vendored pure-Java DSHZ
 * library. The library owns the container format; this object only adapts its
 * entry list and streams, and stages files that live behind root access.
 */
internal object DshzArchive {

    const val SUFFIX = ".dshz"

    @Volatile
    var stagingRoot: File? = null

    private val part = Regex("""^(.+)\.dshz\.(\d{3})$""", RegexOption.IGNORE_CASE)

    fun isDshz(name: String): Boolean = name.lowercase().endsWith(SUFFIX)

    private fun passwordKey(password: CharArray?): String? =
        password?.takeIf { it.isNotEmpty() }?.concatToString()

    private fun asPasswordError(message: String?, name: String): Throwable? = when {
        message == null -> null
        message.contains("password is required", true) -> PasswordRequiredException(name)
        message.contains("wrong password", true) -> WrongPasswordException(name)
        else -> null
    }

    /**
     * Copies the whole volume set into one temporary directory when any part
     * is unreadable, so the library's sibling discovery still finds them.
     */
    private suspend fun readableVolumeSet(file: File): Pair<File, File?> {
        val parts = ArrayList<File>()
        val match = part.matchEntire(file.name)
        if (match != null) {
            val prefix = match.groupValues[1] + SUFFIX + "."
            var index = 1
            while (true) {
                val sibling = File(file.parentFile, prefix + "%03d".format(index))
                if (!sibling.isFile) break
                parts += sibling
                index++
            }
        }
        val files = parts.ifEmpty { listOf(file) }
        if (files.all { it.canRead() }) return (files.firstOrNull { it.name == file.name } ?: files.first()) to null
        val root = RootManager.access() ?: throw IllegalArgumentException("Cannot read ${file.name}")
        val staging = newTempDir("dshz_")
        for (source in files) {
            File(staging, source.name).also { target ->
                root.openInput(source).use { input -> target.outputStream().use { input.copyTo(it) } }
            }
        }
        return File(staging, file.name) to staging
    }

    private fun newTempDir(prefix: String): File {
        val root = stagingRoot ?: File(System.getProperty("java.io.tmpdir") ?: ".")
        val dir = File(root, prefix + System.nanoTime())
        dir.mkdirs()
        return dir
    }

    suspend fun list(file: File, password: CharArray? = null): List<ArchiveEntry> {
        val (readable, staging) = readableVolumeSet(file)
        return try {
            Archive.open(readable, passwordKey(password)).use { archive ->
                if (archive.isLocked) throw PasswordRequiredException(file.name)
                archive.entries().map { entry ->
                    ArchiveEntry(
                        path = entry.path,
                        isDirectory = entry.isDir,
                        size = entry.rawSize,
                        compressedSize = entry.storedSize,
                        time = entry.mtime * 1000,
                        stored = entry.method == Dshz.METHOD_STORE,
                    )
                }
            }
        } catch (e: Exception) {
            throw asPasswordError(e.message, file.name) ?: e
        } finally {
            staging?.deleteRecursively()
        }
    }

    interface Sink {
        fun dir(path: String)
        fun open(path: String): OutputStream?
    }

    suspend fun extract(file: File, sink: Sink, password: CharArray? = null): Int {
        val (readable, staging) = readableVolumeSet(file)
        return try {
            Archive.open(readable, passwordKey(password)).use { archive ->
                if (archive.isLocked) throw PasswordRequiredException(file.name)
                var count = 0
                for (entry in archive.entries()) {
                    when {
                        entry.isDir -> sink.dir(entry.path)
                        entry.isSymlink -> Unit
                        else -> {
                            val input = archive.openEntry(entry) ?: continue
                            val out = sink.open(entry.path) ?: run { input.close(); continue }
                            input.use { source -> out.use { target -> copy(source, target) } }
                            count++
                        }
                    }
                }
                count
            }
        } catch (e: Exception) {
            throw asPasswordError(e.message, file.name) ?: e
        } finally {
            staging?.deleteRecursively()
        }
    }

    data class Source(val path: String, val file: File?, val dir: Boolean)

    /**
     * The Java library writes through a File, so sources and products are
     * staged in a temporary directory and published through the target
     * FileAccess; restricted destinations therefore go through root.
     */
    fun create(
        sources: List<Source>,
        dest: File,
        from: FileAccess,
        to: FileAccess,
        level: Int,
        splitSize: Long = 0L,
        password: CharArray? = null,
        recoveryPct: Int = 0,
        recoveryVols: Int = 0,
    ): Int {
        val staging = newTempDir("dshz_stage_")
        try {
            val mirror = File(staging, "inputs").also { it.mkdirs() }
            for (source in sources) {
                val target = File(mirror, source.path.trimEnd('/'))
                if (source.dir) {
                    target.mkdirs()
                    continue
                }
                val input = source.file ?: continue
                target.parentFile?.mkdirs()
                from.openInput(input).use { src -> target.outputStream().use { src.copyTo(it) } }
            }
            val out = File(staging, dest.name)
            val options = Dshz.CreateOptions().apply {
                method = if (level > 0) Dshz.METHOD_ZSTD else Dshz.METHOD_STORE
                this.level = level
                volumeSize = splitSize
                this@apply.password = password?.takeIf { it.isNotEmpty() }
                this.recoveryPct = recoveryPct
                this.recoveryVols = recoveryVols
            }
            Dshz.create(out, mirror.listFiles()?.toList().orEmpty(), options, null)
            val products = staging.listFiles { product -> product.isFile }?.sortedBy { it.name }.orEmpty()
            val destParent = dest.parentFile ?: File(".")
            for (product in products) {
                val target = if (product.name == dest.name) dest else to.child(destParent, product.name)
                to.openOutput(target).use { output ->
                    product.inputStream().use { input -> copy(input, output) }
                }
            }
            return sources.size
        } finally {
            staging.deleteRecursively()
        }
    }

    suspend fun repair(file: File) {
        withContext(Dispatchers.IO) {
            Dshz.repair(file, null)
        }
    }

    private fun copy(input: InputStream, output: OutputStream) {
        val buffer = ByteArray(256 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            output.write(buffer, 0, read)
        }
    }
}
