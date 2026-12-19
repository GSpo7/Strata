package dev.cluvex.strata.core.fs

import android.content.Context
import dev.cluvex.strata.core.model.FileItem
import java.io.File

const val RESTRICTED_ANDROID_DIR = "__restricted_android_dir__"

fun isRestrictedAndroidDir(path: String): Boolean {
    val p = path.trimEnd('/')
    return p.endsWith("/Android/data") || p.endsWith("/Android/obb")
}

fun isInRestrictedAndroidDir(path: String): Boolean {
    val p = path.trimEnd('/')
    return p.contains("/Android/data/") || p.contains("/Android/obb/")
}

fun ownAppDirsInRestricted(context: Context, path: String): List<FileItem> {
    val p = path.trimEnd('/')
    val own = when {
        p.endsWith("/Android/data") -> context.getExternalFilesDir(null)?.parentFile
        p.endsWith("/Android/obb") -> context.obbDir
        else -> null
    } ?: return emptyList()
    return listOfNotNull(own.takeIf { it.exists() && it.isDirectory }?.let { FileItem.of(it) })
}
