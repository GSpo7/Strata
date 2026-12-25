package dev.cluvex.strata.core.media

import dev.cluvex.strata.core.fs.FileAccess
import java.io.File

/**
 * Resolves a media file into a path this process can actually read.
 *
 * Media components (Coil, BitmapFactory, ExoPlayer, FontInfoReader) all open
 * files inside the app process, so a file under a restricted directory
 * (Android/data, Android/obb) is unreadable for a normal user and for a
 * root/Shizuku user alike. For such files we stream a copy through [access]
 * into [cacheDir]. The cache path is derived from the source path, so opening
 * the same file again reuses the copy instead of growing the cache forever.
 */
object MediaFiles {

    fun readable(file: File, access: FileAccess, cacheDir: File): File {
        val plain = java.io.File(file.path)
        if (plain.canRead()) return plain
        return runCatching {
            cacheDir.mkdirs()
            val dot = plain.name.lastIndexOf('.')
            val base = if (dot > 0) plain.name.substring(0, dot) else plain.name
            val ext = if (dot > 0) plain.name.substring(dot) else ""
            val cached = java.io.File(cacheDir, "${base}_${plain.path.hashCode().toUInt().toString(16)}$ext")
            if (cached.exists() && cached.length() > 0) return cached
            access.openInput(file).use { input ->
                cached.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
            }
            cached
        }.getOrElse {
            // The file may have been deleted or renamed after the row was composed.
            plain
        }
    }

    /**
     * Copies a file this process cannot read into [cacheDir] for sharing.
     *
     * Receiving apps show the last path segment of the granted URI as the file
     * name, so the copy keeps [File.getName] and lives in a folder derived from
     * the source path. Sharing the same file again resolves to the same copy
     * instead of creating a duplicate. [expectedSize] comes from the listing
     * because [File.length] is zero for paths this process cannot stat.
     */
    fun shareCopy(file: File, access: FileAccess, cacheDir: File, expectedSize: Long): File {
        val plain = java.io.File(file.path)
        if (plain.canRead()) return plain
        val dir = java.io.File(cacheDir, "share/${plain.path.hashCode().toUInt().toString(16)}").apply { mkdirs() }
        val cached = java.io.File(dir, plain.name)
        if (expectedSize > 0 && cached.isFile && cached.length() == expectedSize) return cached
        access.openInput(file).use { input ->
            cached.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
        }
        return cached
    }
}
