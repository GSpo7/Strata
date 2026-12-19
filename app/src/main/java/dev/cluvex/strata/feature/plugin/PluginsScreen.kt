package dev.cluvex.strata.feature.plugin

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.plugin.InstalledPlugin
import dev.cluvex.strata.core.plugin.PluginError
import dev.cluvex.strata.core.plugin.PluginException
import dev.cluvex.strata.core.plugin.PluginOperation
import dev.cluvex.strata.core.plugin.PluginRuntime
import dev.cluvex.strata.core.plugin.PluginStore
import dev.cluvex.strata.feature.picker.rememberStrataPicker
import dev.cluvex.strata.ui.expressive.ExpressiveEmptyState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PluginsScreen(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var plugins by remember { mutableStateOf<List<InstalledPlugin>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var detail by remember { mutableStateOf<InstalledPlugin?>(null) }
    var uninstall by remember { mutableStateOf<InstalledPlugin?>(null) }
    var packagePath by remember { mutableStateOf<String?>(null) }

    fun refresh() {
        scope.launch {
            plugins = withContext(Dispatchers.IO) { PluginStore.list(context) }
            loading = false
        }
    }
    LaunchedEffect(Unit) { refresh() }

    fun recreateIfTextChanged() {
        if (PluginRuntime.hasTextOverrides(context)) (context as? Activity)?.recreate()
    }

    val picker = rememberStrataPicker { result ->
        result.paths.firstOrNull()?.let { packagePath = it }
    }

    Scaffold(
        modifier = Modifier.testTag("plugins-screen"),
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.plugin_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    IconButton(onClick = { picker.open("*/*") }, modifier = Modifier.testTag("plugin-install")) {
                        Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.plugin_mgr_install_pick))
                    }
                },
            )
        },
    ) { padding ->
        when {
            loading -> CircularProgressIndicator(Modifier.fillMaxSize().padding(padding), strokeWidth = 2.dp)
            plugins.isEmpty() -> Column(
                Modifier.fillMaxSize().padding(padding).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                ExpressiveEmptyState(
                    title = stringResource(R.string.plugin_mgr_empty_title),
                    body = stringResource(R.string.plugin_mgr_empty_body),
                    icon = Icons.Rounded.Extension,
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(onClick = { picker.open("*/*") }, modifier = Modifier.padding(top = 16.dp)) {
                    Text(stringResource(R.string.plugin_mgr_install_pick))
                }
            }
            else -> LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            ) {
                items(plugins, key = { it.id }) { plugin ->
                    PluginCard(
                        plugin = plugin,
                        onDetails = { detail = plugin },
                        onToggle = { enabled ->
                            scope.launch {
                                val hadText = PluginRuntime.hasTextOverrides(context)
                                withContext(Dispatchers.IO) { PluginStore.setEnabled(context, plugin.id, enabled) }
                                refresh()
                                if (hadText || PluginRuntime.hasTextOverrides(context)) recreateIfTextChanged()
                            }
                        },
                        onUninstall = { uninstall = plugin },
                    )
                }
            }
        }
    }

    detail?.let { plugin -> PluginDetails(plugin, onDismiss = { detail = null }) }

    uninstall?.let { plugin ->
        UninstallDialog(
            plugin = plugin,
            onDismiss = { uninstall = null },
            onConfirm = {
                scope.launch {
                    val hadText = PluginRuntime.hasTextOverrides(context)
                    val failures = withContext(Dispatchers.IO) {
                        runCatching { PluginStore.uninstall(context, plugin.id) }
                    }
                    uninstall = null
                    refresh()
                    failures.onSuccess { list ->
                        val text = if (list.isEmpty()) {
                            context.getString(R.string.plugin_mgr_uninstalled, plugin.manifest.name)
                        } else {
                            context.getString(R.string.plugin_mgr_uninstall_failed, list.joinToString("; ").take(300))
                        }
                        snackbar.showSnackbar(text)
                    }.onFailure { failure ->
                        val error = (failure as? PluginException)?.error
                        snackbar.showSnackbar(context.getString(R.string.plugin_mgr_package_invalid, context.getString(pluginErrorLabel(error))))
                    }
                    if (hadText || PluginRuntime.hasTextOverrides(context)) recreateIfTextChanged()
                }
            },
        )
    }

    packagePath?.let { path ->
        PluginPackageSheet(
            path = path,
            onDismiss = {
                packagePath = null
                refresh()
            },
            onInstalled = {
                refresh()
                recreateIfTextChanged()
            },
            onMessage = { text -> scope.launch { snackbar.showSnackbar(text) } },
            onManage = {
                packagePath = null
                refresh()
            },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PluginCard(
    plugin: InstalledPlugin,
    onDetails: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onUninstall: () -> Unit,
) {
    Card(Modifier.fillMaxWidth().testTag("plugin-card-${plugin.id}")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.Extension,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(end = 12.dp),
                )
                Column(Modifier.weight(1f)) {
                    Text(plugin.manifest.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        stringResource(R.string.plugin_mgr_version_author, plugin.manifest.version, plugin.manifest.author ?: plugin.id),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(pluginSignerLabel(plugin.signer.kind)),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (plugin.signer.isOfficial) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    )
                }
                Switch(checked = plugin.enabled, onCheckedChange = onToggle, modifier = Modifier.testTag("plugin-switch"))
            }
            plugin.manifest.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (plugin.texts.isNotEmpty()) CapabilityChip(R.string.plugin_mgr_cap_text)
                if (plugin.ui != null) CapabilityChip(R.string.plugin_mgr_cap_ui)
                if (plugin.actions.open.isNotEmpty() || plugin.actions.archives.isNotEmpty()) CapabilityChip(R.string.plugin_mgr_cap_open)
                if (plugin.hasCode) CapabilityChip(R.string.plugin_mgr_cap_code)
                if (plugin.manifest.preUninstall.isNotEmpty()) CapabilityChip(R.string.plugin_mgr_cap_uninstall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDetails) { Text(stringResource(R.string.plugin_mgr_details)) }
                TextButton(onClick = onUninstall) {
                    Text(stringResource(R.string.plugin_mgr_uninstall), color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun PluginDetails(plugin: InstalledPlugin, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val ownedGrammars = remember(plugin.id) {
        PluginStore.grammarsOwnedBy(context, plugin.id).map { it.name }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(plugin.manifest.name) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    stringResource(R.string.plugin_mgr_id, plugin.manifest.id),
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(stringResource(R.string.plugin_mgr_version_author, plugin.manifest.version, plugin.manifest.author ?: plugin.manifest.id))
                Text(
                    stringResource(pluginSignerLabel(plugin.signer.kind)),
                    color = if (plugin.signer.isOfficial) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary,
                    style = MaterialTheme.typography.labelMedium,
                )
                plugin.signer.fingerprint?.let {
                    SelectionContainer {
                        Text(
                            stringResource(R.string.plugin_mgr_fingerprint, it),
                            fontFamily = FontFamily.Monospace,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
                val capabilityText = buildList {
                    if (plugin.texts.isNotEmpty()) add(stringResource(R.string.plugin_mgr_cap_text))
                    if (plugin.ui != null) add(stringResource(R.string.plugin_mgr_cap_ui))
                    if (plugin.actions.open.isNotEmpty() || plugin.actions.archives.isNotEmpty()) add(stringResource(R.string.plugin_mgr_cap_open))
                    if (plugin.hasCode) add(stringResource(R.string.plugin_mgr_cap_code))
                }.joinToString()
                if (capabilityText.isNotEmpty()) Text(stringResource(R.string.plugin_mgr_capabilities, capabilityText))
                if (ownedGrammars.isNotEmpty()) {
                    Text(stringResource(R.string.plugin_mgr_bundled_grammars, ownedGrammars.joinToString()))
                }
                if (plugin.actions.open.isNotEmpty()) {
                    Text(stringResource(R.string.plugin_mgr_open_extensions, plugin.actions.open.keys.joinToString()))
                }
                if (plugin.actions.archives.isNotEmpty()) {
                    Text(stringResource(R.string.plugin_mgr_archive_suffixes, plugin.actions.archives.joinToString()))
                }
                plugin.ui?.let { ui ->
                    if (ui.hideDrawer.isNotEmpty()) Text(stringResource(R.string.plugin_mgr_hide_drawer, ui.hideDrawer.joinToString()))
                    if (ui.hideSettings.isNotEmpty()) Text(stringResource(R.string.plugin_mgr_hide_settings, ui.hideSettings.joinToString()))
                    if (ui.shortcuts.isNotEmpty()) Text(stringResource(R.string.plugin_mgr_shortcuts_count, ui.shortcuts.size))
                    if (ui.splash != null) Text(stringResource(R.string.plugin_mgr_splash))
                }
                if (plugin.manifest.preUninstall.isNotEmpty()) {
                    Text(stringResource(R.string.plugin_mgr_uninstall_actions))
                    plugin.manifest.preUninstall.forEach { operation ->
                        Text(operationSummary(operation), style = MaterialTheme.typography.bodySmall)
                    }
                }
                plugin.manifest.description?.let { Text(it) }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_close)) } },
    )
}

@Composable
private fun UninstallDialog(
    plugin: InstalledPlugin,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.plugin_mgr_uninstall_title, plugin.manifest.name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(stringResource(R.string.plugin_mgr_uninstall_confirm_body))
                if (plugin.hasCode) {
                    Text(
                        stringResource(R.string.plugin_mgr_uninstall_code_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (plugin.manifest.preUninstall.isNotEmpty()) {
                    Text(stringResource(R.string.plugin_mgr_uninstall_actions))
                    plugin.manifest.preUninstall.forEach { operation ->
                        Text(operationSummary(operation), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.plugin_mgr_uninstall), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

private fun operationSummary(operation: PluginOperation): String {
    val detail = operation.path
        ?: operation.action
        ?: operation.component
        ?: operation.targetPackage
        ?: operation.uri
        ?: ""
    return "${operation.type}: $detail"
}
