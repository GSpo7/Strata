package dev.cluvex.strata.core.data

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.longOrNull

object SettingsBackup {

    const val FORMAT = "strata-settings"
    const val VERSION = 2

    private val pretty = Json { prettyPrint = true }

    data class Decoded(
        val settings: Map<String, JsonElement>,
        val bookmarks: String?,
        val favorites: String?,
    )

    fun encode(values: Map<String, Any>, bookmarks: String? = null, favorites: String? = null): String {
        val settings = values.toSortedMap().mapNotNull { (name, value) ->
            when (value) {
                is Boolean -> name to JsonPrimitive(value)
                is Int -> name to JsonPrimitive(value)
                is Long -> name to JsonPrimitive(value)
                is Float -> name to JsonPrimitive(value)
                is Double -> name to JsonPrimitive(value)
                is String -> name to JsonPrimitive(value)
                else -> null
            }
        }.toMap()
        val fields = mutableMapOf<String, JsonElement>(
            "format" to JsonPrimitive(FORMAT),
            "version" to JsonPrimitive(VERSION),
            "settings" to JsonObject(settings),
        )
        bookmarks?.let { fields["bookmarks"] = Json.parseToJsonElement(it) }
        favorites?.let { fields["favorites"] = Json.parseToJsonElement(it) }
        return pretty.encodeToString(JsonObject.serializer(), JsonObject(fields))
    }

    fun decode(text: String): Decoded {
        val root = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull()
            ?: throw IllegalArgumentException(tr(R.string.settings_backup_not_strata))
        val format = (root["format"] as? JsonPrimitive)?.takeIf { it.isString }?.content
        require(format == FORMAT) { tr(R.string.settings_backup_not_strata) }
        val version = (root["version"] as? JsonPrimitive)?.intOrNull ?: 0
        require(version in 1..VERSION) { tr(R.string.settings_backup_newer, version) }
        val settings = root["settings"] as? JsonObject ?: throw IllegalArgumentException(tr(R.string.settings_backup_empty))
        val bookmarks = (root["bookmarks"] as? JsonArray)?.toString()
        val favorites = (root["favorites"] as? JsonArray)?.toString()
        return Decoded(settings, bookmarks, favorites)
    }

    fun put(p: MutablePreferences, name: String, value: JsonElement): Boolean {
        val primitive = value as? JsonPrimitive ?: return false
        val keys = SettingsRepository.Keys
        keys.BOOLEANS.firstOrNull { it.name == name }?.let { key ->
            val v = primitive.takeUnless { it.isString }?.booleanOrNull ?: return false
            p[key] = v
            return true
        }
        keys.INTS.firstOrNull { it.name == name }?.let { key ->
            val v = primitive.takeUnless { it.isString }?.longOrNull?.takeIf { it in Int.MIN_VALUE..Int.MAX_VALUE } ?: return false
            p[key] = v.toInt()
            return true
        }
        keys.FLOATS.firstOrNull { it.name == name }?.let { key ->
            val v = primitive.takeUnless { it.isString }?.doubleOrNull?.takeIf { it.isFinite() } ?: return false
            p[key] = v.toFloat()
            return true
        }
        keys.STRINGS.firstOrNull { it.name == name }?.let { key ->
            if (!primitive.isString) return false
            p[key] = primitive.content
            return true
        }
        return false
    }

    fun known(name: String): Preferences.Key<*>? = SettingsRepository.Keys.let { k ->
        (k.BOOLEANS + k.INTS + k.FLOATS + k.STRINGS).firstOrNull { it.name == name }
    }

    fun fileName(epochMillis: Long): String =
        "strata-settings-" + java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date(epochMillis)) + ".json"
}
