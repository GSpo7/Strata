package dev.cluvex.strata.feature.settings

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.model.BehaviorPrefs
import dev.cluvex.strata.core.model.StartFolder

enum class StartPane { LEFT, MIDDLE, RIGHT }

@Composable
fun StartLocationPage(settings: StrataSettings, act: SettingsActions, activeFolder: String, onBack: () -> Unit) {
    val b = settings.behavior
    var choosing by remember { mutableStateOf<StartPane?>(null) }
    var pathFor by remember { mutableStateOf<Pair<StartPane, String>?>(null) }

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
                    val ownPath = when (pane) {
                        StartPane.LEFT -> b.leftPath
                        StartPane.MIDDLE -> b.middlePath
                        StartPane.RIGHT -> b.rightPath
                    }
                    val globalPath = b.startPath
                    pathFor = pane to (ownPath.ifBlank { globalPath.ifBlank { activeFolder } })
                } else {
                    act.behavior { b2 -> applyPane(b2, pane, f, ownPathOf(b2, pane)) }
                }
            },
            onDismiss = { choosing = null },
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