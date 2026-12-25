package dev.cluvex.strata.core.fs

import android.system.Os
import android.system.OsConstants
import dev.cluvex.strata.core.model.FileItem
import java.io.File

/**
 * Builds a [FileItem] from one `lstat` call instead of the several
 * `File` syscalls the generic path performs. Falls back to the generic path
 * when the platform call fails.
 */
object LocalStat {

    fun itemOf(file: File): FileItem? = try {
        val path = file.path
        val stat = Os.lstat(path)
        val mode = stat.st_mode
        val symlink = OsConstants.S_ISLNK(mode)
        val directory = if (symlink) {
            runCatching { OsConstants.S_ISDIR(Os.stat(path).st_mode) }.getOrDefault(false)
        } else {
            OsConstants.S_ISDIR(mode)
        }
        val name = file.name
        FileItem(
            name = name,
            path = file.absolutePath,
            isDirectory = directory,
            size = if (directory || symlink) 0L else stat.st_size,
            lastModified = stat.st_mtime * 1000L,
            isHidden = name.startsWith('.'),
            canRead = file.canRead(),
            canWrite = file.canWrite(),
            isSymlink = symlink,
        )
    } catch (_: Throwable) {
        null
    }
}
