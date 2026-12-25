package dev.cluvex.strata.feature.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.bookmarks.BookmarkTrees
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.model.BehaviorPrefs
import dev.cluvex.strata.core.model.StartFolder
import dev.cluvex.strata.feature.picker.rememberStrataPicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class StartPane { LEFT, MIDDLE, RIGHT }

@Composable
fun StartLocationPage(settings: StrataSettings, act: SettingsActions, activeFolder: String, onBack: () -> Unit) {
    val b = settings.behavior
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var choosing by remember { mutableStateOf<StartPane?>(null) }
    var pathFor by remember { mutableStateOf<Pair<StartPane, String>?>(null) }
    var sourceFor by remember { mutableStateOf<StartPane?>(null) }
    var pickerTarget by remember { mutableStateOf<StartPane?>(null) }
    var treeTarget by remember { mutableStateOf<StartPane?>(null) }
    val directoryPicker = rememberStrataPicker { result ->
        val pane = pickerTarget
        pickerTarget = null
        val path = result.paths.firstOrNull { it.isNotBlank() } ?: return@rememberStrataPicker
        if (pane != null) {
            act.behavior { b2 -> applyPane(b2, pane, StartFolder.CUSTOM, path) }
        }
    }
    val treePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        val pane = treeTarget
        treeTarget = null
        if (uri == null || pane == null) return@rememberLauncherForActivityResult
        scope.launch {
            val bookmark = runCatching {
                withContext(Dispatchers.IO) { BookmarkTrees.bookmarkFor(context, uri) }
            }.getOrNull() ?: return@launch
            act.behavior { b2 -> applyPane(b2, pane, StartFolder.CUSTOM, bookmark.path) }
        }
    }

    SettingsPageScaffold(tr(R.string.settings_start_location), onBack) {
        SettingsGroup(tr(R.string.settings_start_left)) {
            link(
                tr(R.string.settings_start_current),
                summary = describeStart(b, StartPane.LEFT),
                icon = Icons.Rounded.FolderOpen,
            ) { choosing = StartPane.LEFT }
        }
        if (settings.paneMode == dev.cluvex.strata.core.model.PaneMode.TRIPLE) {
            SettingsGroup(tr(R.string.settings_start_middle)) {
                link(
                    tr(R.string.settings_start_current),
                    summary = describeStart(b, StartPane.MIDDLE),
                    icon = Icons.Rounded.FolderOpen,
                ) { choosing = StartPane.MIDDLE }
            }
        }
        if (settings.paneMode != dev.cluvex.strata.core.model.PaneMode.SINGLE) {
            SettingsGroup(tr(R.string.settings_start_right)) {
                link(
                    tr(R.string.settings_start_current),
                    summary = describeStart(b, StartPane.RIGHT),
                    icon = Icons.Rounded.FolderOpen,
                ) { choosing = StartPane.RIGHT }
            }
        }
    }

    choosing?.let { pane ->
        StartFolderChoiceDialog(
            onPick = { f ->
                choosing = null
                if (f == StartFolder.CUSTOM) {
                    sourceFor = pane
                } else {
                    act.behavior { b2 -> applyPane(b2, pane, f, ownPathOf(b2, pane)) }
                }
            },
            onDismiss = { choosing = null },
        )
    }

    sourceFor?.let { pane ->
        AlertDialog(
            onDismissRequest = { sourceFor = null },
            title = { Text(tr(R.string.settings_start_pick_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = {
                            sourceFor = null
                            pickerTarget = pane
                            directoryPicker.directory(
                                when (pane) {
                                    StartPane.LEFT -> b.leftPath.ifBlank { activeFolder }
                                    StartPane.MIDDLE -> b.middlePath.ifBlank { activeFolder }
                                    StartPane.RIGHT -> b.rightPath.ifBlank { activeFolder }
                                },
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr(R.string.settings_start_pick_builtin), modifier = Modifier.fillMaxWidth()) }
                    TextButton(
                        onClick = {
                            sourceFor = null
                            treeTarget = pane
                            treePicker.launch(null)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr(R.string.settings_start_pick_tree), modifier = Modifier.fillMaxWidth()) }
                    TextButton(
                        onClick = {
                            sourceFor = null
                            val ownPath = ownPathOf(b, pane)
                            pathFor = pane to (ownPath.ifBlank { b.startPath.ifBlank { activeFolder } })
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(tr(R.string.settings_start_pick_manual), modifier = Modifier.fillMaxWidth()) }
                }
            },
            confirmButton = { TextButton(onClick = { sourceFor = null }) { Text(tr(R.string.common_cancel)) } },
        )
    }

    pathFor?.let { (pane, initial) ->
        TextSettingDialog(
            title = tr(R.string.settings_start_folder),
            initial = initial,
            extra = tr(R.string.settings_use_current_folder) to activeFolder,
            onConfirm = { path ->
                pathFor = null
                act.behavior { b2 -> applyPane(b2, pane, StartFolder.CUSTOM, path) }
            },
            onDismiss = { pathFor = null },
        )
    }
}

private fun ownPathOf(b: BehaviorPrefs, pane: StartPane): String = when (pane) {
    StartPane.LEFT -> b.leftPath
    StartPane.MIDDLE -> b.middlePath
    StartPane.RIGHT -> b.rightPath
}

private fun applyPane(b: BehaviorPrefs, pane: StartPane, f: StartFolder, path: String): BehaviorPrefs = when (pane) {
    StartPane.LEFT -> b.copy(leftStart = f, leftPath = path)
    StartPane.MIDDLE -> b.copy(middleStart = f, middlePath = path)
    StartPane.RIGHT -> b.copy(rightStart = f, rightPath = path)
}

fun describeStart(b: BehaviorPrefs, pane: StartPane): String {
    val own = when (pane) {
        StartPane.LEFT -> b.leftStart
        StartPane.MIDDLE -> b.middleStart
        StartPane.RIGHT -> b.rightStart
    }
    val ownPath = ownPathOf(b, pane)
    val f = own ?: b.startFolder
    val p = if (own != null) ownPath else b.startPath
    return when (f) {
        StartFolder.HOME -> tr(R.string.model_start_home)
        StartFolder.LAST -> tr(R.string.model_start_last)
        StartFolder.CUSTOM -> p.ifBlank { tr(R.string.model_start_custom) }
    }
}

@Composable
private fun StartFolderChoiceDialog(onPick: (StartFolder) -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr(R.string.settings_start_location)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                StartFolder.entries.forEach { f ->
                    TextButton(onClick = { onPick(f) }, modifier = Modifier.fillMaxWidth()) {
                        Text(tr(f.label), modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr(R.string.common_cancel)) } },
    )
}
