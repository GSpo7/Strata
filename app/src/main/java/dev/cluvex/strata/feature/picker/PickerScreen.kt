package dev.cluvex.strata.feature.picker

import android.content.Intent

import dev.cluvex.strata.core.model.Pane
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.webkit.MimeTypeMap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.cluvex.strata.R
import dev.cluvex.strata.core.data.sortFor
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.model.FolderSorts
import dev.cluvex.strata.core.model.SortScope
import dev.cluvex.strata.core.remote.RemoteUri
import dev.cluvex.strata.core.util.Formatters
import dev.cluvex.strata.core.util.HomeDir
import dev.cluvex.strata.feature.explorer.ExplorerViewModel
import dev.cluvex.strata.core.bookmarks.Bookmark
import dev.cluvex.strata.feature.explorer.components.BookmarkActions
import dev.cluvex.strata.feature.explorer.components.BookmarksSheet
import dev.cluvex.strata.feature.explorer.components.InputDialog
import dev.cluvex.strata.feature.explorer.components.InputSelection
import dev.cluvex.strata.feature.explorer.components.SortSheet
import dev.cluvex.strata.feature.explorer.visibleItems
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PickerScreen(
    vm: ExplorerViewModel,
    mode: PickerMode,
    initialPath: String,
    suggestedName: String,
    mimeFilter: String? = null,
    onCancel: () -> Unit,
    onPicked: (List<String>) -> Unit,
) {
    val ui by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val active = ui.active
    val pane = ui.activePane
    val visible = remember(pane.path, pane.items, ui.settings, mimeFilter) {
        visibleItems(pane, ui.settings, "").filter { it.isDirectory || matchesMime(it, mimeFilter) }
    }
    val selectedFiles = remember(pane.items, pane.selected) {
        pane.items.filter { !it.isDirectory && it.path in pane.selected }
    }
    var menu by remember { mutableStateOf(false) }
    var sortOpen by remember { mutableStateOf(false) }
    var bookmarksOpen by remember { mutableStateOf(false) }
    var treeBookmarkPick by remember { mutableStateOf<Bookmark?>(null) }
    val treeBookmarkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val pending = treeBookmarkPick
        treeBookmarkPick = null
        if (uri != null) {
            if (pending == null) vm.addTreeBookmark(uri) else vm.reauthorizeBookmark(pending, uri)
        }
    }
    val fileBookmarkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.addFileBookmark(uri)
    }
    var saveOpen by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf<String?>(null) }
    var jumpOpen by remember { mutableStateOf(false) }
    var newFolderOpen by remember { mutableStateOf(false) }
    var newFileOpen by remember { mutableStateOf(false) }
    var newMenu by remember { mutableStateOf(false) }

    val start = remember(initialPath) {
        if (RemoteUri.isRemote(initialPath)) {
            initialPath
        } else {
            val f = File(initialPath)
            if (f.isDirectory) f.absolutePath else f.parent ?: initialPath
        }
    }
    LaunchedEffect(start) {
        vm.setActive(Pane.LEFT)
        vm.openPath(Pane.LEFT, start)
        vm.openPath(Pane.RIGHT, start)
    }
    LaunchedEffect(ui.message) {
        val message = ui.message ?: return@LaunchedEffect
        vm.consumeMessage()
        snackbar.showSnackbar(message)
    }
    LaunchedEffect(saveError) {
        val message = saveError ?: return@LaunchedEffect
        saveError = null
        snackbar.showSnackbar(message)
    }

    BackHandler {
        when {
            saveOpen -> saveOpen = false
            bookmarksOpen -> bookmarksOpen = false
            sortOpen -> sortOpen = false
            jumpOpen -> jumpOpen = false
            newFolderOpen -> newFolderOpen = false
            newFileOpen -> newFileOpen = false
            newMenu -> newMenu = false
            pane.history.canBack -> vm.goBack(active)
            else -> onCancel()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = onCancel) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.picker_close))
                    }
                },
                title = {
                    Column(
                        Modifier.combinedClickable(
                            onClick = {},
                            onLongClick = { jumpOpen = true },
                            onLongClickLabel = stringResource(R.string.explorer_jump_to_path),
                        ),
                    ) {
                        Text(stringResource(mode.titleRes()), style = MaterialTheme.typography.titleMedium)
                        Text(
                            ui.displayPath(pane.path),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = { bookmarksOpen = true }) {
                        Icon(Icons.Rounded.Bookmarks, contentDescription = stringResource(R.string.common_bookmarks))
                    }
                    Box {
                        IconButton(onClick = { menu = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.common_more))
                        }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.common_refresh)) },
                                leadingIcon = { Icon(Icons.Rounded.Refresh, contentDescription = null) },
                                onClick = { menu = false; vm.refresh(active) },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.common_sort)) },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = null) },
                                onClick = { menu = false; sortOpen = true },
                            )
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.picker_exit)) },
                                leadingIcon = { Icon(Icons.Rounded.Close, contentDescription = null) },
                                onClick = { menu = false; onCancel() },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column {
                    when (mode) {
                        PickerMode.FILE -> Unit
                        PickerMode.FILES -> PickerActionButton(
                            text = stringResource(R.string.picker_confirm_count, selectedFiles.size),
                            enabled = selectedFiles.isNotEmpty(),
                            onClick = { onPicked(selectedFiles.map { it.path }) },
                        )
                        PickerMode.DIRECTORY -> PickerActionButton(
                            text = stringResource(R.string.picker_select_folder),
                            enabled = true,
                            onClick = { onPicked(listOf(pane.path)) },
                        )
                        PickerMode.SAVE -> PickerActionButton(
                            text = stringResource(R.string.picker_save_here),
                            enabled = true,
                            onClick = { saveOpen = true },
                        )
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PickerNavButton(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.common_back), pane.history.canBack) {
                            vm.goBack(active)
                        }
                        PickerNavButton(Icons.AutoMirrored.Rounded.ArrowForward, stringResource(R.string.model_browse_forward), pane.history.canForward) {
                            vm.goForward(active)
                        }
                        Box {
                            PickerNavButton(Icons.Rounded.CreateNewFolder, stringResource(R.string.common_new_folder), true) {
                                newMenu = true
                            }
                            DropdownMenu(expanded = newMenu, onDismissRequest = { newMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.common_new_folder)) },
                                    leadingIcon = { Icon(Icons.Rounded.CreateNewFolder, contentDescription = null) },
                                    onClick = { newMenu = false; newFolderOpen = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.common_new_file)) },
                                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.NoteAdd, contentDescription = null) },
                                    onClick = { newMenu = false; newFileOpen = true },
                                )
                            }
                        }
                        PickerNavButton(Icons.Rounded.ArrowUpward, stringResource(R.string.model_browse_up), pane.path != "/" && pane.path.isNotEmpty()) {
                            vm.navigateUp(active)
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                pane.loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                pane.error != null -> Text(
                    pane.error.orEmpty(),
                    Modifier.align(Alignment.Center).padding(24.dp),
                    color = MaterialTheme.colorScheme.error,
                )
                visible.isEmpty() -> Text(
                    stringResource(R.string.explorer_empty_folder),
                    Modifier.align(Alignment.Center).padding(24.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 8.dp)) {
                    items(visible, key = { it.path }) { item ->
                        PickerRow(
                            item = item,
                            mode = mode,
                            checked = item.path in pane.selected,
                            onOpen = {
                                if (item.isDirectory) {
                                    vm.openPath(active, item.path)
                                } else {
                                    when (mode) {
                                        PickerMode.FILE -> onPicked(listOf(item.path))
                                        PickerMode.FILES -> vm.toggleSelect(active, item, sound = false)
                                        PickerMode.SAVE, PickerMode.DIRECTORY -> Unit
                                    }
                                }
                            },
                        )
                    }
                }
            }
            if (pane.loading && visible.isNotEmpty()) {
                LinearProgressIndicator(Modifier.fillMaxWidth().align(Alignment.TopCenter))
            }
        }
    }

    if (sortOpen) {
        val folder = pane.path
        val order = ui.settings.sortFor(folder)
        val own = ui.settings.folderSorts.containsKey(FolderSorts.key(folder))
        SortSheet(
            current = order,
            showHidden = ui.settings.showHidden,
            onChange = { next -> if (own) vm.setFolderSort(folder, next) else vm.setSort(next) },
            onToggleHidden = vm::setShowHidden,
            onDismiss = { sortOpen = false },
            scope = if (own) SortScope.FOLDER else SortScope.ALL,
            folderName = ui.displayPath(folder).substringAfterLast('/').ifBlank { ui.displayPath(folder) },
            onScope = { s -> vm.setFolderSort(folder, if (s == SortScope.FOLDER) order else null) },
        )
    }

    if (bookmarksOpen) {
        BookmarksSheet(
            bookmarks = ui.bookmarks,
            actions = BookmarkActions(
                onOpen = { bookmark ->
                    bookmarksOpen = false
                    vm.openBookmark(active, bookmark)
                },
                onAddCurrent = { vm.addBookmarks(listOf(pane.path)) },
                onAddTree = {
                    treeBookmarkPick = null
                    treeBookmarkPicker.launch(null)
                },
                onAddFile = { fileBookmarkPicker.launch(arrayOf("*/*")) },
                onReauthorize = { bookmark ->
                    bookmarksOpen = false
                    treeBookmarkPick = bookmark
                    treeBookmarkPicker.launch(null)
                },
                onUpdate = vm::updateBookmark,
                onMove = vm::moveBookmark,
                onDelete = vm::removeBookmark,
                onRenameGroup = vm::renameBookmarkGroup,
                onDeleteGroup = vm::deleteBookmarkGroup,
            ),
            onDismiss = { bookmarksOpen = false },
        )
    }

    ui.treeProviderPrompt?.let { prompt ->
        AlertDialog(
            onDismissRequest = vm::dismissTreeProviderPrompt,
            title = { Text(stringResource(R.string.explorer_tree_provider_title)) },
            text = { Text(stringResource(R.string.explorer_tree_provider_body, prompt.label)) },
            confirmButton = {
                if (prompt.launchable) {
                    TextButton(onClick = {
                        vm.dismissTreeProviderPrompt()
                        val launch = context.packageManager.getLaunchIntentForPackage(prompt.packageName)
                        if (launch != null) runCatching { context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    }) { Text(stringResource(R.string.explorer_tree_provider_start)) }
                }
            },
            dismissButton = { TextButton(onClick = vm::dismissTreeProviderPrompt) { Text(stringResource(R.string.common_cancel)) } },
        )
    }

    if (jumpOpen) {
        InputDialog(
            title = stringResource(R.string.explorer_jump_to_path),
            label = stringResource(R.string.common_path),
            initial = pane.path,
            confirmText = stringResource(R.string.explorer_go),
            select = InputSelection.ALL,
            ltr = true,
            leadingAction = {
                TextButton(
                    onClick = {
                        val home = HomeDir.path(context.filesDir)
                        vm.openPath(active, home)
                        jumpOpen = false
                    },
                ) { Text(stringResource(R.string.explorer_strata_home)) }
            },
            onConfirm = { vm.openPath(active, it.trim()); jumpOpen = false },
            onDismiss = { jumpOpen = false },
        )
    }

    if (newFolderOpen) {
        InputDialog(
            title = stringResource(R.string.common_new_folder),
            label = stringResource(R.string.explorer_new_name),
            confirmText = stringResource(R.string.common_create),
            onConfirm = { vm.newFolder(active, it); newFolderOpen = false },
            onDismiss = { newFolderOpen = false },
        )
    }

    if (newFileOpen) {
        InputDialog(
            title = stringResource(R.string.common_new_file),
            label = stringResource(R.string.explorer_new_name),
            confirmText = stringResource(R.string.common_create),
            onConfirm = { vm.newFile(active, it); newFileOpen = false },
            onDismiss = { newFileOpen = false },
        )
    }

    if (saveOpen) {
        SaveFileDialog(
            folder = pane.path,
            initialName = suggestedName,
            onSave = { name ->
                val folder = pane.path
                if (RemoteUri.isRemote(folder)) {
                    saveError = context.getString(R.string.picker_cannot_write, folder)
                    return@SaveFileDialog
                }
                val file = File(folder, name)
                val failure = runCatching {
                    require(!file.isDirectory) { context.getString(R.string.picker_cannot_write, file.path) }
                    if (!file.exists()) require(file.createNewFile()) { context.getString(R.string.picker_cannot_write, file.path) }
                }.exceptionOrNull()
                if (failure != null) {
                    saveError = failure.message ?: context.getString(R.string.picker_cannot_write, file.path)
                } else {
                    saveOpen = false
                    onPicked(listOf(file.absolutePath))
                }
            },
            onDismiss = { saveOpen = false },
        )
    }
}

