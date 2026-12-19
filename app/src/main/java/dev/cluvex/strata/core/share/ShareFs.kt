package dev.cluvex.strata.core.share

import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.fs.FsUtil
import org.apache.ftpserver.ftplet.FileSystemFactory
import org.apache.ftpserver.ftplet.FileSystemView
import org.apache.ftpserver.ftplet.FtpException
import org.apache.ftpserver.ftplet.FtpFile
import org.apache.ftpserver.ftplet.User
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Jailed view of one folder for the local-network servers.
 *
 * Listing, metadata and mutations go through ordinary [File] calls, which the
 * root/Shizuku file systems override remotely; only byte access needs [access].
 * Both file-server backends therefore share this class and support folders the
 * app cannot read directly (Android/data, Android/obb).
 */
class ShareFs(val root: File, val access: FileAccess) {

    private val rootAbsolute: String = root.absolutePath.trimEnd('/').ifEmpty { "/" }

    fun resolve(clientPath: String?): File? {
        val p = clientPath ?: "/"
        if ('\u0000' in p) return null
        return resolveVirtual(p)
    }

    fun resolveVirtual(virtualPath: String): File? {
        if ('\u0000' in virtualPath) return null
        val parts = ArrayList<String>()
        for (part in virtualPath.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        var file = root
        for (part in parts) file = access.child(file, part)
        return file.takeIf { inside(it) }
    }

    fun virtualPath(file: File): String {
        val absolute = file.absolutePath
        val relative = when {
            absolute == rootAbsolute -> "/"
            absolute.startsWith("$rootAbsolute/") -> absolute.removePrefix(rootAbsolute)
            else -> return "/"
        }
        return if (relative.startsWith("/")) relative else "/$relative"
    }

    fun child(parent: File, name: String): File = access.child(parent, name)

    fun delete(file: File): Boolean = FsUtil.deleteRecursively(file, access)

    fun isInside(file: File): Boolean = inside(file)

    private fun inside(file: File): Boolean {
        val actual = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath).trimEnd('/')
        val base = runCatching { root.canonicalPath }.getOrDefault(root.absolutePath).trimEnd('/')
        return actual == base || actual.startsWith("$base/")
    }
}

internal class ShareFtpFile(
    private val fs: ShareFs,
    private val file: File,
    private val readOnly: Boolean,
) : FtpFile {

    override fun getAbsolutePath(): String = fs.virtualPath(file)

    override fun getName(): String = file.name.ifEmpty { "/" }

    override fun isHidden(): Boolean = file.name.startsWith(".")

    override fun isDirectory(): Boolean = file.isDirectory

    override fun isFile(): Boolean = file.isFile

    override fun doesExist(): Boolean = file.exists()

    override fun isReadable(): Boolean = true

    override fun isWritable(): Boolean = !readOnly

    override fun isRemovable(): Boolean = !readOnly

    override fun getOwnerName(): String = "strata"

    override fun getGroupName(): String = "strata"

    override fun getLinkCount(): Int = 1

    override fun getLastModified(): Long = file.lastModified()

    override fun setLastModified(time: Long): Boolean = file.setLastModified(time)

    override fun getSize(): Long = file.length()

    override fun getPhysicalFile(): Any = file

    override fun mkdir(): Boolean = !readOnly && file.mkdirs()

    override fun delete(): Boolean = !readOnly && fs.delete(file)

    override fun move(destination: FtpFile): Boolean {
        if (readOnly) return false
        val target = (destination as? ShareFtpFile) ?: return false
        if (!fs.isInside(target.file)) return false
        return file.renameTo(target.file)
    }

    override fun listFiles(): List<FtpFile> =
        file.listFiles()?.map { ShareFtpFile(fs, it, readOnly) }.orEmpty()

    override fun createOutputStream(offset: Long): OutputStream {
        if (readOnly) throw IOException("Read-only share")
        return BufferedOutputStream(fs.access.openOutput(file, append = offset > 0), 256 * 1024)
    }

    override fun createInputStream(offset: Long): InputStream {
        val input = BufferedInputStream(fs.access.openInput(file), 256 * 1024)
        if (offset <= 0) return input
        var remaining = offset
        try {
            while (remaining > 0) {
                val skipped = input.skip(remaining)
                if (skipped <= 0) break
                remaining -= skipped
            }
        } catch (e: IOException) {
            input.close()
            throw e
        }
        return input
    }
}

class ShareFileSystemFactory(private val fs: ShareFs, private val readOnly: Boolean) : FileSystemFactory {
    override fun createFileSystemView(user: User): FileSystemView = ShareFileSystemView(fs, readOnly)
}

internal class ShareFileSystemView(private val fs: ShareFs, private val readOnly: Boolean) : FileSystemView {

    private var current: String = "/"

    override fun getHomeDirectory(): FtpFile = ShareFtpFile(fs, fs.root, readOnly)

    override fun getWorkingDirectory(): FtpFile = ShareFtpFile(fs, fs.resolveVirtual(current) ?: fs.root, readOnly)

    override fun changeWorkingDirectory(dir: String): Boolean {
        val virtual = normalize(dir) ?: return false
        val file = fs.resolveVirtual(virtual) ?: return false
        if (!file.isDirectory) return false
        current = virtual
        return true
    }

    override fun getFile(file: String): FtpFile {
        val virtual = normalize(file) ?: throw FtpException("Outside the shared folder")
        val resolved = fs.resolveVirtual(virtual) ?: throw FtpException("Outside the shared folder")
        return ShareFtpFile(fs, resolved, readOnly)
    }

    override fun isRandomAccessible(): Boolean = false

    override fun dispose() = Unit

    private fun normalize(path: String): String? {
        val absolute = if (path.startsWith("/")) path else "$current/$path"
        val parts = ArrayList<String>()
        for (part in absolute.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> if (parts.isEmpty()) return null else parts.removeAt(parts.lastIndex)
                else -> parts += part
            }
        }
        return "/" + parts.joinToString("/")
    }
}
