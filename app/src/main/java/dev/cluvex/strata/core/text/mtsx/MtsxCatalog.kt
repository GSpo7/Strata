package dev.cluvex.strata.core.text.mtsx

import android.content.Context

/**
 * Loads the `.mtsx` syntax definitions shipped in `assets/mtsx` and translates
 * them into TextMate grammars once. The style tables are resolved per theme
 * brightness, because MT styles carry a light and a dark colour.
 */
object MtsxCatalog {

    private const val ROOT = "mtsx"

    private data class Loaded(
        val asset: String,
        val id: String,
        val title: String,
        val extensions: List<String>,
        val scope: String,
        val grammarJson: String,
        val styleNames: Set<String>,
        val hidden: Boolean,
    )

    private val lock = Any()
    private var assets: android.content.res.AssetManager? = null
    private var loaded: List<Loaded>? = null
    private var byExtension: Map<String, Loaded> = emptyMap()
    private val styledScopes = HashMap<Boolean, Map<String, MtsxStyle>>()

    fun init(context: Context) {
        assets = context.applicationContext.assets
    }

    /** Loads every definition; call from a background dispatcher. */
    fun warm() {
        ensureLoaded()
    }

    fun isReady(): Boolean = loaded != null

    fun title(extension: String): String? = byExtension[extension.lowercase()]?.title

    fun extensions(): List<String> = byExtension.keys.sorted()

    fun hasExtension(extension: String): Boolean = byExtension.containsKey(extension.lowercase())

    fun scopeFor(extension: String): String? = byExtension[extension.lowercase()]?.scope

    fun titleFor(extension: String): String? = byExtension[extension.lowercase()]?.title

    /** Every selectable grammar, in asset order. */
    fun all(): List<MtsxTextMateGrammar> = ensureLoaded().filter { !it.hidden && it.extensions.isNotEmpty() }.map {
        MtsxTextMateGrammar(it.id, it.title, it.extensions, it.scope, it.grammarJson)
    }

    /**
     * Scope to style mapping for [dark], covering the styles every grammar
     * references. Cached: theme switches and editor loads reuse it.
     */
    fun styledScopes(dark: Boolean): Map<String, MtsxStyle> {
        synchronized(lock) {
            styledScopes[dark]?.let { return it }
        }
        val manager = assets ?: return emptyMap()
        val out = LinkedHashMap<String, MtsxStyle>()
        for (entry in ensureLoaded()) {
            val source = runCatching { manager.open(entry.asset).bufferedReader().use { it.readText() } }.getOrNull()
                ?: continue
            val table = MtsxCompiler.stylesOf(source, dark)
            for (style in entry.styleNames) {
                out[MtsxTextMate.scopeOfStyle(entry.id, style)] = table.style(style)
            }
        }
        synchronized(lock) {
            styledScopes[dark] = out
        }
        return out
    }

    private fun ensureLoaded(): List<Loaded> {
        loaded?.let { return it }
        val manager = assets ?: return emptyList()
        synchronized(lock) {
            loaded?.let { return it }
            val names: Array<String> = runCatching { manager.list(ROOT) }.getOrNull() ?: emptyArray()
            val parsed = ArrayList<LoadedGrammar>()
            for (name in names.sorted()) {
                if (!name.endsWith(".mtsx", ignoreCase = true)) continue
                val asset = "$ROOT/$name"
                val source = runCatching {
                    manager.open(asset).bufferedReader().use { it.readText() }
                }.getOrNull() ?: continue
                val grammar = runCatching { MtsxCompiler.compile(source, false) }.getOrNull() ?: continue
                parsed += LoadedGrammar(asset, MtsxTextMate.idOf(name), grammar)
            }
            val titleIds = HashMap<String, String>()
            val extensionIds = HashMap<String, String>()
            for (entry in parsed) {
                titleIds.putIfAbsent(entry.grammar.name.lowercase(), entry.id)
                for (extension in entry.grammar.extensions) extensionIds.putIfAbsent(extension, entry.id)
            }
            val entries = ArrayList<Loaded>()
            val extensionMap = HashMap<String, Loaded>()
            for (entry in parsed) {
                val grammar = entry.grammar
                val json = runCatching {
                    MtsxTextMate.grammar(grammar, entry.id) { name ->
                        titleIds[name.lowercase()] ?: extensionIds[name.lowercase().removePrefix(".")]
                    }
                }.getOrNull() ?: continue
                val loadedEntry = Loaded(
                    asset = entry.asset,
                    id = entry.id,
                    title = grammar.name,
                    extensions = grammar.extensions,
                    scope = MtsxTextMate.scopeOfGrammar(entry.id),
                    grammarJson = json,
                    styleNames = MtsxTextMate.styleNames(grammar),
                    hidden = grammar.hidden,
                )
                entries += loadedEntry
                if (grammar.hidden || grammar.extensions.isEmpty()) continue
                for (extension in grammar.extensions) extensionMap.putIfAbsent(extension, loadedEntry)
            }
            byExtension = extensionMap
            loaded = entries
            return entries
        }
    }

    private class LoadedGrammar(val asset: String, val id: String, val grammar: MtsxGrammar)
}
/** A `.mtsx` definition translated into TextMate grammar JSON. */
data class MtsxTextMateGrammar(
    val id: String,
    val title: String,
    val extensions: List<String>,
    val scope: String,
    val json: String,
)
