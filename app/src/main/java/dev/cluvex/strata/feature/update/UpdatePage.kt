package dev.cluvex.strata.feature.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.BuildConfig
import dev.cluvex.strata.R
import dev.cluvex.strata.core.update.UpdateRelease
import dev.cluvex.strata.core.data.StrataSettings
import dev.cluvex.strata.core.update.UpdateRepository
import dev.cluvex.strata.core.util.Formatters
import dev.cluvex.strata.feature.settings.SettingsActions
import dev.cluvex.strata.feature.settings.SettingsGroup
import dev.cluvex.strata.feature.settings.SettingsPageScaffold
import dev.cluvex.strata.feature.settings.switch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
@Composable
fun UpdatePage(
    onBack: () -> Unit,
    act: SettingsActions,
    settings: StrataSettings,
    vm: UpdateViewModel = viewModel(),
) {
    val context = LocalContext.current
    val ui by vm.state.collectAsStateWithLifecycle()
    val checkMirror = settings.updateCheckMirrorUrl.takeIf { settings.updateCheckMirror }
    val downloadMirror = settings.updateDownloadMirrorUrl.takeIf { settings.updateDownloadMirror }

    LaunchedEffect(Unit) { if (settings.updateAutoCheck) vm.check(checkMirror) }
    LaunchedEffect(ui.release?.tag, settings.updateAutoDownload) {
        val release = ui.release ?: return@LaunchedEffect
        if (settings.updateAutoDownload && vm.claimAutoDownload(release.tag)) vm.download(downloadMirror)
    }

    SettingsPageScaffold(
        title = stringResource(R.string.settings_page_update),
        onBack = onBack,
        actions = {
            IconButton(onClick = { vm.check(checkMirror) }, enabled = !ui.checking && !ui.downloading) {
                Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.update_check))
            }
        },
    ) {
        VersionHero()
        Spacer(Modifier.height(16.dp))
        when {
            ui.checking -> CheckingCard()
            ui.checkError != null -> ErrorCard(ui.checkError.orEmpty(), { vm.check(checkMirror) }) { openReleases(context) }
            ui.noRelease -> EmptyCard(stringResource(R.string.update_no_releases), stringResource(R.string.update_open_releases)) { openReleases(context) }
            ui.upToDate -> LatestCard({ vm.check(checkMirror) })
            ui.release != null -> ReleaseCard(
                release = ui.release!!,
                downloading = ui.downloading,
                paused = ui.paused,
                progress = ui.progress,
                downloadError = ui.downloadError,
                onDownload = { vm.download(downloadMirror) },
                onPause = vm::pause,
                onResume = { vm.resume(downloadMirror) },
                onCancel = vm::cancelDownload,
                onOpenReleases = { openReleases(context) },
            )
            else -> EmptyCard(stringResource(R.string.update_check), stringResource(R.string.update_check)) { vm.check(checkMirror) }
        }
        val prefsTitle = stringResource(R.string.update_prefs)
        val checkTitle = stringResource(R.string.update_auto_check_title)
        val checkSummary = stringResource(R.string.update_auto_check_summary)
        val downloadTitle = stringResource(R.string.update_auto_download_title)
        val downloadSummary = stringResource(R.string.update_auto_download_summary)
        SettingsGroup(title = prefsTitle) {
            switch(
                title = checkTitle,
                checked = settings.updateAutoCheck,
                onChange = { act.run { setUpdateAutoCheck(it) } },
                summary = checkSummary,
                icon = Icons.Rounded.Refresh,
            )
            switch(
                title = downloadTitle,
                checked = settings.updateAutoDownload,
                onChange = { act.run { setUpdateAutoDownload(it) } },
                summary = downloadSummary,
                icon = Icons.Rounded.CloudDownload,
            )
        }
        MirrorGroup(
            title = stringResource(R.string.update_mirror_download_title),
            summary = stringResource(R.string.update_mirror_download_summary),
            enabled = settings.updateDownloadMirror,
            onEnabledChange = { act.run { setUpdateDownloadMirror(it) } },
            current = settings.updateDownloadMirrorUrl,
            mirrors = settings.updateDownloadMirrors,
            onSelect = { url -> act.run { setUpdateDownloadMirrorUrl(url) } },
            onAdd = { url ->
                act.run {
                    addUpdateDownloadMirror(url)
                    setUpdateDownloadMirrorUrl(url)
                }
            },
        )
        MirrorGroup(
            title = stringResource(R.string.update_mirror_check_title),
            summary = stringResource(R.string.update_mirror_check_summary),
            enabled = settings.updateCheckMirror,
            onEnabledChange = { act.run { setUpdateCheckMirror(it) } },
            current = settings.updateCheckMirrorUrl,
            mirrors = settings.updateCheckMirrors,
            onSelect = { url -> act.run { setUpdateCheckMirrorUrl(url) } },
            onAdd = { url ->
                act.run {
                    addUpdateCheckMirror(url)
                    setUpdateCheckMirrorUrl(url)
                }
            },
        )
        Text(
            stringResource(R.string.update_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 18.dp, start = 4.dp, end = 4.dp),
        )
    }
}

