@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)

package dev.cluvex.strata.feature.db

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.R
import dev.cluvex.strata.core.db.DbResult
import dev.cluvex.strata.core.db.DbTableInfo
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DbEditorScreen(
    path: String,
    rootEnabled: Boolean,
    onBack: () -> Unit,
    vm: DbViewModel = viewModel(),
) {
    LaunchedEffect(path) { vm.load(path, rootEnabled) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    var editing by remember { mutableStateOf<Pair<String, List<String?>>?>(null) }
    BackHandler(onBack = onBack)
    LaunchedEffect(ui.message) {
        ui.message?.let { snackbar.showSnackbar(it); vm.consumeMessage() }
    }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(ui.table ?: stringResource(R.string.db_title), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(File(path).name, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (ui.sqlMode) vm.setSqlMode(false) else if (ui.table != null) vm.selectTable(null) else onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    IconButton(onClick = { vm.setSqlMode(!ui.sqlMode) }) {
                        Icon(Icons.Rounded.Code, contentDescription = stringResource(R.string.db_sql))
                    }
                    IconButton(onClick = vm::refreshTable) {
                        Icon(Icons.Rounded.Refresh, contentDescription = stringResource(R.string.common_refresh))
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                ui.loading && ui.result == null && ui.tables.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
                ui.error != null && ui.result == null -> Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(ui.error ?: "", color = MaterialTheme.colorScheme.error)
                }
                ui.sqlMode -> SqlPanel(ui.sql, vm::setSql, vm::runSql, ui.result, ui.error)
                ui.table == null -> TableList(ui.tables, ui.readOnly, vm::selectTable)
                else -> TableView(
                    ui.result,
                    ui.table ?: "",
                    onEdit = { rowId, values -> editing = rowId to values },
                    loading = ui.loading,
                )
            }
        }
    }
    if (ui.error != null && ui.result != null) {
        Text(ui.error ?: "", color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(8.dp))
    }
    editing?.let { (rowId, values) ->
        val columns = ui.result?.columns.orEmpty()
        EditRowDialog(
            columns = columns,
            values = values,
            onSave = { updated ->
                vm.updateRow(rowId, updated)
                editing = null
            },
            onDelete = {
                vm.deleteRow(rowId)
                editing = null
            },
            onDismiss = { editing = null },
        )
    }
}

@Composable
private fun TableList(tables: List<DbTableInfo>, readOnly: Boolean, onSelect: (String) -> Unit) {
    LazyColumn(Modifier.fillMaxSize()) {
        if (readOnly) {
            item {
                Text(
                    stringResource(R.string.db_readonly),
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.padding(16.dp),
                )
            }
        }
        if (tables.isEmpty()) {
            item {
                Text(stringResource(R.string.db_no_tables), modifier = Modifier.padding(24.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        items(tables, key = { it.name }) { table ->
            ListItem(
                headlineContent = { Text(table.name) },
                supportingContent = { Text(table.sql.ifBlank { table.name }, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                leadingContent = { Icon(Icons.Rounded.TableChart, contentDescription = null) },
                modifier = Modifier.clickable { onSelect(table.name) },
            )
        }
    }
}

@Composable
private fun TableView(result: DbResult?, table: String, onEdit: (String, List<String?>) -> Unit, loading: Boolean) {
    val r = result ?: return
    val rowIdIndex = r.columns.indexOfFirst { it == "_rowid_" || it == "rowid" }
    Column(Modifier.fillMaxSize()) {
        if (loading) {
            LoadingIndicator(Modifier.padding(8.dp))
        } else {
            Text(
                stringResource(R.string.db_rows, r.rows.size),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
        ResultGrid(
            result = r,
            onRowClick = if (rowIdIndex >= 0) {
                { row -> rowIdIndex.let { idx -> row.getOrNull(idx)?.let { id -> onEdit(id, row) } } }
            } else {
                null
            },
        )
    }
}

@Composable
private fun ResultGrid(result: DbResult, onRowClick: ((List<String?>) -> Unit)? = null) {
    if (result.columns.isEmpty()) {
        Text(
            result.message ?: stringResource(R.string.db_empty),
            modifier = Modifier.padding(16.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return
    }
    val header = MaterialTheme.colorScheme.surfaceContainerHigh
    val line = MaterialTheme.colorScheme.outlineVariant
    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Row(Modifier.fillMaxWidth().background(header)) {
                result.columns.forEach { column ->
                    Text(
                        column,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = FontFamily.Monospace,
                        modifier = Modifier.width(150.dp).padding(8.dp),
                    )
                }
            }
        }
        items(result.rows) { row ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable(enabled = onRowClick != null) { onRowClick?.invoke(row) }
                    .background(line.copy(alpha = 0.12f)),
            ) {
                row.forEach { cell ->
                    Text(
                        cell ?: "NULL",
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (cell == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.width(150.dp).padding(8.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SqlPanel(sql: String, onSql: (String) -> Unit, onRun: () -> Unit, result: DbResult?, error: String?) {
    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = sql,
            onValueChange = onSql,
            label = { Text(stringResource(R.string.db_sql)) },
            placeholder = { Text(stringResource(R.string.db_sql_hint)) },
            minLines = 3,
            maxLines = 7,
            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onRun, enabled = sql.isNotBlank()) { Text(stringResource(R.string.db_run)) }
        }
        if (error != null) {
            Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
        if (result != null) {
            if (result.message != null) {
                Text(result.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            Box(Modifier.fillMaxWidth().weight(1f)) {
                ResultGrid(result)
            }
        }
    }
}

@Composable
private fun EditRowDialog(
    columns: List<String>,
    values: List<String?>,
    onSave: (Map<String, String?>) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    val fields = columns.indices.filter { columns[it] != "_rowid_" && columns[it] != "rowid" }
    var edits by remember { mutableStateOf(fields.map { indices -> values.getOrNull(indices).orEmpty() }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.db_edit_row)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEachIndexed { index, columnIndex ->
                    OutlinedTextField(
                        value = edits.getOrElse(index) { "" },
                        onValueChange = { text ->
                            edits = edits.toMutableList().also { it[index] = text }
                        },
                        label = { Text(columns[columnIndex]) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val updated = fields.mapIndexed { pos, index ->
                    val original = values.getOrNull(index)
                    val value = edits.getOrNull(pos).orEmpty()
                    columns[index] to (if (original == null && value.isEmpty()) null else value)
                }.toMap()
                onSave(updated)
            }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = {
            Row {
                TextButton(onClick = onDelete) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
            }
        },
    )
}
