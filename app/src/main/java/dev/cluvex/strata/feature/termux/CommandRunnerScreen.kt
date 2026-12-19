package dev.cluvex.strata.feature.termux

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.cluvex.strata.R
import dev.cluvex.strata.core.remote.RemoteUri
import dev.cluvex.strata.core.model.Pane
import dev.cluvex.strata.core.model.PaneMode
import dev.cluvex.strata.core.termux.CommandFavoriteRepository
import dev.cluvex.strata.core.termux.CommandFavorites
import dev.cluvex.strata.core.termux.FavoriteCommand
import dev.cluvex.strata.core.termux.TermuxApi
import dev.cluvex.strata.core.termux.TermuxBridge
import dev.cluvex.strata.feature.explorer.ExplorerUiState
import dev.cluvex.strata.ui.rememberTextClipboard

private sealed interface CwdChoice {
    data object TermuxHome : CwdChoice
    data class PaneChoice(val pane: Pane) : CwdChoice
    data class Custom(val path: String) : CwdChoice
}

private val TerminalBg = Color(0xFF1E1E1E)
private val TerminalFg = Color(0xFFD4D4D4)

private fun needsInteractive(cmd: String): Boolean {
    val t = cmd.trimStart().trimEnd()
    return when {
        t == "tsu" || t.startsWith("tsu ") -> true
        t == "su" || t == "sudo" -> true
        else -> false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommandRunnerScreen(
    termux: TermuxViewModel,
    explorer: ExplorerUiState,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val clipboard = rememberTextClipboard()
    val session = termux.session
    val termuxState by session.state.collectAsStateWithLifecycle()
    val state by termux.commandState.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { session.refresh() }
    LifecycleResumeEffect(Unit) {
        session.refresh()
        onPauseOrDispose { }
    }
    var command by remember { mutableStateOf("") }
    var cwdChoice by remember { mutableStateOf<CwdChoice>(CwdChoice.TermuxHome) }
    var customPath by remember { mutableStateOf("") }
    var cwdMenu by remember { mutableStateOf(false) }
    var customDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val favoriteRepo = remember(context) { CommandFavoriteRepository(context) }
    val favorites by favoriteRepo.favorites.collectAsStateWithLifecycle(emptyList())
    var favoriteMenu by remember { mutableStateOf(false) }
    var favoriteEditor by remember { mutableStateOf<FavoriteCommand?>(null) }
    var addingFavorite by remember { mutableStateOf(false) }
    val visiblePanes = explorer.mode.panes(explorer.active)
    fun localPath(pane: Pane): String? = explorer.pane(pane).path.takeUnless { RemoteUri.isRemote(it) }
    val cwd = when (val c = cwdChoice) {
        CwdChoice.TermuxHome -> TermuxApi.HOME
        is CwdChoice.PaneChoice -> if (c.pane in visiblePanes) localPath(c.pane) ?: TermuxApi.HOME else TermuxApi.HOME
        is CwdChoice.Custom -> c.path
    }
    val ready = termuxState.termuxInstalled && termuxState.permission && termuxState.issue == null
    val interactiveOnly = needsInteractive(command)
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(stringResource(R.string.command_runner_title))
                        val statusColor = when {
                            termuxState.checking -> MaterialTheme.colorScheme.onSurfaceVariant
                            ready -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.error
                        }
                        val statusText = when {
                            termuxState.checking -> stringResource(R.string.command_runner_status_checking)
                            ready -> stringResource(R.string.command_runner_status_connected)
                            else -> stringResource(R.string.command_runner_status_disconnected)
                        }
                        Text(statusText, style = MaterialTheme.typography.labelSmall, color = statusColor)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { favoriteMenu = true }) {
                            Icon(
                                if (favorites.isEmpty()) Icons.Rounded.StarBorder else Icons.Rounded.Star,
                                contentDescription = stringResource(R.string.command_favorite),
                            )
                        }
                        FavoriteMenu(
                            expanded = favoriteMenu,
                            favorites = favorites,
                            onDismiss = { favoriteMenu = false },
                            onAdd = {
                                favoriteMenu = false
                                addingFavorite = true
                            },
                            onEdit = { favorite ->
                                favoriteMenu = false
                                favoriteEditor = favorite
                            },
                            onDelete = { favorite ->
                                scope.launch {
                                    favoriteRepo.edit { CommandFavorites.remove(it, favorite.id) }
                                    snackbar.showSnackbar(context.getString(R.string.command_favorite_deleted))
                                }
                            },
                            onRun = { favorite ->
                                favoriteMenu = false
                                command = favorite.command
                                if (favorite.autoRun && ready && !needsInteractive(favorite.command) && !state.running) {
                                    termux.runCommand(favorite.command, cwd)
                                }
                            },
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (!ready) {
                 Column(Modifier.verticalScroll(rememberScrollState())) {
                     TermuxSetupStep(termuxState, session)
                 }
                return@Scaffold
            }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp))
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(stringResource(R.string.command_runner_cwd), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    BasicTextField(
                        value = displayPath(cwd),
                        onValueChange = {},
                        readOnly = true,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = MaterialTheme.colorScheme.onSurface),
                        cursorBrush = SolidColor(Color.Transparent),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Box {
                    TextButton(onClick = { cwdMenu = true }) {
                        Text(stringResource(R.string.command_runner_change))
                        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null)
                    }
                    DropdownMenu(expanded = cwdMenu, onDismissRequest = { cwdMenu = false }) {
                        DropdownMenuItem(text = { Text(stringResource(R.string.command_runner_cwd_termux_home)) }, onClick = { cwdChoice = CwdChoice.TermuxHome; cwdMenu = false })
                        visiblePanes.forEach { pane ->
                            val label = when {
                                explorer.mode == PaneMode.SINGLE -> stringResource(R.string.command_runner_cwd_current)
                                pane == Pane.LEFT -> stringResource(R.string.command_runner_cwd_left)
                                pane == Pane.CENTER -> stringResource(R.string.command_runner_cwd_middle)
                                else -> stringResource(R.string.command_runner_cwd_right)
                            }
                            DropdownMenuItem(
                                text = { Text(label) },
                                enabled = localPath(pane) != null,
                                onClick = { cwdChoice = CwdChoice.PaneChoice(pane); cwdMenu = false },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.command_runner_cwd_custom)) },
                            onClick = {
                                customPath = cwd
                                cwdMenu = false
                                customDialog = true
                            }
                        )
                    }
                }
            }

                        OutlinedTextField(
                value = command,
                onValueChange = { command = it },
                placeholder = { Text(stringResource(R.string.command_runner_input_hint)) },
                singleLine = false,
                minLines = 4,
                textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 200.dp),
            )

                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                if (state.running) {
                    TextButton(onClick = { termux.cancelCommand() }) { Text(stringResource(R.string.command_runner_cancel)) }
                } else {
                    FilledTonalButton(
                        onClick = {
                            val script = "cd " + shellQuote(cwd) + " && " + command
                            clipboard.setText(script)
                            TermuxBridge.launch(context)
                        },
                        enabled = command.isNotBlank(),
                    ) {
                        Icon(Icons.Rounded.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.command_runner_run_in_termux), Modifier.padding(start = 6.dp))
                    }
                    Button(
                        onClick = { termux.runCommand(command, cwd) },
                        enabled = command.isNotBlank() && !state.running && !interactiveOnly,
                    ) { Text(stringResource(R.string.command_runner_run)) }
                }
            }
            if (interactiveOnly) {
                Text(
                    stringResource(R.string.command_runner_needs_terminal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

                        Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(TerminalBg)
                    .padding(12.dp),
            ) {
                when {
                    state.running -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = TerminalFg)
                        Text(stringResource(R.string.command_runner_running), Modifier.padding(start = 12.dp), style = MaterialTheme.typography.bodyMedium, color = TerminalFg)
                    }
                    state.cancelled -> Text(
                        stringResource(R.string.command_runner_cancelled),
                        color = TerminalFg,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    )
                    state.error != null -> Text(
                        stringResource(R.string.command_runner_error, state.error ?: ""),
                        color = Color(0xFFFF6B6B),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    )
                    state.result != null -> {
                        val r = state.result!!
                        val ok = r.ok
                        val exit = r.exitCode
                        val text = (r.stdout + r.stderr).trimEnd()
                        val shown = text.lines().take(200).joinToString("\n")
                        Column(Modifier.fillMaxWidth()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    if (ok) stringResource(R.string.command_runner_success, exit ?: 0) else stringResource(R.string.command_runner_failed, exit ?: -1),
                                    color = if (ok) Color(0xFF6BCB77) else Color(0xFFFF6B6B),
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(onClick = { clipboard.setText(r.stdout + r.stderr) }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(stringResource(R.string.common_copy), Modifier.padding(start = 4.dp))
                                }
                            }
                            SelectionContainer {
                                Text(
                                    shown,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 12.sp,
                                    color = TerminalFg,
                                    softWrap = false,
                                    style = TextStyle(textDirection = TextDirection.Ltr),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 400.dp)
                                        .horizontalScroll(rememberScrollState())
                                        .verticalScroll(rememberScrollState())
                                        .padding(top = 6.dp),
                                )
                            }
                            if (state.totalLines > state.shownLines && state.logPath != null) {
                                Text(
                                    stringResource(R.string.command_runner_truncated, state.totalLines, state.logPath ?: ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TerminalFg.copy(alpha = 0.6f),
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                            }
                        }
                    }
                    else -> Text(
                        stringResource(R.string.command_runner_idle),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                        color = TerminalFg.copy(alpha = 0.6f),
                    )
                }
            }
        
        }
    }
    if (customDialog) {
        var textFieldValue by remember { 
            mutableStateOf(
                TextFieldValue(
                    text = customPath,
                    selection = TextRange(0, customPath.length)
                )
            ) 
        }
        val focusRequester = remember { FocusRequester() }
        val keyboardController = LocalSoftwareKeyboardController.current
        LaunchedEffect(Unit) {
            delay(200)
            focusRequester.requestFocus()
            keyboardController?.show()
            textFieldValue = textFieldValue.copy(selection = TextRange(0, textFieldValue.text.length))
        }
        AlertDialog(
            onDismissRequest = { customDialog = false },
            title = { Text(stringResource(R.string.command_runner_cwd_custom)) },
            text = {
                OutlinedTextField(
                    value = textFieldValue,
                    onValueChange = { textFieldValue = it },
                    singleLine = true,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .onFocusChanged { focusState ->
                            if (focusState.isFocused) {
                                textFieldValue = textFieldValue.copy(
                                    selection = TextRange(0, textFieldValue.text.length)
                                )
                            }
                        }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    customPath = textFieldValue.text.trim()
                    cwdChoice = CwdChoice.Custom(customPath)
                    customDialog = false
                }, enabled = textFieldValue.text.isNotBlank()) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { customDialog = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
    if (addingFavorite || favoriteEditor != null) {
        FavoriteDialog(
            initial = favoriteEditor,
            onDismiss = {
                addingFavorite = false
                favoriteEditor = null
            },
            onSave = { name, text, autoRun ->
                val editing = favoriteEditor
                scope.launch {
                    if (editing == null) {
                        favoriteRepo.edit { CommandFavorites.add(it, name, text, autoRun) }
                    } else {
                        favoriteRepo.edit { CommandFavorites.update(it, editing.id, name, text, autoRun) }
                    }
                    snackbar.showSnackbar(context.getString(R.string.command_favorite_saved))
                }
                addingFavorite = false
                favoriteEditor = null
            },
        )
    }
}

private fun shellQuote(s: String): String =
    if (s.isBlank()) "''" else "'" + s.replace("'", "'\\''") + "'"

private fun displayPath(path: String): String {
    val home = "/data/data/com.termux/files/home"
    val cleanPath = path.trimEnd('/')
    return when {
        cleanPath == home -> "~"
        cleanPath.startsWith("$home/") -> "~" + cleanPath.removePrefix(home)
        else -> cleanPath
    }
}


@Composable
private fun FavoriteMenu(
    expanded: Boolean,
    favorites: List<FavoriteCommand>,
    onDismiss: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (FavoriteCommand) -> Unit,
    onDelete: (FavoriteCommand) -> Unit,
    onRun: (FavoriteCommand) -> Unit,
) {
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismiss,
        modifier = Modifier.widthIn(min = 260.dp, max = 340.dp),
    ) {
        if (favorites.isEmpty()) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.command_favorite_add)) },
                leadingIcon = { Icon(Icons.Rounded.AddCircle, contentDescription = null) },
                onClick = onAdd,
            )
        } else {
            favorites.forEach { favorite ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(favorite.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                favorite.command,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { onEdit(favorite) }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.common_edit), modifier = Modifier.size(20.dp))
                            }
                            IconButton(onClick = { onDelete(favorite) }) {
                                Icon(
                                    Icons.Rounded.Delete,
                                    contentDescription = stringResource(R.string.common_delete),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                    onClick = { onRun(favorite) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text(stringResource(R.string.command_favorite_add)) },
                leadingIcon = { Icon(Icons.Rounded.AddCircle, contentDescription = null) },
                onClick = onAdd,
            )
        }
    }
}

@Composable
private fun FavoriteDialog(
    initial: FavoriteCommand?,
    onDismiss: () -> Unit,
    onSave: (name: String, command: String, autoRun: Boolean) -> Unit,
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name.orEmpty()) }
    var text by remember(initial?.id) { mutableStateOf(initial?.command.orEmpty()) }
    var autoRun by remember(initial?.id) { mutableStateOf(initial?.autoRun ?: false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(if (initial == null) R.string.command_favorite_new else R.string.command_favorite_edit))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.command_favorite_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.command_favorite_command)) },
                    minLines = 3,
                    textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 14.sp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.command_favorite_auto_run))
                        Text(
                            stringResource(R.string.command_favorite_auto_run_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = autoRun, onCheckedChange = { autoRun = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, text, autoRun) },
                enabled = name.isNotBlank() && text.isNotBlank(),
            ) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        },
    )
}