@Composable
private fun MirrorGroup(
    title: String,
    summary: String,
    enabled: Boolean,
    onEnabledChange: (Boolean) -> Unit,
    current: String,
    mirrors: List<String>,
    onSelect: (String) -> Unit,
    onAdd: (String) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    var input by remember { mutableStateOf("") }
    var invalid by remember { mutableStateOf(false) }
    val default = UpdateRepository.DEFAULT_MIRROR
    SettingsGroup(title) {
        switch(
            title = title,
            checked = enabled,
            onChange = onEnabledChange,
            summary = summary,
            icon = Icons.Rounded.CloudDownload,
        )
        item {
            Box(Modifier.fillMaxWidth().padding(horizontal = 2.dp)) {
                OutlinedButton(
                    onClick = { menu = true },
                    modifier = Modifier.fillMaxWidth(),
                    shapes = ButtonDefaults.shapes(),
                ) {
                    Text(current, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                    (listOf(default) + mirrors).distinct().forEach { url ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    if (url == default) "${stringResource(R.string.update_mirror_default)} · $url" else url,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            onClick = {
                                menu = false
                                onSelect(url)
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Rounded.Add, contentDescription = null)
                                Text(stringResource(R.string.update_mirror_add))
                            }
                        },
                        onClick = {
                            menu = false
                            input = ""
                            invalid = false
                            adding = true
                        },
                    )
                }
            }
        }
    }
    if (adding) {
        AlertDialog(
            onDismissRequest = { adding = false },
            title = { Text(stringResource(R.string.update_mirror_add_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = input,
                        onValueChange = {
                            input = it
                            invalid = false
                        },
                        label = { Text(stringResource(R.string.update_mirror_url)) },
                        placeholder = { Text(stringResource(R.string.update_mirror_url_hint)) },
                        singleLine = true,
                        isError = invalid,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (invalid) {
                        Text(stringResource(R.string.update_mirror_invalid), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val url = input.trim()
                        val valid = url.startsWith("https://") || url.startsWith("http://")
                        if (!valid) {
                            invalid = true
                        } else {
                            onAdd(UpdateRepository.normalizeMirror(url))
                            adding = false
                        }
                    },
                ) { Text(stringResource(R.string.common_save)) }
            },
            dismissButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.common_cancel)) } },
        )
    }
}

