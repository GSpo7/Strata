package dev.cluvex.strata.core.apk

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import dev.cluvex.strata.core.res.ArscDocument
import java.io.File
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

/**
 * Extracts the launcher icon exactly as packaged in the APK. Adaptive icons are
 * normally rendered through Platform APIs that some ROMs mask with rounded
 * corners; reading the referenced bitmap resource keeps the original square
 * artwork for icon export.
 */
object ApkIconExtractor {
    private val DENSITY_RANK = mapOf(
        "xxxhdpi" to 6,
        "xxhdpi" to 5,
        "xhdpi" to 4,
        "hdpi" to 3,
        "mdpi" to 2,
        "ldpi" to 1,
    )

    private val IMAGE_EXTENSIONS = listOf(".png", ".webp", ".jpg", ".jpeg")

    @Suppress("DEPRECATION")
    fun rawIcon(pm: PackageManager, apkPath: String): Bitmap? {
        val apk = File(apkPath)
        if (!apk.isFile || !apk.canRead()) return null
        val paths = rawIconPaths(pm, apkPath)
        if (paths.isEmpty()) return null
        return runCatching {
            ZipFile(apk).use { zip ->
                for (path in paths) {
                    val entry = zip.getEntry(path) ?: continue
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    val options = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.let { return@use it }
                }
                null
            }
        }.getOrNull()
    }

    /** Original icon image entries referenced by the APK manifest, best density first. */
    fun rawIconPaths(pm: PackageManager, apkPath: String): List<String> {
        val apk = File(apkPath)
        if (!apk.isFile || !apk.canRead()) return emptyList()
        val info = pm.getPackageArchiveInfo(apkPath, 0) ?: return emptyList()
        val resourceId = info.applicationInfo?.icon ?: return emptyList()
        if (resourceId == 0) return emptyList()
        val document = runCatching { ArscDocument.readFromZip(apk) }.getOrNull() ?: return emptyList()
        val resource = document.resource(resourceId) ?: return emptyList()
        return resource.values
            .map { it.text }
            .filter { text -> IMAGE_EXTENSIONS.any { text.endsWith(it, ignoreCase = true) } }
            .distinct()
            .sortedByDescending(::densityOf)
    }

    /** Packs every original icon image from the APK into a ZIP archive. */
    fun writeIconZip(pm: PackageManager, apkPath: String, dest: File): Int {
        val apk = File(apkPath)
        val paths = rawIconPaths(pm, apkPath)
        if (paths.isEmpty()) return 0
        var count = 0
        ZipFile(apk).use { zip ->
            ZipOutputStream(dest.outputStream()).use { out ->
                for (path in paths) {
                    val entry = zip.getEntry(path) ?: continue
                    out.putNextEntry(java.util.zip.ZipEntry(path))
                    zip.getInputStream(entry).use { it.copyTo(out, 64 * 1024) }
                    out.closeEntry()
                    count++
                }
            }
        }
        if (count == 0) dest.delete()
        return count
    }

    private fun densityOf(path: String): Int {
        val directory = path.substringBeforeLast('/')
        return directory.split('/', '-').maxOfOrNull { DENSITY_RANK[it] ?: 0 } ?: 0
    }
}
