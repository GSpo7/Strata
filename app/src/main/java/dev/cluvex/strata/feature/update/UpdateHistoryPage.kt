package dev.cluvex.strata.feature.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.R
import dev.cluvex.strata.feature.settings.SettingsPageScaffold

@Composable
fun UpdateHistoryPage(
    onBack: () -> Unit,
    mirror: String? = null,
    vm: UpdateHistoryViewModel = viewModel(),
) {
    val ui by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(mirror) { vm.load(mirror) }

    SettingsPageScaffold(
        title = stringResource(R.string.settings_page_update_history),
        onBack = onBack,
        actions = {
            IconButton(onClick = { vm.load(mirror, force = true) }, enabled = !ui.loading) {
                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.update_check))
            }
        },
    ) {
        when {
            ui.loading && ui.releases.isEmpty() -> Box(
                Modifier.fillMaxWidth().padding(vertical = 48.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator()
                    Text(stringResource(R.string.settings_update_history_loading), style = MaterialTheme.typography.bodyMedium)
                }
            }
            ui.error != null && ui.releases.isEmpty() -> Text(
                stringResource(R.string.settings_update_history_error, ui.error.orEmpty()),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(16.dp),
            )
            ui.releases.isEmpty() -> Text(
                stringResource(R.string.settings_update_history_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp),
            )
            else -> {
                if (ui.error != null) {
                    Text(
                        stringResource(R.string.settings_update_history_error, ui.error.orEmpty()),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(16.dp),
                    )
                }
                ui.releases.forEach { release ->
                    Card(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(release.tag, style = MaterialTheme.typography.titleMedium)
                            if (release.title.isNotBlank() && release.title != release.tag) {
                                Text(
                                    release.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            val date = release.publishedAt.take(10)
                            if (date.isNotBlank()) {
                                Text(date, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (release.notes.isNotBlank()) {
                                ReleaseNotes(release.notes, Modifier.fillMaxWidth().padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}