@Composable
private fun VersionHero() {
    val colors = listOf(
        MaterialTheme.colorScheme.primaryContainer,
        MaterialTheme.colorScheme.surfaceContainerHigh,
    )
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .background(Brush.linearGradient(colors))
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    Modifier.size(58.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(stringResource(R.string.app_name), style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.update_current_version, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun CheckingCard() {
    StatusCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            LoadingIndicator(Modifier.size(34.dp))
            Column {
                Text(stringResource(R.string.update_checking), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(R.string.update_footer),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun LatestCard(check: () -> Unit) {
    StatusCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(38.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_latest), style = MaterialTheme.typography.titleMedium)
                Text(stringResource(R.string.update_footer), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2)
            }
        }
        FilledTonalButton(onClick = check, shapes = ButtonDefaults.shapes()) {
            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.update_check))
        }
    }
}

@Composable
private fun EmptyCard(message: String, actionLabel: String, action: () -> Unit) {
    StatusCard {
        Text(message, style = MaterialTheme.typography.titleMedium)
        OutlinedButton(onClick = action, shapes = ButtonDefaults.shapes()) {
            Text(actionLabel)
        }
    }
}

@Composable
private fun ErrorCard(message: String, retry: () -> Unit, openReleases: () -> Unit) {
    StatusCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(34.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.update_check_failed), style = MaterialTheme.typography.titleMedium)
                Text(message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = retry, shapes = ButtonDefaults.shapes()) { Text(stringResource(R.string.update_retry)) }
            OutlinedButton(onClick = openReleases, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.update_open_releases))
            }
        }
    }
}

@Composable
private fun ReleaseCard(
    release: UpdateRelease,
    downloading: Boolean,
    paused: Boolean,
    progress: Float,
    downloadError: String?,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onOpenReleases: () -> Unit,
) {
    val asset = remember(release) { UpdateRepository.pickAsset(release, Build.SUPPORTED_ABIS.toList()) }
    val abi = remember(asset) {
        listOf("arm64-v8a", "armeabi-v7a", "x86_64", "universal").firstOrNull { asset?.name?.contains(it, ignoreCase = true) == true }
    }
    StatusCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Icon(Icons.Rounded.NewReleases, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(36.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(stringResource(R.string.update_available, release.tag), style = MaterialTheme.typography.titleMedium)
                if (release.title.isNotBlank() && release.title != release.tag) {
                    Text(release.title, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                if (release.publishedAt.isNotBlank()) {
                    Text(
                        stringResource(R.string.update_published, release.publishedAt.take(10)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (abi != null) {
                AssistChip(onClick = {}, label = { Text(stringResource(R.string.update_abi, abi)) })
            }
            if (asset != null && asset.size > 0) {
                AssistChip(onClick = {}, label = { Text(Formatters.size(asset.size)) })
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 2.dp))
        Text(stringResource(R.string.update_notes), style = MaterialTheme.typography.labelLarge)
        val notesFallback = stringResource(R.string.update_notes)
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth().height(360.dp),
        ) {
            ReleaseNotes(
                release.notes.ifBlank { notesFallback },
                Modifier.fillMaxSize(),
                scrollContent = true,
            )
        }
        if (downloadError != null) {
            Text(stringResource(R.string.update_download_failed), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Text(downloadError, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (downloading || paused) {
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            Text(
                if (paused) stringResource(R.string.update_paused, (progress * 100).roundToInt())
                else stringResource(R.string.update_downloading, (progress * 100).roundToInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (downloading) {
                    OutlinedButton(onClick = onPause, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.update_pause))
                    }
                } else {
                    Button(onClick = onResume, shapes = ButtonDefaults.shapes(), enabled = asset != null) {
                        Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.update_resume))
                    }
                }
                OutlinedButton(onClick = onCancel, shapes = ButtonDefaults.shapes()) {
                    Text(stringResource(R.string.update_cancel_download))
                }
            }
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onDownload, shapes = ButtonDefaults.shapes(), enabled = asset != null) {
                    Icon(Icons.Rounded.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.update_download))
                }
                OutlinedButton(onClick = onOpenReleases, shapes = ButtonDefaults.shapes()) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.update_open_releases))
                }
            }
        }
    }
}

@Composable
private fun StatusCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Column(
            Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

private fun openReleases(context: Context) {
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(UpdateRepository.releasesUrl)))
    }
}
