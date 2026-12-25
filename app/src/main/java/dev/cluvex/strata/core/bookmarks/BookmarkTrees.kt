package dev.cluvex.strata.core.bookmarks

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import dev.cluvex.strata.core.remote.RemoteConnection
import dev.cluvex.strata.core.remote.RemoteProtocol
import dev.cluvex.strata.core.remote.RemoteConnectionRepository
import dev.cluvex.strata.core.remote.RemoteUri
import dev.cluvex.strata.core.remote.SafFileSystem
import java.util.UUID
import kotlinx.coroutines.flow.first

data class TreeProviderApp(
    val packageName: String,
    val label: String,
    val launchable: Boolean,
)

object BookmarkTrees {

    fun isTree(bookmark: Bookmark): Boolean = !bookmark.treeUri.isNullOrBlank()

    fun isFile(bookmark: Bookmark): Boolean = !bookmark.fileUri.isNullOrBlank()

    fun isTreeConnection(connection: RemoteConnection): Boolean =
        connection.protocol == RemoteProtocol.SAF && connection.host.startsWith("content://")

    fun providerApp(context: Context, treeUri: String?): TreeProviderApp? {
        val authority = treeUri?.let { runCatching { Uri.parse(it).authority }.getOrNull() }?.takeIf { it.isNotBlank() } ?: return null
        val pm = context.packageManager
        val provider = runCatching { pm.resolveContentProvider(authority, 0) }.getOrNull() ?: return null
        val label = runCatching { provider.loadLabel(pm).toString() }.getOrNull()?.takeIf { it.isNotBlank() } ?: provider.packageName
        val launchable = runCatching { pm.getLaunchIntentForPackage(provider.packageName) != null }.getOrDefault(false)
        return TreeProviderApp(provider.packageName, label, launchable)
    }

    fun canAccess(context: Context, treeUri: String?): Boolean {
        val target = treeUri?.takeIf { it.isNotBlank() } ?: return false
        return runCatching {
            val tree = Uri.parse(target)
            val root = DocumentsContract.buildDocumentUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
            context.contentResolver.query(root, arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.moveToFirst() } == true
        }.getOrDefault(false)
    }

    fun isAuthorized(context: Context, treeUri: String?): Boolean {
        val target = treeUri?.takeIf { it.isNotBlank() } ?: return false
        return runCatching {
            context.contentResolver.persistedUriPermissions.any { it.uri.toString() == target && it.isReadPermission }
        }.getOrDefault(false)
    }

    fun takePermission(context: Context, uri: Uri) {
        val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            .onFailure { runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } }
    }

    suspend fun connectionFor(context: Context, uri: Uri, preferredId: String?): RemoteConnection {
        takePermission(context, uri)
        val repo = RemoteConnectionRepository(context)
        val list = repo.connections.first()
        val byHost = list.firstOrNull { it.protocol == RemoteProtocol.SAF && it.host == uri.toString() }
        if (byHost != null) return byHost
        val preferred = preferredId?.let { id -> list.firstOrNull { it.id == id && it.protocol == RemoteProtocol.SAF } }
        val label = runCatching { SafFileSystem.label(context, uri) }.getOrNull().orEmpty()
        val base = preferred ?: RemoteConnection(
            id = UUID.randomUUID().toString(),
            name = label,
            protocol = RemoteProtocol.SAF,
            host = uri.toString(),
            port = 0,
            anonymous = true,
            savePassword = false,
        )
        val connection = base.copy(
            protocol = RemoteProtocol.SAF,
            host = uri.toString(),
            name = label.ifBlank { base.name },
        )
        repo.save(connection)
        return connection
    }

    suspend fun bookmarkFor(context: Context, uri: Uri, existing: Bookmark? = null): Bookmark {
        val oldId = existing?.path?.let { RemoteUri.parse(it)?.first }
        val connection = connectionFor(context, uri, oldId)
        val path = RemoteUri.of(connection.id, "/")
        return existing?.copy(path = path, treeUri = uri.toString(), name = existing.name.ifBlank { connection.name })
            ?: Bookmark(name = connection.name, path = path, treeUri = uri.toString())
    }
}
