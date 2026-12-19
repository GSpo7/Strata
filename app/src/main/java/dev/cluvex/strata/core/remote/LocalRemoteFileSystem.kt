package dev.cluvex.strata.core.remote

import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * A local folder exposed through the remote-browser model. The connection
 * host is the absolute folder path; remote paths stay relative to it.
 */
class LocalRemoteFileSystem(rootPath: String) : RemoteFileSystem {

    private val root: File = File(rootPath).canonicalFile
    private var connected = false

    override val isConnected: Boolean get() = connected

    override fun connect() {
        if (!root.isDirectory) throw RemoteConnectException(tr(R.string.remote_no_such_path, root.path))
        connected = true
    }

    private fun resolve(path: String): File {
        val clean = RemotePaths.normalize(path).removePrefix("/")
        val target = File(root, clean).canonicalFile
        if (target != root && !target.path.startsWith(root.path + File.separator)) {
            throw IOException(tr(R.string.remote_no_such_path, path))
        }
        return target
    }

    private fun entry(file: File, path: String): RemoteEntry = RemoteEntry(
        name = file.name,
        path = path,
        isDirectory = file.isDirectory,
        size = if (file.isFile) file.length() else 0L,
        modified = file.lastModified(),
    )

    override fun list(path: String): List<RemoteEntry> {
        val dir = resolve(path)
        if (!dir.isDirectory) throw IOException(tr(R.string.remote_no_such_path, path))
        val files = dir.listFiles() ?: throw IOException(tr(R.string.remote_cant_open, path))
        return files.sortedWith(
            compareByDescending<File> { it.isDirectory }
                .thenBy { it.name.lowercase() },
        ).map { entry(it, RemotePaths.join(path, it.name)) }
    }

    override fun stat(path: String): RemoteEntry? {
        val file = runCatching { resolve(path) }.getOrNull() ?: return null
        return if (file.exists()) entry(file, path) else null
    }

    override fun openInput(path: String): InputStream {
        val file = resolve(path)
        if (!file.isFile) throw FileNotFoundException(tr(R.string.remote_no_such_path, path))
        return FileInputStream(file)
    }

    override fun download(path: String, into: OutputStream, onBytes: (Long) -> Unit) {
        openInput(path).use { input -> copy(input, into, onBytes) }
    }

    override fun upload(from: InputStream, path: String, onBytes: (Long) -> Unit) {
        val file = resolve(path)
        if (file.isDirectory) throw IOException(tr(R.string.remote_cant_write, path))
        file.parentFile?.mkdirs()
        FileOutputStream(file).use { out -> copy(from, out, onBytes) }
    }

    override fun mkdir(path: String) {
        val file = resolve(path)
        if (file.exists()) throw IOException(tr(R.string.remote_already_exists))
        if (!file.mkdirs()) throw IOException(tr(R.string.remote_cant_write, path))
    }

    override fun delete(path: String, recursive: Boolean) {
        val file = resolve(path)
        if (!file.exists()) throw FileNotFoundException(tr(R.string.remote_no_such_path, path))
        if (file.isDirectory && !recursive && file.list()?.isNotEmpty() == true) {
            throw IOException(tr(R.string.remote_folder_not_empty))
        }
        val ok = if (recursive) file.deleteRecursively() else file.delete()
        if (!ok) throw IOException(tr(R.string.remote_cant_write, path))
    }

    override fun rename(from: String, to: String) {
        val src = resolve(from)
        val dst = resolve(to)
        if (!src.exists()) throw FileNotFoundException(tr(R.string.remote_no_such_path, from))
        if (dst.exists()) throw IOException(tr(R.string.remote_already_exists))
        if (!src.renameTo(dst)) throw IOException(tr(R.string.remote_provider_cant_move))
    }

    override fun close() {
        connected = false
    }

    private fun copy(input: InputStream, out: OutputStream, onBytes: (Long) -> Unit) {
        val buffer = ByteArray(64 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            total += read
            onBytes(total)
        }
    }
}
