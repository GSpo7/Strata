package dev.cluvex.strata.core.plugin

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class PluginManifest(
    val id: String,
    val name: String,
    val version: String = "1.0",
    val author: String? = null,
    val description: String? = null,
    val api: Int = API,
    val minApp: Int,
    val entry: String? = null,
    val preUninstall: List<PluginOperation> = emptyList(),
    val icon: String? = null,
    val previewImages: List<String> = emptyList(),
    val previewVideos: List<String> = emptyList(),
) {
    companion object {
        const val API = 3
        const val MIN_APP_FLOOR = 20_000

        private val ID = Regex("[A-Za-z0-9][A-Za-z0-9._-]{0,63}")
        private val ENTRY = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+")

        private fun validateAssetPath(path: String, label: String) {
            require(path.isNotBlank() && path.length <= 200) { "invalid $label path" }
            require(!path.startsWith("/") && '\\' !in path) { "invalid $label path" }
            require(path.split('/').none { it.isEmpty() || it == "." || it == ".." }) { "invalid $label path" }
        }

        fun parse(text: String): PluginManifest {
            val manifest = PluginJson.json.decodeFromString<PluginManifest>(text)
            require(manifest.id.matches(ID)) { "invalid plugin id" }
            require(manifest.name.isNotBlank() && manifest.name.length <= 80) { "invalid plugin name" }
            require(manifest.version.isNotBlank() && manifest.version.length <= 32) { "invalid plugin version" }
            require(manifest.api in 1..API) { "unsupported plugin api" }
            manifest.author?.let { require(it.length <= 80) { "invalid plugin author" } }
            manifest.description?.let { require(it.length <= 4000) { "invalid plugin description" } }
            manifest.entry?.let { require(it.matches(ENTRY)) { "invalid plugin entry" } }
            require(manifest.minApp >= MIN_APP_FLOOR) { "minApp must be at least 2.0.0" }
            manifest.preUninstall.forEach { it.validate() }
            manifest.icon?.let { validateAssetPath(it, "icon") }
            require(manifest.previewImages.size <= 20) { "too many preview images" }
            require(manifest.previewVideos.size <= 5) { "too many preview videos" }
            manifest.previewImages.forEach { validateAssetPath(it, "preview image") }
            manifest.previewVideos.forEach { validateAssetPath(it, "preview video") }
            return manifest
        }
    }
}

@Serializable
data class PluginUi(
    val accent: String? = null,
    val wallpaperColors: Boolean? = null,
    val splash: PluginSplash? = null,
    val hideDrawer: List<String> = emptyList(),
    val hideSettings: List<String> = emptyList(),
    val shortcuts: List<PluginShortcut> = emptyList(),
)

@Serializable
data class PluginSplash(
    val title: String? = null,
    val subtitle: String? = null,
    val color: String? = null,
    val image: String? = null,
    val background: String? = null,
    val sound: String? = null,
    val durationMs: Int = 1800,
)

@Serializable
data class PluginShortcut(
    val title: String,
    val url: String? = null,
    val action: String? = null,
    @SerialName("package") val targetPackage: String? = null,
    val component: String? = null,
    val mime: String? = null,
    val uri: String? = null,
    val screen: String? = null,
    val icon: String? = null,
)

@Serializable
data class PluginActions(
    val open: Map<String, PluginOpen> = emptyMap(),
    val archives: List<String> = emptyList(),
)

@Serializable
data class PluginOpen(
    val type: String,
    val opener: String? = null,
    val action: String? = null,
    @SerialName("package") val targetPackage: String? = null,
    val component: String? = null,
    val mime: String? = null,
    val screen: String? = null,
)

@Serializable
data class PluginOperation(
    val type: String,
    val path: String? = null,
    val action: String? = null,
    @SerialName("package") val targetPackage: String? = null,
    val component: String? = null,
    val uri: String? = null,
    val mime: String? = null,
    val extras: Map<String, String> = emptyMap(),
) {
    fun validate() {
        require(type in setOf("delete", "broadcast", "start")) { "unknown uninstall action: $type" }
        when (type) {
            "delete" -> require(!path.isNullOrBlank()) { "delete action needs a path" }
            "broadcast" -> require(!action.isNullOrBlank() || !component.isNullOrBlank() || !targetPackage.isNullOrBlank()) {
                "broadcast action needs an action, package or component"
            }
            "start" -> require(
                !action.isNullOrBlank() || !component.isNullOrBlank() || !targetPackage.isNullOrBlank() || !uri.isNullOrBlank(),
            ) { "start action needs an action, package, component or uri" }
        }
        require(extras.size <= 64) { "too many intent extras" }
        extras.forEach { (key, value) ->
            require(key.isNotBlank() && key.length <= 200) { "invalid extra key" }
            require(value.length <= 20_000) { "extra value too long" }
        }
    }
}

