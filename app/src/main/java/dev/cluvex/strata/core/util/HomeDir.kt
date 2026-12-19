package dev.cluvex.strata.core.util

import android.os.Environment
import android.system.Os
import android.system.OsConstants
import java.io.File

object HomeDir {
    fun ensure(filesDir: File): File {
        val home = File(filesDir, "home")
        if (isSymlink(home) && !home.delete()) return home
        if (!home.isDirectory) home.mkdirs()
        val target = Environment.getExternalStorageDirectory() ?: File("/sdcard")
        val link = File(home, "sdcard")
        if (!link.exists() && !isSymlink(link)) symlink(link, target)
        return home
    }

    fun path(filesDir: File): String = runCatching { ensure(filesDir).canonicalPath }
        .getOrElse { File(filesDir, "home").absolutePath }

    private fun isSymlink(file: File): Boolean = runCatching {
        (Os.lstat(file.path).st_mode and OsConstants.S_IFMT) == OsConstants.S_IFLNK
    }.getOrDefault(false)

    private fun symlink(link: File, target: File): Boolean = runCatching {
        Os.symlink(target.path, link.path)
        true
    }.getOrDefault(false)
}
