package dev.cluvex.strata.core.plugin

import android.content.Context
import android.content.res.Resources
import android.os.Bundle
import android.util.Log
import android.view.View
import androidx.compose.runtime.mutableIntStateOf
import dev.cluvex.strata.core.model.AppearancePrefs
import dev.cluvex.strata.plugin.api.PluginFile
import dev.cluvex.strata.plugin.api.PluginFileOpener
import dev.cluvex.strata.plugin.api.PluginHost
import dev.cluvex.strata.plugin.api.PluginMenuEntry
import dev.cluvex.strata.plugin.api.PluginScreen
import dev.cluvex.strata.plugin.api.StrataPlugin
import dalvik.system.DexClassLoader
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.util.Locale

data class PluginSplashSpec(
    val pluginId: String,
    val title: String?,
    val subtitle: String?,
    val color: Int?,
    val image: File?,
    val background: File?,
    val sound: File?,
    val durationMs: Int,
)

sealed interface PluginMenuTarget {
    data class Url(val url: String) : PluginMenuTarget

    data class IntentTarget(
        val action: String?,
        val packageName: String?,
        val component: String?,
        val mime: String?,
        val uri: String?,
    ) : PluginMenuTarget

    data class Screen(val screenId: String, val args: Bundle?) : PluginMenuTarget
}

data class PluginMenu(
    val pluginId: String,
    val title: String,
    val icon: String?,
    val target: PluginMenuTarget,
)

data class PluginScreenEntry(
    val pluginId: String,
    val id: String,
    val title: String,
    val createView: (Context, Bundle?) -> View,
)

data class PluginOpenOwner(
    val pluginId: String,
    val handler: PluginOpen,
)

data class RegisteredFileOpener(
    val pluginId: String,
    val extensions: Set<String>?,
    val priority: Int,
    val opener: PluginFileOpener,
    val host: PluginHost,
) {
    fun matches(extension: String): Boolean =
        extensions == null || extensions.isEmpty() || extension.lowercase(Locale.ROOT) in extensions
}

sealed interface PluginEvent {
    data class OpenScreen(val pluginId: String, val screenId: String, val args: Bundle?) : PluginEvent

    data class Message(val text: String) : PluginEvent
}

private class Contributions(val pluginId: String) {
    lateinit var host: HostImpl
    val texts = LinkedHashMap<String, String>()
    var accent: Int? = null
    var wallpaperColors: Boolean? = null
    val screens = LinkedHashMap<String, PluginScreen>()
    val menuEntries = ArrayList<PluginMenuEntry>()
    val openers = ArrayList<RegisteredFileOpener>()
}

private class LoadedCode(
    val pluginId: String,
    val token: String,
    val loader: DexClassLoader,
    val instance: StrataPlugin,
    val contributions: Contributions,
) {
    val host: HostImpl get() = contributions.host
}

private class HostImpl(
    private val id: String,
    private val appContext: Context,
    private val contributions: Contributions,
    private val pluginDir: File,
) : PluginHost {
    override val pluginId: String get() = id

    override val context: Context get() = appContext

    override fun registerFileOpener(extensions: List<String>, priority: Int, opener: PluginFileOpener) {
        val normalized = extensions
            .map { it.trim().trimStart('.').lowercase(Locale.ROOT) }
            .filter { it.isNotEmpty() && it.length <= 40 }
            .toSet()
        contributions.openers += RegisteredFileOpener(
            pluginId = id,
            extensions = if (normalized.isEmpty() || "*" in normalized) null else normalized,
            priority = priority,
            opener = opener,
            host = this,
        )
    }

    override fun registerScreen(screen: PluginScreen) {
        if (screen.id.isBlank() || screen.id.length > 80 || screen.title.length > 120) return
        contributions.screens[screen.id] = screen
    }

    override fun registerMenuEntry(entry: PluginMenuEntry) {
        if (entry.title.isBlank() || entry.title.length > 120 || entry.screenId.isBlank()) return
        contributions.menuEntries += entry
    }

    override fun overrideText(resourceName: String, value: String) {
        val name = StringResourceNames.normalize(resourceName) ?: return
        if (value.length > 20_000) return
        contributions.texts[name] = value
    }

    override fun setAccent(color: Int) {
        contributions.accent = color
    }

    override fun setWallpaperColors(enabled: Boolean) {
        contributions.wallpaperColors = enabled
    }

    override fun openScreen(screenId: String, args: Bundle?): Boolean {
        if (screenId !in contributions.screens) return false
        PluginRuntime.emit(PluginEvent.OpenScreen(pluginId, screenId, args))
        return true
    }

    override fun showMessage(text: String) {
        PluginRuntime.emit(PluginEvent.Message(text.take(2000)))
    }

    override fun dataDir(): File = PluginStore.dataDir(appContext, pluginId).apply { mkdirs() }

    override fun pluginDir(): File = pluginDir
}

