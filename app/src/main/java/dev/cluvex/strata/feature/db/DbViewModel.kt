package dev.cluvex.strata.feature.db

import android.app.Application
import android.database.sqlite.SQLiteDatabase
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.R
import dev.cluvex.strata.core.db.DatabaseEditor
import dev.cluvex.strata.core.db.DbColumn
import dev.cluvex.strata.core.db.DbResult
import dev.cluvex.strata.core.db.DbTableInfo
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.fs.FileAccess
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class DbUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val path: String = "",
    val readOnly: Boolean = false,
    val tables: List<DbTableInfo> = emptyList(),
    val table: String? = null,
    val columns: List<DbColumn> = emptyList(),
    val result: DbResult? = null,
    val sqlMode: Boolean = false,
    val sql: String = "",
    val message: String? = null,
)

class DbViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(DbUiState())
    val state: StateFlow<DbUiState> = _state.asStateFlow()

    private var database: SQLiteDatabase? = null
    private var cacheFile: File? = null
    private var sourceFile: File? = null
    private var writeBackAccess: FileAccess? = null
    private var rootEnabled = false

    private suspend fun privilegedAccess(rootEnabled: Boolean): FileAccess? {
        if (rootEnabled) RootManager.access()?.let { return it }
        if (RootManager.isGranted) RootManager.access()?.let { return it }
        if (ShizukuManager.isReady) ShizukuManager.access()?.let { return it }
        return null
    }

    private suspend fun persistCopiedFile() {
        val source = sourceFile ?: return
        val access = writeBackAccess ?: return
        val cache = cacheFile ?: return
        database?.close()
        database = null
        withContext(Dispatchers.IO) {
            access.openOutput(access.file(source.path)).use { output ->
                cache.inputStream().use { input -> input.copyTo(output, 256 * 1024) }
            }
        }
        database = DatabaseEditor.open(cache.path, writable = true)
    }

    fun load(path: String, rootEnabled: Boolean) {
        this.rootEnabled = rootEnabled
        _state.value = DbUiState(path = path)
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    closeDatabase()
                    cacheFile = null
                    sourceFile = null
                    writeBackAccess = null
                    val original = File(path)
                    val privileged = privilegedAccess(rootEnabled)
                    var target = original
                    var readOnly = !original.canWrite()
                    var access: FileAccess? = null
                    if ((!original.canRead() || !original.canWrite()) && privileged != null) {
                        val copy = File(getApplication<Application>().cacheDir, "db-editor/${original.name}")
                        copy.parentFile?.mkdirs()
                        if (original.canRead()) {
                            original.inputStream().use { input ->
                                copy.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
                            }
                        } else {
                            privileged.openInput(privileged.file(path)).use { input ->
                                copy.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
                            }
                        }
                        target = copy
                        cacheFile = copy
                        sourceFile = original
                        access = privileged
                        readOnly = false
                    }
                    writeBackAccess = access
                    val db = DatabaseEditor.open(target.path, writable = !readOnly)
                    database = db
                    val tables = DatabaseEditor.tables(db)
                    tables to readOnly
                }
            }
            result.onSuccess { (tables, readOnly) ->
                _state.update { it.copy(loading = false, tables = tables, readOnly = readOnly) }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = error.message ?: tr(R.string.db_open_failed)) }
            }
        }
    }

    fun selectTable(name: String?) {
        if (name == null) {
            _state.update { it.copy(table = null, columns = emptyList(), result = null, error = null) }
            return
        }
        val db = database ?: return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, table = name, error = null, result = null) }
            runCatching {
                withContext(Dispatchers.IO) {
                    val columns = DatabaseEditor.columns(db, name)
                    val rows = DatabaseEditor.readTable(db, name)
                    columns to rows
                }
            }.onSuccess { (columns, rows) ->
                _state.update { it.copy(loading = false, columns = columns, result = rows) }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = error.message ?: error.javaClass.simpleName) }
            }
        }
    }

    fun setSqlMode(enabled: Boolean) = _state.update { it.copy(sqlMode = enabled, error = null, message = null) }

    fun setSql(sql: String) = _state.update { it.copy(sql = sql) }

    fun runSql() {
        val db = database ?: return
        val sql = _state.value.sql.trim()
        if (sql.isEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null) }
            runCatching {
                val result = withContext(Dispatchers.IO) { DatabaseEditor.execute(db, sql) }
                if (result.columns.isEmpty() && writeBackAccess != null) persistCopiedFile()
                result
            }
                .onSuccess { result ->
                    _state.update { it.copy(loading = false, result = result, message = result.message) }
                }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = error.message ?: error.javaClass.simpleName) }
                }
        }
    }

    fun refreshTable() {
        val table = _state.value.table
        if (table == null) load(_state.value.path, rootEnabled) else selectTable(table)
    }

    fun updateRow(rowId: String, values: Map<String, String?>) {
        val db = database ?: return
        val table = _state.value.table ?: return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { DatabaseEditor.updateRow(db, table, rowId, values) }
                persistCopiedFile()
            }
                .onSuccess {
                    _state.update { it.copy(message = tr(R.string.db_saved)) }
                    selectTable(table)
                }
                .onFailure { error -> _state.update { it.copy(error = error.message ?: error.javaClass.simpleName) } }
        }
    }

    fun deleteRow(rowId: String) {
        val db = database ?: return
        val table = _state.value.table ?: return
        viewModelScope.launch {
            runCatching {
                withContext(Dispatchers.IO) { DatabaseEditor.deleteRow(db, table, rowId) }
                persistCopiedFile()
            }
                .onSuccess {
                    _state.update { it.copy(message = tr(R.string.db_deleted)) }
                    selectTable(table)
                }
                .onFailure { error -> _state.update { it.copy(error = error.message ?: error.javaClass.simpleName) } }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    private fun closeDatabase() {
        runCatching { database?.close() }
        database = null
    }

    override fun onCleared() {
        closeDatabase()
    }
}