@Composable
private fun PickerActionButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) { Text(text) }
}

@Composable
private fun PickerNavButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    description: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, contentDescription = description)
    }
}

private fun PickerMode.titleRes(): Int = when (this) {
    PickerMode.FILE -> R.string.picker_open_file
    PickerMode.FILES -> R.string.picker_open_files
    PickerMode.DIRECTORY -> R.string.picker_select_folder_title
    PickerMode.SAVE -> R.string.picker_save_file
}

@Composable
private fun PickerRow(
    item: FileItem,
    mode: PickerMode,
    checked: Boolean,
    onOpen: () -> Unit,
) {
    ListItem(
        leadingContent = {
            Icon(
                if (item.isDirectory) Icons.Rounded.Folder else Icons.AutoMirrored.Rounded.InsertDriveFile,
                contentDescription = null,
                tint = if (item.isDirectory) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        supportingContent = {
            Text(
                if (item.isDirectory) stringResource(R.string.common_folder) else Formatters.size(item.size),
                style = MaterialTheme.typography.bodySmall,
            )
        },
        trailingContent = {
            when {
                mode == PickerMode.FILES && !item.isDirectory -> Checkbox(checked = checked, onCheckedChange = null)
                item.isDirectory -> Icon(Icons.Rounded.ChevronRight, contentDescription = null)
                else -> Unit
            }
        },
        modifier = Modifier.clickable(onClick = onOpen),
    ) {
        Text(item.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SaveFileDialog(
    folder: String,
    initialName: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var overwrite by remember(initialName) { mutableStateOf(false) }
    var error by remember(initialName) { mutableStateOf<String?>(null) }
    val trimmed = name.trim()
    val invalid = trimmed.isEmpty() || trimmed == "." || trimmed == ".." || '/' in trimmed || '\\' in trimmed
    val target = if (invalid) null else File(folder, trimmed)
    val invalidName = stringResource(R.string.common_invalid_name)

    if (overwrite && target != null) {
        AlertDialog(
            onDismissRequest = { overwrite = false },
            title = { Text(stringResource(R.string.picker_overwrite_title)) },
            text = { Text(stringResource(R.string.picker_overwrite_message, target.name)) },
            confirmButton = {
                TextButton(onClick = { onSave(trimmed) }) { Text(stringResource(R.string.common_replace)) }
            },
            dismissButton = {
                TextButton(onClick = { overwrite = false }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.picker_save_file)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(folder, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; error = null },
                    label = { Text(stringResource(R.string.picker_file_name)) },
                    singleLine = true,
                    isError = error != null,
                    supportingText = { error?.let { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    when {
                        invalid || target == null -> error = invalidName
                        target.exists() -> overwrite = true
                        else -> onSave(trimmed)
                    }
                },
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

private fun matchesMime(item: FileItem, filter: String?): Boolean {
    val wanted = filter?.substringBefore(';')?.trim().orEmpty()
    if (wanted.isBlank() || wanted == "*/*") return true
    val extension = item.name.substringAfterLast('.', "").lowercase()
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: return false
    return if (wanted.endsWith("/*")) mime.startsWith(wanted.removeSuffix("*")) else mime == wanted
}