object PluginRuntime {
    private val lock = Any()

    private val revisionState = mutableIntStateOf(0)

    /**
     * Bumped after every plugin reload. Composables that read plugin overrides
     * read this value so they recompose when plugins are installed or removed.
     */
    val revision: Int get() = revisionState.intValue

    private data class Snapshot(
        val texts: Map<String, String> = emptyMap(),
        val accent: Int? = null,
        val wallpaperColors: Boolean? = null,
        val splash: PluginSplashSpec? = null,
        val hiddenDrawer: Set<String> = emptySet(),
        val hiddenSettings: Set<String> = emptySet(),
        val menus: List<PluginMenu> = emptyList(),
        val open: Map<String, PluginOpenOwner> = emptyMap(),
        val archives: Set<String> = emptySet(),
        val openers: List<RegisteredFileOpener> = emptyList(),
        val screens: Map<String, PluginScreenEntry> = emptyMap(),
    )

    @Volatile private var snapshot = Snapshot()

    private val loadedCode = LinkedHashMap<String, LoadedCode>()

    private val _events = MutableSharedFlow<PluginEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<PluginEvent> = _events.asSharedFlow()

    internal fun emit(event: PluginEvent) {
        _events.tryEmit(event)
    }

    fun reload(context: Context) {
        synchronized(lock) {
            val app = context.applicationContext
            val plugins = runCatching { PluginStore.list(app) }
                .getOrDefault(emptyList())
                .filter { it.enabled }
                .sortedWith(compareBy<InstalledPlugin> { it.installedAt }.thenBy { it.id })
            val newLoaded = LinkedHashMap<String, LoadedCode>()
            val texts = LinkedHashMap<String, String>()
            var accent: Int? = null
            var wallpaper: Boolean? = null
            var splash: PluginSplashSpec? = null
            val hiddenDrawer = LinkedHashSet<String>()
            val hiddenSettings = LinkedHashSet<String>()
            val menus = ArrayList<PluginMenu>()
            val open = LinkedHashMap<String, PluginOpenOwner>()
            val archives = LinkedHashSet<String>()
            val openers = ArrayList<RegisteredFileOpener>()
            val screens = LinkedHashMap<String, PluginScreenEntry>()

            for (plugin in plugins) {
                val code = if (plugin.manifest.entry != null && plugin.hasCode) {
                    loadCode(app, plugin)
                } else {
                    null
                }
                if (code != null) newLoaded[plugin.id] = code
                val contributions = code?.contributions

                plugin.texts.forEach { (key, value) -> texts[key] = value }
                contributions?.texts?.forEach { (key, value) -> texts[key] = value }

                plugin.ui?.uiAccent()?.let { accent = it }
                contributions?.accent?.let { accent = it }
                plugin.ui?.wallpaperColors?.let { wallpaper = it }
                contributions?.wallpaperColors?.let { wallpaper = it }

                plugin.ui?.splash?.let { spec ->
                    splash = resolveSplash(app, plugin, spec)
                }

                plugin.ui?.hideDrawer?.forEach { raw ->
                    val name = raw.trim().uppercase(Locale.ROOT)
                    if (name.isNotEmpty()) hiddenDrawer += name
                }
                plugin.ui?.hideSettings?.forEach { raw ->
                    val name = raw.trim().uppercase(Locale.ROOT)
                    if (name.isNotEmpty()) hiddenSettings += name
                }
                plugin.ui?.shortcuts?.forEach { shortcut ->
                    val target = shortcutTarget(app, plugin.id, shortcut, contributions != null) ?: return@forEach
                    menus += PluginMenu(plugin.id, shortcut.title, shortcut.icon, target)
                }
                contributions?.menuEntries?.forEach { entry ->
                    if (entry.screenId in contributions.screens) {
                        menus += PluginMenu(
                            pluginId = plugin.id,
                            title = entry.title,
                            icon = entry.icon,
                            target = PluginMenuTarget.Screen(entry.screenId, entry.arguments),
                        )
                    }
                }
                contributions?.screens?.forEach { (id, screen) ->
                    screens["${plugin.id}/$id"] = PluginScreenEntry(
                        pluginId = plugin.id,
                        id = id,
                        title = screen.title,
                        createView = { ctx, args -> screen.createView(ctx, args) },
                    )
                }
                contributions?.openers?.forEach { opener ->
                    openers += opener
                }
                plugin.actions.open.forEach { (extension, handler) ->
                    val key = extension.trim().trimStart('.').lowercase(Locale.ROOT)
                    if (key.isNotEmpty()) open[key] = PluginOpenOwner(plugin.id, handler)
                }
                plugin.actions.archives.forEach { suffix ->
                    val value = suffix.trim().lowercase(Locale.ROOT).removePrefix("*")
                    if (value.length in 2..32) archives += if (value.startsWith(".")) value else ".$value"
                }
            }

            loadedCode.clear()
            loadedCode.putAll(newLoaded)
            openers.sortByDescending { it.priority }
            snapshot = Snapshot(
                texts = texts,
                accent = accent,
                wallpaperColors = wallpaper,
                splash = splash,
                hiddenDrawer = hiddenDrawer,
                hiddenSettings = hiddenSettings,
                menus = menus,
                open = open,
                archives = archives,
                openers = openers,
                screens = screens,
            )
            revisionState.intValue++
        }
    }

