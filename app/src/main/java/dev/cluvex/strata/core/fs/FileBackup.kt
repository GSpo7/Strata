package dev.cluvex.strata.core.fs

import android.content.Context
import dev.cluvex.strata.core.data.SettingsRepository
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Same-folder backups of edited text files.
 *
 * Backups sit next to the original as `<name>.bak` or, when timestamps are
 * enabled in settings, as `<name>.bak.<yyyyMMdd_HHmmss>`. Restoring swaps the
 * two names so the current file is kept as the new backup.
 */
object FileBackup {

    private val backupName = Regex("""^(.+)\.bak(?:\.(\d{8}_\d{6}))?$""", RegexOption.IGNORE_CASE)

    fun isBackup(name: String): Boolean = backupName.matches(name)

    fun originalName(name: String): String? = backupName.matchEntire(name)?.groupValues?.get(1)?.takeIf { it.isNotEmpty() }

    /**
     * Text files other than plain `.txt` keep a copy of the previous revision;
     * extension-less files and backups themselves are skipped.
     */
    fun qualifies(name: String): Boolean {
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return false
        val ext = name.substring(dot + 1).lowercase(Locale.ROOT)
        return ext != "txt" && !isBackup(name)
    }

    fun backupNameFor(name: String, timestamped: Boolean, now: Long = System.currentTimeMillis()): String =
        if (timestamped) {
            val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date(now))
            "$name.bak.$stamp"
        } else {
            "$name.bak"
        }

    /**
     * Copies [file] to its backup name before it is overwritten. Returns the
     * backup file, or null when backups are off or the file does not qualify.
     */
    suspend fun beforeSave(context: Context, file: File, access: FileAccess): File? {
        val prefs = runCatching { SettingsRepository(context).settings.first().backup }.getOrNull() ?: return null
        if (!prefs.enabled || !qualifies(file.name)) return null
        if (!FsUtil.exists(file, access) || file.isDirectory) return null
        return writeBackup(file, access, prefs.timestamped)
    }

    suspend fun writeBackup(file: File, access: FileAccess, timestamped: Boolean): File? {
        val parent = file.parentFile ?: return null
        val target = access.child(parent, backupNameFor(file.name, timestamped))
        runCatching {
            if (FsUtil.exists(target, access)) FsUtil.deleteRecursively(target, access)
            access.openInput(file).use { input ->
                access.openOutput(target).use { output -> input.copyTo(output, 256 * 1024) }
            }
            target.setLastModified(file.lastModified())
        }.onFailure { return null }
        return target
    }

    /**
     * Swaps a backup with the file it backs up. Without an existing original
     * the backup simply loses its suffix.
     */
    suspend fun restore(backup: File, access: FileAccess): Result<File> {
        val base = originalName(backup.name)
            ?: return Result.failure(IllegalArgumentException("Not a backup: ${backup.name}"))
        val parent = backup.parentFile ?: return Result.failure(IOException("No parent for ${backup.name}"))
        val target = access.child(parent, base)
        val result = runCatching {
            if (FsUtil.exists(target, access)) {
                val temp = access.child(parent, ".strata-restore-${UUID.randomUUID()}")
                if (!target.renameTo(temp)) throw IOException("Cannot stage $base")
                if (!backup.renameTo(target)) {
                    temp.renameTo(target)
                    throw IOException("Cannot restore $base")
                }
                if (!temp.renameTo(backup)) {
                    // The restored file is in place; leaving the staged copy is
                    // better than losing either revision.
                    throw IOException("Restored $base but could not keep the old one as a backup")
                }
                target
            } else {
                if (!backup.renameTo(target)) throw IOException("Cannot restore $base")
                target
            }
        }
        return result
    }
}
