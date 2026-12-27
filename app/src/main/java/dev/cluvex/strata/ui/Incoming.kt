package dev.cluvex.strata.ui

import android.content.Context
import android.net.Uri
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.open.IncomingFiles
import dev.cluvex.strata.core.open.IncomingPaths
import java.io.File

enum class IncomingMode {
    LOCATE,
    IMAGE,
    VIDEO,
    AUDIO,
    TEXT,
    MARKDOWN,
}

object IncomingContent {
    /**
     * Materializes a shared URI into a readable file for a built-in viewer.
     * Content URIs are copied into the app cache so viewers never depend on
     * provider grants or restricted directory access at render time.
     */
    fun viewerItem(context: Context, uri: Uri): FileItem? {
        if (uri.scheme == "file") {
            val file = uri.path?.let(::File) ?: return null
            if (file.isFile && file.canRead()) return FileItem.of(file)
        }
        val name = IncomingPaths.safeName(IncomingFiles.displayName(context, uri))
        val dir = File(context.cacheDir, "incoming").apply { mkdirs() }
        val target = File(dir, name)
        val copied = runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output -> input.copyTo(output) }
            } != null
        }.getOrDefault(false)
        if (copied && target.isFile) return FileItem.of(target)
        val resolved = IncomingFiles.locate(context, uri) ?: return null
        val file = File(resolved)
        return if (file.isFile && file.canRead()) FileItem.of(file) else null
    }
}
