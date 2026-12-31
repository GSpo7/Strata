package dev.cluvex.strata.feature.explorer

import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr

import dev.cluvex.strata.core.bookmarks.Bookmark
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.fs.MountEntry
import dev.cluvex.strata.core.data.sortFor
import dev.cluvex.strata.core.fs.OpProgress
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.model.Pane
import dev.cluvex.strata.core.model.PaneMode
import dev.cluvex.strata.core.remote.RemoteConnection
import dev.cluvex.strata.core.remote.RemoteUri
import dev.cluvex.strata.core.rename.RenameRule


enum class NavDirection { NONE, FORWARD, BACK, JUMP }

data class NavHistory(val back: List<String> = emptyList(), val forward: List<String> = emptyList()) {
    val canBack: Boolean get() = back.isNotEmpty()
    val canForward: Boolean get() = forward.isNotEmpty()

    fun visit(from: String, to: String): NavHistory =
        if (from == to) this else NavHistory((back + from).takeLast(MAX), emptyList())

    fun afterBack(from: String): NavHistory = NavHistory(back.dropLast(1), (forward + from).takeLast(MAX))

    fun afterForward(from: String): NavHistory = NavHistory((back + from).takeLast(MAX), forward.dropLast(1))

    fun outsideStorages(home: String): List<String> = (back.filter { !RemoteUri.isRemote(it) }.asReversed() + home).distinct()

    companion object {
        const val MAX = 64
    }
}

enum class HistoryOp { VISIT, BACK, FORWARD, NONE }

data class PaneState(
    val path: String,
    val items: List<FileItem> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val selected: Set<String> = emptySet(),
    val direction: NavDirection = NavDirection.NONE,
    val cameFrom: String? = null,
    val viaRoot: Boolean = false,
    val history: NavHistory = NavHistory(),
    val reveal: Set<String> = emptySet(),
    val revealSeq: Int = 0,
    val mount: MountEntry? = null,
    val readOnly: Boolean = false,
    val blocking: Boolean = false,
) {
    val hasSelection: Boolean get() = selected.isNotEmpty()
}

data class ClipboardState(
    val items: List<FileItem>,
    val move: Boolean,
    val sourceDir: String = items.firstOrNull()?.parentPath ?: "/",
    val viaRoot: Boolean = false,
)

enum class PasswordPurpose { EXTRACT, DECRYPT }

data class PasswordPrompt(val pane: Pane, val item: FileItem, val purpose: PasswordPurpose, val wrong: Boolean = false)

data class TransferPrompt(
    val move: Boolean,
    val count: Int,
    val destination: String,
    val conflicts: List<String>,
    val pastePane: Pane? = null,
    val drop: DropRequest? = null,
    val targetPane: Pane? = null,
)

data class DropRequest(val pane: Pane, val items: List<FileItem>, val destination: String)

data class Base64Entry(
    val name: String,
    val path: String,
    val parentPath: String,
    val text: String,
    val pane: Pane,
)

data class Base64View(val entries: List<Base64Entry>)

data class RenamePrompt(
    val pane: Pane,
    val item: FileItem,
    val newName: String,
    val targetName: String,
)

enum class RenameConflict { SWAP, DELETE, BACKUP }

data class MoveUndo(val message: String, val moved: List<String>, val backTo: String, val seq: Int)

enum class IncomingIssue { HIDDEN, PROTECTED, PRIVATE, UNREACHABLE }

data class IncomingCopy(
    val uri: String,
    val name: String,
    val seq: Int,
    val path: String? = null,
    val issue: IncomingIssue = IncomingIssue.HIDDEN,
)

data class TreeProviderPrompt(val label: String, val packageName: String, val launchable: Boolean)

data class TaskState(
    val title: String,
    val detail: String = "",
    val fraction: Float = 0f,
    val indeterminate: Boolean = false,
    val id: Long = 0L,
    val cancellable: Boolean = true,
    val visible: Boolean = true,
    val notified: Boolean = false,
)

