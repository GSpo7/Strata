package dev.cluvex.strata.core.archive

import dev.cluvex.strata.core.fs.FileAccess
import io.github.disbishxb.gshz.GshzArchive as IndexedGshz
import java.io.File
import java.io.OutputStream

/**
 * Bridge to the official GSHZ 1.0 indexed library.
 */
internal object GshzArchive {

    const val SUFFIX = ".gshz"

    @Volatile
    var stagingRoot: File? = null

    fun isGshz(name: String): Boolean = name.lowercase().endsWith(SUFFIX)

    interface Sink {
        fun dir(path: String)
        fun open(path: String): OutputStream?
    }

    private suspend fun readable(file: File, access: FileAccess): Pair<File, File?> {
        if (file.canRead()) return file to null
        val root = stagingRoot ?: File(System.getProperty("java.io.tmpdir") ?: ".")
        val dir = File(root, "gshz_${System.nanoTime()}").apply { mkdirs() }
        val staged = File(dir, file.name)
        access.openInput(file).use { input ->
            staged.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
        }
        return staged to dir
    }

    suspend fun list(file: File, access: FileAccess): List<ArchiveEntry> {
        val (source, temp) = readable(file, access)
        try {
            val entries = ArrayList<ArchiveEntry>()
            IndexedGshz.Reader(source).use { reader ->
                for (name in reader.names()) {
                    val size = reader.size(name)
                    entries += ArchiveEntry(name, isDirectory = size < 0, size = if (size < 0) 0 else size)
                }
            }
            return entries
        } finally {
            temp?.deleteRecursively()
        }
    }

    suspend fun extract(
        file: File,
        access: FileAccess,
        sink: Sink,
        isActive: () -> Unit = {},
    ): Int {
        val (source, temp) = readable(file, access)
        try {
            IndexedGshz.Reader(source).use { reader ->
                var count = 0
                for (name in reader.names()) {
                    isActive()
                    val size = reader.size(name)
                    if (size < 0) {
                        sink.dir(name)
                        continue
                    }
                    val out = sink.open(name) ?: continue
                    out.use { reader.extract(name, it, size) }
                    count++
                }
                return count
            }
        } finally {
            temp?.deleteRecursively()
        }
    }
}
