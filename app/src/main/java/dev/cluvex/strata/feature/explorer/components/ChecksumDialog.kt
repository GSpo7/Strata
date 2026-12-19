package dev.cluvex.strata.feature.explorer.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.checksum.Checksums
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.ui.rememberTextClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ChecksumDialog(item: FileItem, onDismiss: () -> Unit) {
    var results by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var verify by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val clipboard = rememberTextClipboard()

    LaunchedEffect(item.path) {
        scope.launch {
            results = withContext(Dispatchers.IO) {
                Checksums.compute(item)?.rows()
                    ?: Checksums.Algo.entries.map { it.label to "—" }
            }
        }
    }

    val query = verify.trim().replace(" ", "").lowercase()

    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
        title = { Text(stringResource(R.string.explorer_checksums)) },
        text = {
            Column {
                Text(
                    item.name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(bottom = 12.dp),
                )
                val r = results
                if (r == null) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Text(stringResource(R.string.explorer_computing))
                    }
                } else {
                    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        r.forEach { (label, value) ->
                            val matches = query.isNotEmpty() && value.replace(" ", "").lowercase() == query
                            ChecksumRow(label, value, matches) { clipboard.setText(value) }
                        }
                    }
                    HorizontalDivider(Modifier.padding(vertical = 12.dp))
                    OutlinedTextField(
                        value = verify,
                        onValueChange = { verify = it },
                        label = { Text(stringResource(R.string.explorer_checksum_verify)) },
                        singleLine = true,
                        textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                        trailingIcon = {
                            IconButton(onClick = { clipboard.readText { verify = it.trim() } }) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = stringResource(R.string.model_browse_paste))
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (query.isNotEmpty()) {
                        val matched = r.firstOrNull { it.second.replace(" ", "").lowercase() == query }
                        Text(
                            if (matched != null) stringResource(R.string.explorer_checksum_match, matched.first) else stringResource(R.string.explorer_checksum_no_match),
                            color = if (matched != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun ChecksumRow(label: String, value: String, matched: Boolean, onCopy: () -> Unit) {
    val labelColor = if (matched) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = labelColor, modifier = Modifier.width(72.dp))
        Text(
            value,
            fontFamily = FontFamily.Monospace,
            style = MaterialTheme.typography.bodySmall,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
        )
        IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.common_copy), modifier = Modifier.size(18.dp))
        }
    }
}
