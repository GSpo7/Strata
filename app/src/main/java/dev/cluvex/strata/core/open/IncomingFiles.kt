package dev.cluvex.strata.core.open

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.system.Os
import java.io.File

object IncomingFiles {
    private const val DATA_COLUMN = "_data"

    fun locate(context: Context, uri: Uri, exists: (String) -> Boolean = { File(it).exists() }): String? {
        val sources: List<() -> String?> = when (uri.scheme) {
            "file" -> listOf { uri.path }
            "content" -> listOf(
                { documentPath(context, uri) },
                { descriptorPath(context, uri) },
                { dataColumn(context, uri) },
                { pathFromUri(uri) },
            )
            else -> emptyList()
        }
        var hidden: String? = null
        for (source in sources) {
            val path = runCatching(source).getOrNull()?.let(IncomingPaths::normalize) ?: continue
            if (exists(path)) return canonical(File(path))
            if (hidden == null) hidden = path
        }
        return hidden
    }

    fun displayName(context: Context, uri: Uri): String? =
        runCatching { column(context, uri, OpenableColumns.DISPLAY_NAME) }.getOrNull() ?: uri.lastPathSegment

    fun size(context: Context, uri: Uri): Long =
        runCatching { column(context, uri, OpenableColumns.SIZE)?.toLongOrNull() }.getOrNull() ?: -1L

    private fun canonical(file: File): String {
        val parent = file.parentFile ?: return file.path
        return runCatching { File(parent.canonicalFile, file.name).path }.getOrDefault(file.path)
    }

    private fun documentPath(context: Context, uri: Uri): String? {
        if (!DocumentsContract.isDocumentUri(context, uri)) return null
        val primary = Environment.getExternalStorageDirectory().absolutePath
        return IncomingPaths.fromDocumentId(uri.authority, DocumentsContract.getDocumentId(uri), primary)
    }

    private fun descriptorPath(context: Context, uri: Uri): String? =
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            val path = IncomingPaths.normalize(Os.readlink("/proc/self/fd/${pfd.fd}")) ?: return@use null
            val file = File(path)
            path.takeIf { pfd.statSize < 0 || !file.exists() || file.length() == pfd.statSize }
        }

    private fun dataColumn(context: Context, uri: Uri): String? = column(context, uri, DATA_COLUMN)

    // Some providers (for example QQ's FileProvider with a root-path of "/")
    // expose the absolute file path directly in the URI segments without
    // granting query or descriptor access. Recognize the usual storage roots.
    private val ROOT_SEGMENTS = setOf("storage", "sdcard", "sdcard0", "mnt", "data", "system", "vendor", "product", "cache")

    private fun pathFromUri(uri: Uri): String? {
        val segments = uri.pathSegments ?: return null
        for (i in segments.indices) {
            val segment = segments[i]
            if (segment.startsWith("/")) IncomingPaths.normalize(segment)?.let { return it }
            if (segment == "Android") {
                val primary = Environment.getExternalStorageDirectory().absolutePath
                return IncomingPaths.normalize(primary + "/" + segments.subList(i, segments.size).joinToString("/"))
            }
            if (segment in ROOT_SEGMENTS) {
                return IncomingPaths.normalize("/" + segments.subList(i, segments.size).joinToString("/"))
            }
        }
        return null
    }

    private fun column(context: Context, uri: Uri, name: String): String? =
        context.contentResolver.query(uri, arrayOf(name), null, null, null)?.use { c ->
            if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null
        }
}
