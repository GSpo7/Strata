package dev.cluvex.strata.core.util

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import dev.cluvex.strata.core.media.MediaFiles
import dev.cluvex.strata.core.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object IntentUtils {
    fun mayShare(context: Context, file: File): Boolean {
        val private = buildList {
            add(File(context.applicationInfo.dataDir))
            add(context.createDeviceProtectedStorageContext().dataDir)
        }
        return SharePolicy.mayShare(file, private, listOf(context.cacheDir))
    }

    private fun uriFor(context: Context, file: File): Uri? =
        if (!mayShare(context, file)) null else runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file) }.getOrNull()

    fun contentUri(context: Context, item: FileItem): Uri? = uriFor(context, File(item.path))

    fun openIn(context: Context, item: FileItem, packageName: String, activity: String, mime: String = mimeType(item)): Boolean {
        val uri = uriFor(context, File(item.path)) ?: return false
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            component = ComponentName(packageName, activity)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching { context.startActivity(intent) }.isSuccess
    }

    fun mimeType(item: FileItem): String {
        val ext = item.extension
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
    }

    fun openWith(context: Context, item: FileItem) {
        val uri = uriFor(context, File(item.path)) ?: return
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType(item))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, item.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /**
     * Shares files through FileProvider content URIs. Files this process cannot
     * read directly (restricted directories such as Android/data reached through
     * root or Shizuku) are first streamed into the app cache, so the receiving
     * app can actually read the granted URI.
     */
    suspend fun share(context: Context, items: List<FileItem>) {
        if (items.isEmpty()) return
        val files = items.filter { !it.isDirectory }
        val cache = File(context.cacheDir, "share")
        val uris = withContext(Dispatchers.IO) {
            ArrayList(files.mapNotNull { item ->
                val resolved = runCatching { MediaFiles.shareCopy(File(item.path), item.access, cache, item.size) }.getOrNull() ?: return@mapNotNull null
                uriFor(context, resolved)
            })
        }
        if (uris.isEmpty()) return
        val intent = if (uris.size == 1) {
            Intent(Intent.ACTION_SEND).apply {
                putExtra(Intent.EXTRA_STREAM, uris.first())
                type = mimeType(files.first())
            }
        } else {
            Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                type = "*/*"
            }
        }.apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val app = context.applicationContext
        withContext(Dispatchers.Main) {
            app.startActivity(Intent.createChooser(intent, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
