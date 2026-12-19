package dev.cluvex.strata.core.db

import android.database.sqlite.SQLiteDatabase
import java.io.File

data class DbColumn(val name: String, val type: String)

data class DbTableInfo(val name: String, val sql: String)

data class DbResult(
    val columns: List<String>,
    val rows: List<List<String?>>,
    val message: String? = null,
)

object DatabaseEditor {

    fun open(path: String, writable: Boolean = true): SQLiteDatabase {
        val file = File(path)
        val flags = if (writable && file.canWrite()) {
            SQLiteDatabase.OPEN_READWRITE
        } else {
            SQLiteDatabase.OPEN_READONLY
        }
        return SQLiteDatabase.openDatabase(path, null, flags)
    }

    fun quote(name: String): String = "\"" + name.replace("\"", "\"\"") + "\""

    fun tables(db: SQLiteDatabase): List<DbTableInfo> {
        val out = ArrayList<DbTableInfo>()
        db.rawQuery(
            "SELECT name, COALESCE(sql, '') FROM sqlite_master WHERE type IN ('table', 'view') AND name NOT LIKE 'sqlite_%' ORDER BY name",
            null,
        ).use { c ->
            while (c.moveToNext()) out += DbTableInfo(c.getString(0), c.getString(1))
        }
        return out
    }

    fun columns(db: SQLiteDatabase, table: String): List<DbColumn> {
        val out = ArrayList<DbColumn>()
        db.rawQuery("PRAGMA table_info(${quote(table)})", null).use { c ->
            while (c.moveToNext()) {
                val nameIndex = c.getColumnIndex("name")
                val typeIndex = c.getColumnIndex("type")
                if (nameIndex >= 0) out += DbColumn(c.getString(nameIndex), if (typeIndex >= 0) c.getString(typeIndex) ?: "" else "")
            }
        }
        return out
    }

    fun readTable(db: SQLiteDatabase, table: String, limit: Int = 200, offset: Int = 0): DbResult {
        val withRowId = runCatching {
            query(db, "SELECT rowid AS _rowid_, * FROM ${quote(table)} LIMIT $limit OFFSET $offset", limit)
        }.getOrNull()
        if (withRowId != null && withRowId.columns.isNotEmpty()) return withRowId
        return query(db, "SELECT * FROM ${quote(table)} LIMIT $limit OFFSET $offset", limit)
    }

    fun query(db: SQLiteDatabase, sql: String, limit: Int = 500): DbResult {
        val cursor = db.rawQuery(sql, null)
        cursor.use { c ->
            val columns = c.columnNames.toList()
            val rows = ArrayList<List<String?>>()
            while (c.moveToNext() && rows.size < limit) {
                rows += columns.indices.map { i -> if (c.isNull(i)) null else c.getString(i) }
            }
            return DbResult(columns, rows)
        }
    }

    fun execute(db: SQLiteDatabase, sql: String): DbResult {
        val trimmed = sql.trim()
        if (trimmed.isEmpty()) return DbResult(emptyList(), emptyList())
        val upper = trimmed.uppercase()
        val returnsRows = upper.startsWith("SELECT") || upper.startsWith("WITH") || upper.startsWith("PRAGMA") || upper.startsWith("EXPLAIN")
        if (returnsRows) return query(db, trimmed)
        db.execSQL(trimmed)
        return DbResult(emptyList(), emptyList(), "OK")
    }

    fun rowIdOf(db: SQLiteDatabase, table: String): Boolean = runCatching {
        db.rawQuery("SELECT rowid FROM ${quote(table)} LIMIT 1", null).use { it.moveToFirst() || it.count == 0 }
    }.getOrDefault(false)

    fun updateRow(db: SQLiteDatabase, table: String, rowId: String, values: Map<String, String?>, rowIdColumn: String = "rowid"): Int {
        if (values.isEmpty()) return 0
        val assignments = values.keys.joinToString(", ") { "${quote(it)} = ?" }
        val args = values.values.map { it }.toTypedArray() + rowId
        return db.compileStatement("UPDATE ${quote(table)} SET $assignments WHERE ${quote(rowIdColumn)} = ?").use { statement ->
            values.values.forEachIndexed { index, value ->
                if (value == null) statement.bindNull(index + 1) else statement.bindString(index + 1, value)
            }
            statement.bindString(values.size + 1, rowId)
            statement.executeUpdateDelete()
        }
    }

    fun deleteRow(db: SQLiteDatabase, table: String, rowId: String, rowIdColumn: String = "rowid"): Int =
        db.delete(quote(table), "${quote(rowIdColumn)} = ?", arrayOf(rowId))
}
