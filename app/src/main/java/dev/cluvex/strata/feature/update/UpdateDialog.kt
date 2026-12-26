package dev.cluvex.strata.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.cluvex.strata.R

@Composable
fun UpdateDialog(
    ui: UpdateUiState,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
) {
    val release = ui.release ?: return
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 6.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(maxHeight * 0.88f),
            ) {
                Column(Modifier.fillMaxSize().padding(24.dp)) {
                    Text(
                        stringResource(R.string.update_available, release.tag),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    if (release.title.isNotBlank() && release.title != release.tag) {
                        Text(
                            release.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    if (release.notes.isNotBlank()) {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .verticalScroll(rememberScrollState()),
                        ) {
                            ReleaseNotes(release.notes, Modifier.fillMaxWidth())
                        }
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    if (ui.downloading || ui.paused) {
                        LinearProgressIndicator(progress = { ui.progress }, modifier = Modifier.fillMaxWidth())
                        Text(
                            if (ui.paused) stringResource(R.string.update_paused, (ui.progress * 100).toInt())
                            else stringResource(R.string.update_downloading, (ui.progress * 100).toInt()),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (ui.downloading) {
                                TextButton(onClick = onPause) { Text(stringResource(R.string.update_pause)) }
                            } else {
                                TextButton(onClick = onResume) { Text(stringResource(R.string.update_resume)) }
                            }
                            TextButton(onClick = onCancel) { Text(stringResource(R.string.update_cancel_download)) }
                        }
                    }
                    if (ui.downloadError != null) {
                        Text(
                            stringResource(R.string.update_download_failed),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        Text(ui.downloadError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss) { Text(stringResource(R.string.update_later)) }
                        if (!ui.paused) {
                            TextButton(onClick = onDownload, enabled = !ui.downloading) {
                                Text(stringResource(R.string.update_download))
                            }
                        }
                    }
                }
            }
        }
    }
}