    private fun loadCode(context: Context, plugin: InstalledPlugin): LoadedCode? {
        val jar = File(plugin.dir, "classes.jar")
        if (!jar.isFile) return null
        val token = "${plugin.id}:${plugin.manifest.version}:${plugin.installedAt}:${plugin.signer.fingerprint.orEmpty()}:${plugin.manifest.entry}"
        loadedCode[plugin.id]?.takeIf { it.token == token && plugin.dir.isDirectory }?.let { return it }
        val contributions = Contributions(plugin.id)
        val host = HostImpl(plugin.id, context, contributions, plugin.dir)
        contributions.host = host
        return try {
            val optimized = File(context.codeCacheDir, "plugin-dex").apply { mkdirs() }
            val loader = DexClassLoader(jar.absolutePath, optimized.absolutePath, null, context.classLoader)
            val entry = plugin.manifest.entry ?: return null
            val cls = Class.forName(entry, true, loader)
            require(StrataPlugin::class.java.isAssignableFrom(cls)) { "entry does not implement StrataPlugin" }
            val instance = cls.getDeclaredConstructor().newInstance() as StrataPlugin
            instance.onLoad(host)
            LoadedCode(plugin.id, token, loader, instance, contributions)
        } catch (t: Throwable) {
            Log.w("PluginRuntime", "plugin code failed: ${plugin.id}", t)
            null
        }
    }

    fun runUninstallHook(context: Context, pluginId: String) {
        val loaded = synchronized(lock) { loadedCode[pluginId] } ?: return
        runCatching { loaded.instance.onUninstall(loaded.host) }
            .onFailure { Log.w("PluginRuntime", "uninstall hook failed: $pluginId", it) }
        synchronized(lock) {
            if (loadedCode[pluginId] === loaded) loadedCode.remove(pluginId)
        }
    }

    fun appearance(prefs: AppearancePrefs): AppearancePrefs {
        val current = snapshot
        val accent = current.accent
        if (accent != null) {
            return prefs.copy(seed = accent, wallpaperColors = current.wallpaperColors ?: false)
        }
        val wallpaper = current.wallpaperColors ?: return prefs
        return prefs.copy(wallpaperColors = wallpaper)
    }

