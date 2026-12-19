package dev.cluvex.strata.core.text

import android.content.Context
import dev.cluvex.strata.core.text.mtsx.MtsxCatalog

/**
 * Bridge between the MT `.mtsx` definitions and the editor language model. The
 * definitions are translated into TextMate grammars, so a language here is a
 * plain [EditorLanguage] whose scope is `source.mtsx.<grammar>`.
 */
object MtsxLanguages {

    fun init(context: Context) = MtsxCatalog.init(context)

    fun languageFor(fileName: String): EditorLanguage? {
        val lower = fileName.lowercase()
        if (!lower.contains('.')) return null
        val extension = lower.substringAfterLast('.')
        val scope = MtsxCatalog.scopeFor(extension) ?: return null
        return EditorLanguage(name = MtsxCatalog.titleFor(extension) ?: extension, scopeName = scope)
    }

    /** All grammars, one entry per primary extension, for the language picker. */
    fun all(): List<EditorLanguage> {
        val seen = HashSet<String>()
        val out = ArrayList<EditorLanguage>()
        for (extension in MtsxCatalog.extensions()) {
            val scope = MtsxCatalog.scopeFor(extension) ?: continue
            val label = MtsxCatalog.titleFor(extension) ?: extension
            if (!seen.add(label)) continue
            out += EditorLanguage(name = label, scopeName = scope)
        }
        return out.sortedBy { it.label.trimStart('\u200F').lowercase() }
    }
}
