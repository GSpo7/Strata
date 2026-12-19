package dev.cluvex.strata.core.termux

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.UUID

@Serializable
data class FavoriteCommand(
    val id: String,
    val name: String,
    val command: String,
    val autoRun: Boolean = false,
)

object CommandFavorites {

    private val json = Json { ignoreUnknownKeys = true }

    fun encode(list: List<FavoriteCommand>): String = json.encodeToString(list)

    fun decode(text: String?): List<FavoriteCommand> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<FavoriteCommand>>(text) }.getOrDefault(emptyList())
            .filter { it.name.isNotBlank() && it.command.isNotBlank() }
    }

    fun add(list: List<FavoriteCommand>, name: String, command: String, autoRun: Boolean): List<FavoriteCommand> {
        val entry = FavoriteCommand(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            command = command.trim(),
            autoRun = autoRun,
        )
        return list + entry
    }

    fun update(
        list: List<FavoriteCommand>,
        id: String,
        name: String,
        command: String,
        autoRun: Boolean,
    ): List<FavoriteCommand> = list.map { item ->
        if (item.id == id) item.copy(name = name.trim(), command = command.trim(), autoRun = autoRun) else item
    }

    fun remove(list: List<FavoriteCommand>, id: String): List<FavoriteCommand> = list.filterNot { it.id == id }
}

private val Context.commandFavoriteStore: DataStore<Preferences> by preferencesDataStore(name = "strata_command_favorites")

class CommandFavoriteRepository(context: Context) {

    private val appContext = context.applicationContext
    private val key = stringPreferencesKey("commands")

    val favorites: Flow<List<FavoriteCommand>> =
        appContext.commandFavoriteStore.data.map { CommandFavorites.decode(it[key]) }

    suspend fun edit(transform: (List<FavoriteCommand>) -> List<FavoriteCommand>): List<FavoriteCommand> {
        var result = emptyList<FavoriteCommand>()
        appContext.commandFavoriteStore.edit { prefs ->
            result = transform(CommandFavorites.decode(prefs[key]))
            prefs[key] = CommandFavorites.encode(result)
        }
        return result
    }

    suspend fun replaceAll(list: List<FavoriteCommand>) {
        appContext.commandFavoriteStore.edit { prefs -> prefs[key] = CommandFavorites.encode(list) }
    }
}
