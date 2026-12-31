package dev.cluvex.strata.core.archive

import dev.cluvex.strata.core.fs.FileAccess
import org.jchmlib.ChmEnumerator
import org.jchmlib.ChmFile
import org.jchmlib.ChmUnitInfo
import java.io.File
import java.io.OutputStream

/**
 * Exposes a CHM help archive through the same listing/extraction bridge as
 * other archive formats, backed by the vendored jchmlib reader.
 */
internal object ChmArchive {

    const val SUFFIX = ".chm"

    @Volatile
    var stagingRoot: File? = null

    fun isChm(name: String): Boolean = name.lowercase().endsWith(SUFFIX)

    interface Sink {
        fun dir(path: String)
        fun open(path: String): OutputStream?
    }

    private suspend fun readable(file: File, access: FileAccess): Pair<File, File?> {
        if (file.canRead()) return file to null
        val root = stagingRoot ?: File(System.getProperty("java.io.tmpdir") ?: ".")
        val dir = File(root, "chm_${System.nanoTime()}").apply { mkdirs() }
        val staged = File(dir, file.name)
        access.openInput(file).use { input ->
            staged.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
        }
        return staged to dir
    }

    private fun normalize(path: String): String =
        path.replace('\\', '/').trimStart('/').trimEnd('/')

    suspend fun list(file: File, access: FileAccess): List<ArchiveEntry> {
        val (source, temp) = readable(file, access)
        try {
            val entries = LinkedHashMap<String, ArchiveEntry>()
            val chm = ChmFile(source.absolutePath)
            try {
                val what = ChmFile.CHM_ENUMERATE_NORMAL or
                    ChmFile.CHM_ENUMERATE_FILES or ChmFile.CHM_ENUMERATE_DIRS
                chm.enumerate(what, object : ChmEnumerator {
                    override fun enumerate(ui: ChmUnitInfo) {
                        val path = normalize(ui.path)
                        if (path.isEmpty()) return
                        val directory = ui.path.endsWith("/")
                        entries.putIfAbsent(
                            path,
                            ArchiveEntry(
                                path,
                                isDirectory = directory,
                                size = if (directory) 0 else ui.length,
                            ),
                        )
                    }
                })
            } finally {
                runCatching { chm.close() }
            }
            return entries.values.sortedBy { it.path.lowercase() }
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
            var count = 0
            val chm = ChmFile(source.absolutePath)
            try {
                val what = ChmFile.CHM_ENUMERATE_NORMAL or ChmFile.CHM_ENUMERATE_FILES
                chm.enumerate(what, object : ChmEnumerator {
                    override fun enumerate(ui: ChmUnitInfo) {
                        isActive()
                        val path = normalize(ui.path)
                        if (path.isEmpty()) return
                        val buffer = runCatching { chm.retrieveObject(ui) }.getOrNull() ?: return
                        val output = sink.open(path) ?: return
                        val bytes = ByteArray(buffer.remaining())
                        buffer.duplicate().get(bytes)
                        output.use { it.write(bytes) }
                        count++
                    }
                })
            } finally {
                runCatching { chm.close() }
            }
            return count
        } finally {
            temp?.deleteRecursively()
        }
    }
}
