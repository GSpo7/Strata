package dev.cluvex.strata.feature.props

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.i18n.trPlural
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.props.AndroidIds
import dev.cluvex.strata.core.props.PermissionMode
import dev.cluvex.strata.core.util.DateTimeText
import dev.cluvex.strata.core.util.Formatters
import dev.cluvex.strata.ui.asPath
import dev.cluvex.strata.ui.isolated
import dev.cluvex.strata.ui.rememberSheetState
import dev.cluvex.strata.ui.rememberTextClipboard
import java.text.NumberFormat
import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PropertiesSheet(
    items: List<FileItem>,
    onDismiss: () -> Unit,
    onChanged: () -> Unit,
    rootEnabled: Boolean = false,
    vm: PropertiesViewModel = viewModel(),
) {
    LaunchedEffect(items, rootEnabled) { vm.load(items, rootEnabled) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var showPermissions by remember { mutableStateOf(false) }
    var showTime by remember { mutableStateOf(false) }
    var showOwner by remember { mutableStateOf(false) }
    val clipboard = rememberTextClipboard()
    val context = LocalContext.current
    val ownerLabel by produceState<String?>(null, ui.stat?.uid) {
        value = ui.stat?.uid?.let { uid -> withContext(Dispatchers.IO) { appLabelForUid(context, uid) } }
    }
    val groupLabel by produceState<String?>(null, ui.stat?.gid) {
        value = ui.stat?.gid?.let { gid -> withContext(Dispatchers.IO) { appLabelForUid(context, gid) } }
    }

    LaunchedEffect(ui.changes) { if (ui.changes > 0) onChanged() }

    val sheetState = rememberSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            val single = ui.single
            Text(
                single?.name?.let { isolated(it) } ?: pluralStringResource(R.plurals.common_items, ui.items.size, ui.items.size),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            HorizontalDivider()

            if (single != null) {
                InfoRow(stringResource(R.string.props_location), single.parentPath ?: "/", ltr = true)
                InfoRow(
                    stringResource(R.string.common_type),
                    when {
                        single.isSymlink -> stringResource(R.string.props_symlink)
                        single.isDirectory -> stringResource(R.string.common_folder)
                        single.extension.isNotEmpty() -> stringResource(R.string.props_ext_file, single.extension.uppercase())
                        else -> stringResource(R.string.common_file)
                    },
                )
                ui.linkTarget?.let { InfoRow(stringResource(R.string.props_linked_to), it, ltr = true) }
            } else {
                val dirs = ui.items.count { it.isDirectory }
                InfoRow(stringResource(R.string.props_selected), stringResource(R.string.props_selected_value, ui.items.size - dirs, dirs))
                InfoRow(stringResource(R.string.props_location), ui.items.firstOrNull()?.parentPath ?: "/", ltr = true)
            }

            val stats = ui.stats
            val nf = remember { NumberFormat.getIntegerInstance() }
            Row(verticalAlignment = Alignment.CenterVertically) {
                InfoRow(
                    stringResource(R.string.common_size),
                    if (stats == null) "…" else stringResource(R.string.props_size_value, Formatters.size(stats.bytes), nf.format(stats.bytes)),
                    modifier = Modifier.weight(1f),
                )
                if (ui.counting) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
            }
            if (ui.hasDirectories && stats != null) {
                InfoRow(stringResource(R.string.props_contains), stringResource(R.string.props_contains_value, nf.format(stats.files), nf.format(stats.folders)))
            }
            if (single != null) InfoRow(stringResource(R.string.props_modified), DateTimeText.format(single.lastModified), ltr = true)

            ui.stat?.let { st ->
                val type = PermissionMode.typeChar(st.mode)
                InfoRow(stringResource(R.string.common_permissions), "${PermissionMode.toSymbolic(st.mode, type)}  (${PermissionMode.toOctal(st.mode)})", mono = true)
                InfoRow(stringResource(R.string.common_owner), "${ui.owner ?: "?"} (${st.uid})", ltr = true, subtitle = ownerLabel)
                InfoRow(stringResource(R.string.common_group), "${ui.group ?: "?"} (${st.gid})", ltr = true, subtitle = groupLabel)
            }
            ui.statError?.let { InfoRow(stringResource(R.string.props_info), it) }

            ui.message?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }

            FlowRow(
                Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                FilledTonalButton(onClick = { showPermissions = true }, enabled = !ui.busy) {
                    Icon(Icons.Rounded.Lock, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.common_permissions), Modifier.padding(start = 6.dp))
                }
                FilledTonalButton(onClick = { showTime = true }, enabled = !ui.busy) {
                    Icon(Icons.Rounded.AccessTime, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.props_time), Modifier.padding(start = 6.dp))
                }
                if (ui.viaRoot) {
                    FilledTonalButton(onClick = { showOwner = true }, enabled = !ui.busy) {
                        Icon(Icons.Rounded.Person, null, Modifier.size(18.dp))
                        Text(stringResource(R.string.common_owner), Modifier.padding(start = 6.dp))
                    }
                }
                FilledTonalButton(onClick = {
                    clipboard.setText(ui.items.joinToString("\n") { it.path })
                    vm.notify(if (ui.items.size == 1) tr(R.string.props_path_copied) else trPlural(R.plurals.props_paths_copied, ui.items.size, ui.items.size))
                }) {
                    Icon(Icons.Rounded.ContentCopy, null, Modifier.size(18.dp))
                    Text(stringResource(R.string.common_path), Modifier.padding(start = 6.dp))
                }
            }
        }
    }

    if (showPermissions) {
        PermissionsEditorDialog(
            initialMode = ui.stat?.mode ?: 0x1A4,
            hasDirectories = ui.hasDirectories,
            onApply = { mode, subFiles, subDirs ->
                showPermissions = false
                vm.applyPermissions(mode, subFiles, subDirs)
            },
            onDismiss = { showPermissions = false },
        )
    }
    if (showOwner) {
        OwnerEditorDialog(
            initialOwner = ui.owner ?: ui.stat?.uid?.toString().orEmpty(),
            initialGroup = ui.group ?: ui.stat?.gid?.toString().orEmpty(),
            hasDirectories = ui.hasDirectories,
            onApply = { uid, gid, subFiles, subDirs ->
                showOwner = false
                vm.applyOwner(uid, gid, subFiles, subDirs)
            },
            onDismiss = { showOwner = false },
        )
    }
    if (showTime) {
        ModifyTimeDialog(
            initialMillis = ui.single?.lastModified ?: System.currentTimeMillis(),
            onApply = { millis ->
                showTime = false
                vm.applyModifiedTime(millis)
            },
            onDismiss = { showTime = false },
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String, modifier: Modifier = Modifier, mono: Boolean = false, ltr: Boolean = mono, subtitle: String? = null) {
    Column(modifier.padding(vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        SelectionContainer {
            Text(
                value,
                style = if (ltr) MaterialTheme.typography.bodyMedium.asPath() else MaterialTheme.typography.bodyMedium,
                fontFamily = if (mono) FontFamily.Monospace else null,
            )
        }
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun PermissionsEditorDialog(
    initialMode: Int,
    hasDirectories: Boolean,
    onApply: (mode: Int, applyToSubFiles: Boolean, applyToSubDirs: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var mode by remember { mutableIntStateOf(initialMode and PermissionMode.PERMISSION_MASK) }
    var octal by remember { mutableStateOf(PermissionMode.toOctal(initialMode)) }
    var subFiles by remember { mutableStateOf(false) }
    var subDirs by remember { mutableStateOf(false) }

    fun setBit(bit: Int, on: Boolean) {
        mode = PermissionMode.with(mode, bit, on)
        octal = PermissionMode.toOctal(mode)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.common_permissions)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Row(Modifier.fillMaxWidth()) {
                    Spacer(80)
                    listOf(R.string.props_read, R.string.props_write, R.string.props_exec).forEach {
                        Text(stringResource(it), Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                    }
                }
                val rows = listOf(
                    Triple(R.string.common_owner, PermissionMode.OWNER_READ, listOf(PermissionMode.OWNER_WRITE, PermissionMode.OWNER_EXEC)),
                    Triple(R.string.common_group, PermissionMode.GROUP_READ, listOf(PermissionMode.GROUP_WRITE, PermissionMode.GROUP_EXEC)),
                    Triple(R.string.props_other, PermissionMode.OTHER_READ, listOf(PermissionMode.OTHER_WRITE, PermissionMode.OTHER_EXEC)),
                )
                rows.forEach { (label, read, rest) ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(label), Modifier.width(80.dp))
                        (listOf(read) + rest).forEach { bit ->
                            Checkbox(
                                checked = PermissionMode.has(mode, bit),
                                onCheckedChange = { setBit(bit, it) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
                Text(stringResource(R.string.props_special), style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 8.dp))
                CheckRow(stringResource(R.string.props_setuid), PermissionMode.has(mode, PermissionMode.SETUID)) { setBit(PermissionMode.SETUID, it) }
                CheckRow(stringResource(R.string.props_setgid), PermissionMode.has(mode, PermissionMode.SETGID)) { setBit(PermissionMode.SETGID, it) }
                CheckRow(stringResource(R.string.props_sticky), PermissionMode.has(mode, PermissionMode.STICKY)) { setBit(PermissionMode.STICKY, it) }

                OutlinedTextField(
                    value = octal,
                    onValueChange = { text ->
                        octal = text
                        PermissionMode.parseOctal(text)?.let { mode = it }
                    },
                    label = { Text(stringResource(R.string.props_octal)) },
                    isError = PermissionMode.parseOctal(octal) == null,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
                Text(
                    PermissionMode.toSymbolic(mode),
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(top = 4.dp),
                )
                if (hasDirectories) {
                    CheckRow(stringResource(R.string.props_sub_files), subFiles) { subFiles = it }
                    CheckRow(stringResource(R.string.props_sub_folders), subDirs) { subDirs = it }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onApply(mode, subFiles, subDirs) },
                enabled = PermissionMode.parseOctal(octal) != null,
            ) { Text(stringResource(R.string.common_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun CheckRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().toggleable(value = checked, onValueChange = onChange).padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(label, Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun Spacer(widthDp: Int) {
    androidx.compose.foundation.layout.Spacer(Modifier.width(widthDp.dp))
}

@Composable
fun OwnerEditorDialog(
    initialOwner: String,
    initialGroup: String,
    hasDirectories: Boolean,
    onApply: (uid: Int, gid: Int, applyToSubFiles: Boolean, applyToSubDirs: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var owner by remember { mutableStateOf(initialOwner) }
    var group by remember { mutableStateOf(initialGroup) }
    var subFiles by remember { mutableStateOf(false) }
    var subDirs by remember { mutableStateOf(false) }
    var pickTarget by remember { mutableStateOf<String?>(null) }
    val uid = AndroidIds.idOf(owner)
    val gid = AndroidIds.idOf(group)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.props_owner_group)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = owner,
                    onValueChange = { owner = it },
                    label = { Text(stringResource(R.string.common_owner)) },
                    supportingText = { Text(uid?.let { "uid $it" } ?: stringResource(R.string.props_unknown_user)) },
                    isError = uid == null,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                    trailingIcon = {
                        IconButton(onClick = { pickTarget = "owner" }) {
                            Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.props_pick))
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = group,
                    onValueChange = { group = it },
                    label = { Text(stringResource(R.string.common_group)) },
                    supportingText = { Text(gid?.let { "gid $it" } ?: stringResource(R.string.props_unknown_group)) },
                    isError = gid == null,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                    trailingIcon = {
                        IconButton(onClick = { pickTarget = "group" }) {
                            Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.props_pick))
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                )
                if (hasDirectories) {
                    CheckRow(stringResource(R.string.props_sub_files), subFiles) { subFiles = it }
                    CheckRow(stringResource(R.string.props_sub_folders), subDirs) { subDirs = it }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (uid != null && gid != null) onApply(uid, gid, subFiles, subDirs) },
                enabled = uid != null && gid != null,
            ) { Text(stringResource(R.string.common_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )

    val target = pickTarget
    if (target != null) {
        OwnerPickerDialog(
            title = stringResource(if (target == "owner") R.string.common_owner else R.string.common_group),
            onPick = { id ->
                if (target == "owner") owner = id.toString() else group = id.toString()
                pickTarget = null
            },
            onDismiss = { pickTarget = null },
        )
    }
}

@Composable
fun ModifyTimeDialog(
    initialMillis: Long,
    onApply: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    var text by remember { mutableStateOf(DateTimeText.format(initialMillis)) }
    val parsed = DateTimeText.parse(text)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.props_modify_time)) },
        text = {
            Column {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(DateTimeText.PATTERN) },
                    isError = parsed == null,
                    singleLine = true,
                    textStyle = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr),
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = { text = DateTimeText.format(System.currentTimeMillis()) }) { Text(stringResource(R.string.props_now)) }
            }
        },
        confirmButton = {
            TextButton(onClick = { parsed?.let(onApply) }, enabled = parsed != null) { Text(stringResource(R.string.common_apply)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

@Composable
private fun OwnerPickerDialog(
    title: String,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by remember { mutableStateOf("") }
    val context = LocalContext.current
    val entries by produceState<List<Pair<String, Int>>>(emptyList()) {
        value = withContext(Dispatchers.IO) { ownerSuggestions(context) }
    }
    val filtered = remember(entries, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) entries else entries.filter {
            it.first.lowercase().contains(q) || it.second.toString().contains(q) || AndroidIds.name(it.second).lowercase().contains(q)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    label = { Text(stringResource(R.string.props_search)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (filtered.isEmpty()) {
                    Text(
                        stringResource(R.string.search_nothing_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 16.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 360.dp)) {
                        items(filtered, key = { it.second }) { (label, id) ->
                            Row(
                                Modifier.fillMaxWidth().clickable { onPick(id) }.padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(label, style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        "${AndroidIds.name(id)} ($id)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } },
    )
}

private fun ownerSuggestions(context: Context): List<Pair<String, Int>> {
    val system = AndroidIds.suggestions()
    val apps = LinkedHashMap<Int, String>()
    runCatching {
        val pm = context.packageManager
        @Suppress("DEPRECATION")
        pm.getInstalledApplications(0).forEach { ai ->
            val id = ai.uid
            if (id >= 10000) apps.putIfAbsent(id, ai.loadLabel(pm).toString())
        }
    }
    return (system.map { it.second to it.first } + apps.entries.map { it.value to it.key }).distinctBy { it.second }.sortedBy { it.first.lowercase() }
}

private fun appLabelForUid(context: Context, id: Int): String? = runCatching {
    val pm = context.packageManager
    pm.getPackagesForUid(id)?.firstOrNull()?.let { pkg ->
        runCatching { pm.getApplicationInfo(pkg, 0).loadLabel(pm).toString() }.getOrNull()
    }
}.getOrNull()