object PluginJson {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = false
        explicitNulls = false
    }

    fun strings(text: String): Map<String, String> {
        val raw = json.decodeFromString<Map<String, String>>(text)
        require(raw.size <= 5000) { "too many text overrides" }
        val result = LinkedHashMap<String, String>()
        for ((key, value) in raw) {
            val name = StringResourceNames.normalize(key)
            require(name != null) { "invalid string resource name: $key" }
            require(value.length <= 20_000) { "text override is too long: $key" }
            result[name] = value
        }
        return result
    }

    fun ui(text: String): PluginUi {
        val ui = json.decodeFromString<PluginUi>(text)
        require(ui.accent == null || ColorCode.isValid(ui.accent)) { "invalid accent color" }
        require(ui.hideDrawer.size <= 100 && ui.hideSettings.size <= 100) { "too many hidden components" }
        require(ui.shortcuts.size <= 100) { "too many shortcuts" }
        ui.shortcuts.forEach { shortcut ->
            require(shortcut.title.isNotBlank() && shortcut.title.length <= 120) { "invalid shortcut title" }
            require(shortcut.url != null || shortcut.action != null || shortcut.screen != null) {
                "shortcut needs url, action or screen"
            }
            require(shortcut.url == null || shortcut.url.length <= 4000) { "shortcut url too long" }
            require(shortcut.icon == null || shortcut.icon.length <= 40) { "shortcut icon name too long" }
        }
        ui.splash?.let { splash ->
            require(splash.title == null || splash.title.length <= 120) { "splash title too long" }
            require(splash.subtitle == null || splash.subtitle.length <= 200) { "splash subtitle too long" }
            require(splash.color == null || ColorCode.isValid(splash.color)) { "invalid splash color" }
            require(splash.durationMs in 0..60_000) { "invalid splash duration" }
        }
        return ui
    }

    fun actions(text: String): PluginActions {
        val actions = json.decodeFromString<PluginActions>(text)
        require(actions.open.size <= 2000) { "too many open handlers" }
        actions.open.forEach { (extension, handler) ->
            require(extension.isNotBlank() && extension.length <= 40) { "invalid extension: $extension" }
            require(handler.type in setOf("builtin", "intent", "screen")) { "unknown open handler: ${handler.type}" }
            when (handler.type) {
                "builtin" -> require(!handler.opener.isNullOrBlank()) { "builtin handler needs an opener" }
                "intent" -> require(
                    !handler.action.isNullOrBlank() || !handler.targetPackage.isNullOrBlank() || !handler.component.isNullOrBlank(),
                ) { "intent handler needs an action, package or component" }
                "screen" -> require(!handler.screen.isNullOrBlank()) { "screen handler needs a screen id" }
            }
        }
        require(actions.archives.size <= 500) { "too many archive suffixes" }
        actions.archives.forEach { require(it.isNotBlank() && it.length <= 32) { "invalid archive suffix" } }
        return actions
    }
}

object ColorCode {
    fun isValue(raw: String): Boolean {
        val text = raw.trim()
        return text.matches(Regex("#([0-9a-fA-F]{6}|[0-9a-fA-F]{8})"))
    }

    fun isValid(raw: String): Boolean = isValue(raw)

    fun parse(raw: String): Int? = runCatching {
        val text = raw.trim().removePrefix("#")
        val value = text.toLong(16)
        if (text.length == 6) (0xFF000000L or value).toInt() else value.toInt()
    }.getOrNull()
}

object StringResourceNames {
    private val NAME = Regex("[A-Za-z0-9_.]+")

    fun normalize(raw: String): String? {
        val trimmed = raw.trim().removePrefix("string/")
        if (trimmed.isEmpty() || trimmed.length > 200 || !trimmed.matches(NAME)) return null
        return trimmed
    }
}
