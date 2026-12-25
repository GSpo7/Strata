package dev.cluvex.strata.feature.explorer.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import dev.cluvex.strata.R
import dev.cluvex.strata.feature.explorer.TaskState
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TaskOverlay(task: TaskState, onCancel: (() -> Unit)? = null, onHide: (() -> Unit)? = null) {
    var confirmCancel by remember { mutableStateOf(false) }
    LaunchedEffect(task.id) { confirmCancel = false }
    LaunchedEffect(confirmCancel) {
        if (confirmCancel) {
            delay(2000)
            confirmCancel = false
        }
    }
    AlertDialog(
        properties = DialogProperties(dismissOnClickOutside = false),
        onDismissRequest = {
            if (task.cancellable) {
                if (confirmCancel) {
                    confirmCancel = false
                    onCancel?.invoke()
                } else if (onCancel != null) {
                    confirmCancel = true
                }
            }
        },
        title = { Text(task.title) },
        text = {
            Column(Modifier.fillMaxWidth()) {
                if (task.detail.isNotEmpty()) {
                    Text(
                        task.detail,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(bottom = 12.dp),
                    )
                }
                if (task.indeterminate) {
                    LinearWavyProgressIndicator(Modifier.fillMaxWidth())
                } else {
                    LinearWavyProgressIndicator(
                        progress = { task.fraction },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                if (confirmCancel) {
                    Text(
                        stringResource(R.string.explorer_task_cancel_hint),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            if (onHide != null) {
                TextButton(onClick = onHide) { Text(stringResource(R.string.explorer_task_hide)) }
            }
        },
    )
}
