package dev.cluvex.strata.core.archive

import java.io.File

/**
 * Multi-volume archive names: the archive file name plus a three-digit part
 * suffix, for example `photos.zip.001` or `backup.7z.001`.
 *
 * A plain `name.001` is not an archive volume: only names whose base is an
 * archive [ArchiveReader.supports] count, so a user-created `notes.001` keeps
 * its ordinary file type.
 */
object ArchiveVolumes {

    private val volume = Regex("""^(.+)\.(\d{3})$""")

    fun anyBaseName(name: String): String? = volume.matchEntire(name)?.groupValues?.get(1)

    fun baseName(name: String): String? = anyBaseName(name)?.takeIf { ArchiveReader.supports(it) }

    fun isAnyVolume(name: String): Boolean = anyBaseName(name) != null

    fun isVolume(name: String): Boolean = baseName(name) != null

    fun partNumber(name: String): Int? = volume.matchEntire(name)?.groupValues?.get(2)?.toIntOrNull()

    fun partName(base: String, part: Int): String = "$base.${part.toString().padStart(3, '0')}"

    /**
     * True when [file] is one of several split parts; the existence of the
     * following part distinguishes a real split set from a single file that
     * merely ends in three digits.
     */
    fun hasNextPart(file: File): Boolean {
        val part = partNumber(file.name) ?: return false
        val base = anyBaseName(file.name) ?: return false
        return File(file.parentFile, partName(base, part + 1)).exists()
    }

    /**
     * True for any part of a complete split set, including the last one. A
     * trailing part has no following file, so it is recognised by its first
     * sibling instead.
     */
    fun isSplitMember(file: File): Boolean {
        if (!isVolume(file.name)) return false
        val part = partNumber(file.name) ?: return false
        val base = anyBaseName(file.name) ?: return false
        val parent = file.parentFile ?: return false
        if (part == 1) return hasNextPart(file)
        return File(parent, partName(base, 1)).exists()
    }
}