fun taskState(
    title: String,
    p: OpProgress.Running,
    id: Long = 0L,
    cancellable: Boolean = true,
): TaskState {
    val fraction = when {
        p.totalBytes > 0 -> (p.doneBytes.toDouble() / p.totalBytes).toFloat()
        p.totalFiles > 0 -> p.doneFiles.toFloat() / p.totalFiles
        else -> 0f
    }
    return TaskState(
        title = title,
        detail = p.currentName,
        fraction = fraction.coerceIn(0f, 1f),
        indeterminate = p.totalBytes <= 0 && p.totalFiles <= 0,
        id = id,
        cancellable = cancellable,
    )
}

data class ExplorerUiState(
    val left: PaneState,
    val middle: PaneState,
    val right: PaneState,
    val mode: PaneMode = PaneMode.DUAL,
    val active: Pane = Pane.LEFT,
    val settings: StrataSettings = StrataSettings(),
    val clipboard: ClipboardState? = null,
    val tasks: List<TaskState> = emptyList(),
    val build: dev.cluvex.strata.core.build.BuildRun? = null,
    val query: String = "",
    val searchActive: Boolean = false,
    val message: String? = null,
    val bookmarks: List<Bookmark> = emptyList(),
    val renameHistory: List<RenameRule> = emptyList(),
    val passwordPrompt: PasswordPrompt? = null,
    val transferPrompt: TransferPrompt? = null,
    val renamePrompt: RenamePrompt? = null,
    val storages: List<RemoteConnection> = emptyList(),
    val remoteEdits: List<RemoteEdit> = emptyList(),
    val storagePrompt: StoragePrompt? = null,
    val undo: MoveUndo? = null,
    val incoming: IncomingCopy? = null,
    val treeProviderPrompt: TreeProviderPrompt? = null,
    val dropChoice: DropRequest? = null,
    val base64: Base64View? = null,
) {
    fun isRemote(pane: Pane): Boolean = RemoteUri.isRemote(pane(pane).path)

    fun displayPath(path: String): String = when {
        dev.cluvex.strata.core.vault.Vault.isVault(path) -> RemoteUri.display(path, tr(R.string.model_protocol_vault))
        RemoteUri.isRemote(path) -> RemoteUri.display(path, storages.firstOrNull { it.id == RemoteUri.id(path) }?.let { it.name.ifBlank { it.host } })
        else -> path
    }

    fun isVault(pane: Pane): Boolean = dev.cluvex.strata.core.vault.Vault.isVault(pane(pane).path)

    fun pane(p: Pane): PaneState = when (p) {
        Pane.LEFT -> left
        Pane.CENTER -> middle
        Pane.RIGHT -> right
    }

    val activePane: PaneState get() = pane(active)

    val visiblePanes: List<Pane> get() = mode.panes(active)

    /** The pane two pane actions use, [Pane.CENTER] asks the user through the slide control. */
    val inactive: Pane get() = active.counterpart

    fun isVisible(p: Pane): Boolean = p in visiblePanes
}

fun visibleItems(pane: PaneState, settings: StrataSettings, query: String, paneId: Pane? = null): List<FileItem> =
    pane.items.asSequence()
        .filter { settings.showHidden || !it.isHidden }
        .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
        .sortedWith(settings.sortFor(pane.path, paneId).comparator())
        .toList()

fun directionOf(from: String, to: String): NavDirection = when {
    from == to -> NavDirection.NONE
    to.startsWith(from.trimEnd('/') + "/") -> NavDirection.FORWARD
    from.startsWith(to.trimEnd('/') + "/") || to == "/" -> NavDirection.BACK
    else -> NavDirection.JUMP
}

fun childTowards(ancestor: String, descendant: String): String? {
    val base = ancestor.trimEnd('/')
    val rest = descendant.removePrefix("$base/")
    if (rest == descendant || rest.isEmpty()) return null
    return "$base/${rest.substringBefore('/')}"
}

data class RemoteEdit(val copy: String, val uri: String)

sealed interface StoragePrompt {
    val pane: Pane
    val path: String
    val connection: RemoteConnection

    data class Password(override val pane: Pane, override val path: String, override val connection: RemoteConnection) : StoragePrompt

    data class HostKey(override val pane: Pane, override val path: String, override val connection: RemoteConnection, val presented: String) : StoragePrompt

    data class Vault(
        override val pane: Pane,
        override val path: String,
        override val connection: RemoteConnection,
        val setup: Boolean,
        val moving: List<FileItem> = emptyList(),
    ) : StoragePrompt
}
