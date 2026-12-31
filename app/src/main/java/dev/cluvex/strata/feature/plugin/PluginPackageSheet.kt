package dev.cluvex.strata.feature.plugin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import dev.cluvex.strata.R
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.plugin.PluginError
import dev.cluvex.strata.core.plugin.PluginException
import dev.cluvex.strata.core.plugin.PluginPreview
import dev.cluvex.strata.core.plugin.PluginSignerKind
import dev.cluvex.strata.core.plugin.PluginStore
import dev.cluvex.strata.feature.media.VideoPlayerScreen
import dev.cluvex.strata.ui.rememberSheetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PluginPackageSheet(
    path: String,
    onDismiss: () -> Unit,
    onInstalled: () -> Unit,
    onMessage: (String) -> Unit,
    onManage: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var preview by remember(path) { mutableStateOf<PluginPreview?>(null) }
    var busy by remember(path) { mutableStateOf(false) }
    var error by remember(path) { mutableStateOf<PluginError?>(null) }
    var playing by remember(path) { mutableStateOf<File?>(null) }
    val sheetState = rememberSheetState(skipPartiallyExpanded = true)

    LaunchedEffect(path) {
        preview = withContext(Dispatchers.IO) { PluginStore.preview(context, File(path)) }
    }
    LaunchedEffect(preview) {
        if (preview != null) {
            withFrameNanos { }
            sheetState.show()
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(stringResource(R.string.plugin_mgr_sheet_title), style = MaterialTheme.typography.headlineSmall)
            Text(File(path).name, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val current = preview
            if (current == null) {
                CircularProgressIndicator(Modifier.padding(top = 8.dp))
                Text(stringResource(R.string.plugin_mgr_reading))
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
                return@Column
            }
            when (current) {
                is PluginPreview.Invalid -> {
                    Text(
                        stringResource(R.string.plugin_mgr_package_invalid, stringResource(pluginErrorLabel(current.error))),
                        color = MaterialTheme.colorScheme.error,
                    )
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) }
                }
                is PluginPreview.Ready -> {
                    val manifest = current.manifest
                    current.icon?.let { icon ->
                        AsyncImage(
                            model = icon,
                            contentDescription = manifest.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(72.dp),
                        )
                    }
                    Text(manifest.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        stringResource(R.string.plugin_mgr_version_author, manifest.version, manifest.author ?: manifest.id),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        stringResource(pluginSignerLabel(current.signer.kind)),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (current.signer.kind == PluginSignerKind.OFFICIAL) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    )
                    current.signer.fingerprint?.let { fingerprint ->
                        SelectionContainer {
                            Text(
                                stringResource(R.string.plugin_mgr_fingerprint, fingerprint),
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace,
                            )
                        }
                    }
                    manifest.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
                    Text(
                        stringResource(R.string.plugin_mgr_id, manifest.id),
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (current.texts.isNotEmpty()) CapabilityChip(R.string.plugin_mgr_cap_text)
                        if (current.ui != null) CapabilityChip(R.string.plugin_mgr_cap_ui)
                        if (current.actions.open.isNotEmpty() || current.actions.archives.isNotEmpty()) CapabilityChip(R.string.plugin_mgr_cap_open)
                        if (current.hasCode) CapabilityChip(R.string.plugin_mgr_cap_code)
                        if (manifest.preUninstall.isNotEmpty()) CapabilityChip(R.string.plugin_mgr_cap_uninstall)
                    }
                    if (current.previewImages.isNotEmpty() || current.previewVideos.isNotEmpty()) {
                        Text(
                            stringResource(R.string.plugin_mgr_preview),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            current.previewImages.forEach { image ->
                                AsyncImage(
                                    model = image,
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.size(132.dp).padding(1.dp),
                                )
                            }
                            current.previewVideos.forEach { video ->
                                Box(Modifier.size(132.dp), contentAlignment = Alignment.Center) {
                                    AsyncImage(
                                        model = video,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.matchParentSize(),
                                    )
                                    TextButton(onClick = { playing = video }) {
                                        Text(stringResource(R.string.plugin_mgr_preview_play))
                                    }
                                }
                            }
                        }
                    }
                    if (current.hasCode) {
                        Text(
                            stringResource(R.string.plugin_mgr_code_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (manifest.preUninstall.isNotEmpty()) {
                        Text(
                            stringResource(R.string.plugin_mgr_uninstall_action_count, manifest.preUninstall.size),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    current.installed?.let {
                        Text(stringResource(R.string.plugin_mgr_installed_version, it.manifest.version), style = MaterialTheme.typography.bodySmall)
                    }
                    if (current.signerChanged) {
                        Text(
                            stringResource(R.string.plugin_mgr_signer_changed),
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    error?.let {
                        Text(stringResource(pluginErrorLabel(it)), color = MaterialTheme.colorScheme.error)
                    }
                    HorizontalDivider()
                    Button(
                        onClick = {
                            if (busy) return@Button
                            busy = true
                            error = null
                            scope.launch {
                                val result = withContext(Dispatchers.IO) {
                                    runCatching { PluginStore.install(context, File(path), replace = current.installed != null) }
                                }
                                busy = false
                                result.onSuccess { plugin ->
                                    onMessage(context.getString(R.string.plugin_mgr_installed, plugin.manifest.name))
                                    onDismiss()
                                    onInstalled()
                                }.onFailure { failure ->
                                    error = (failure as? PluginException)?.error ?: PluginError.IO
                                }
                            }
                        },
                        enabled = !busy && !current.signerChanged,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            stringResource(
                                if (current.installed != null) R.string.plugin_mgr_replace else R.string.plugin_mgr_install,
                            ),
                        )
                    }
                    TextButton(onClick = onManage, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.plugin_mgr_manage))
                    }
                    TextButton(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.common_cancel))
                    }
                }
            }
        }
    }
    playing?.let { file ->
        Dialog(
            onDismissRequest = { playing = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            VideoPlayerScreen(
                item = FileItem.of(file),
                showHidden = true,
                onBack = { playing = null },
            )
        }
    }
}

@Composable
internal fun CapabilityChip(label: Int) {
    AssistChip(onClick = {}, label = { Text(stringResource(label)) })
}

internal fun pluginSignerLabel(kind: PluginSignerKind): Int = when (kind) {
    PluginSignerKind.OFFICIAL -> R.string.plugin_mgr_official
    PluginSignerKind.SIGNED -> R.string.plugin_mgr_signed
    PluginSignerKind.UNSIGNED -> R.string.plugin_mgr_unsigned
}

internal fun pluginErrorLabel(error: PluginError?): Int = when (error) {
    PluginError.INVALID_ARCHIVE -> R.string.plugin_mgr_error_archive
    PluginError.MISSING_MANIFEST -> R.string.plugin_mgr_error_manifest
    PluginError.INVALID_MANIFEST -> R.string.plugin_mgr_error_manifest_invalid
    PluginError.INVALID_CONFIG -> R.string.plugin_mgr_error_config
    PluginError.INVALID_SIGNATURE -> R.string.plugin_mgr_error_signature
    PluginError.EXISTS -> R.string.plugin_mgr_error_exists
    PluginError.UNSAFE_PATH -> R.string.plugin_mgr_error_unsafe
    PluginError.TOO_LARGE -> R.string.plugin_mgr_error_large
    PluginError.IO -> R.string.plugin_mgr_error_io
    PluginError.SIGNER_CHANGED -> R.string.plugin_mgr_error_signer_changed
    PluginError.UNSUPPORTED_API -> R.string.plugin_mgr_error_unsupported
    PluginError.NOT_FOUND, null -> R.string.plugin_mgr_error_not_found
}