    fun splash(): PluginSplashSpec? = snapshot.splash

    fun menus(): List<PluginMenu> = snapshot.menus

    fun isDrawerHidden(component: String): Boolean =
        component.uppercase(Locale.ROOT) in snapshot.hiddenDrawer

    fun isSettingsPageHidden(page: String): Boolean =
        page.uppercase(Locale.ROOT) in snapshot.hiddenSettings

    fun openFor(extension: String): PluginOpenOwner? {
        val key = extension.trim().trimStart('.').lowercase(Locale.ROOT)
        return snapshot.open[key] ?: snapshot.open["*"]
    }

    fun archiveSuffixes(): Set<String> = snapshot.archives

    fun isArchive(fileName: String): Boolean {
        val lower = fileName.lowercase(Locale.ROOT)
        return snapshot.archives.any { lower.endsWith(it) }
    }

    fun screens(): Map<String, PluginScreenEntry> = snapshot.screens

    fun screen(pluginId: String, screenId: String): PluginScreenEntry? =
        snapshot.screens["$pluginId/$screenId"]

    fun hasFileOpeners(extension: String): Boolean =
        snapshot.openers.any { it.matches(extension) }

    fun openWithCode(extension: String, file: PluginFile): Boolean {
        val matching = snapshot.openers.filter { it.matches(extension) }
        for (registered in matching) {
            val handled = runCatching { registered.opener.open(registered.host, file) }
                .onFailure { Log.w("PluginRuntime", "file opener failed: ${registered.pluginId}", it) }
                .getOrDefault(false)
            if (handled) return true
        }
        return false
    }

    fun textFor(base: Resources, id: Int): String? {
        val texts = snapshot.texts
        if (texts.isEmpty()) return null
        val name = runCatching { base.getResourceEntryName(id) }.getOrNull() ?: return null
        return texts[name]
    }

    fun hasTextOverrides(context: Context): Boolean {
        val dirs = PluginStore.pluginsDir(context).listFiles()
            ?.filter { it.isDirectory && !it.name.startsWith(".") && !File(it, ".disabled").exists() }
            .orEmpty()
        return dirs.any { dir ->
            val strings = File(dir, "strings.json")
            (strings.isFile && strings.length() > 0) ||
                File(dir, "classes.jar").isFile ||
                File(dir, "classes.dex").isFile
        }
    }

    private fun PluginUi.uiAccent(): Int? = accent?.let(ColorCode::parse)

    private fun shortcutTarget(
        context: Context,
        pluginId: String,
        shortcut: PluginShortcut,
        hasScreen: Boolean,
    ): PluginMenuTarget? {
        shortcut.screen?.takeIf { it.isNotBlank() && hasScreen }?.let {
            return PluginMenuTarget.Screen(it, null)
        }
        shortcut.url?.takeIf { it.isNotBlank() }?.let { return PluginMenuTarget.Url(it) }
        if (!shortcut.action.isNullOrBlank() || !shortcut.targetPackage.isNullOrBlank() || !shortcut.component.isNullOrBlank()) {
            return PluginMenuTarget.IntentTarget(
                action = shortcut.action,
                packageName = shortcut.targetPackage,
                component = shortcut.component,
                mime = shortcut.mime,
                uri = shortcut.uri,
            )
        }
        return null
    }

    private fun resolveSplash(context: Context, plugin: InstalledPlugin, raw: PluginSplash): PluginSplashSpec {
        fun child(name: String?): File? {
            if (name.isNullOrBlank()) return null
            val base = plugin.dir.canonicalFile
            val file = File(base, name).canonicalFile
            return file.takeIf { it.isFile && it.path.startsWith(base.path + File.separator) }
        }
        return PluginSplashSpec(
            pluginId = plugin.id,
            title = raw.title?.take(120),
            subtitle = raw.subtitle?.take(200),
            color = raw.color?.let(ColorCode::parse),
            image = child(raw.image),
            background = child(raw.background),
            sound = child(raw.sound),
            durationMs = raw.durationMs.coerceIn(600, 5000),
        )
    }
}
