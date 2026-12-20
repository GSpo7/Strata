package dev.cluvex.strata.core.text.mtsx

import java.util.regex.Pattern

/**
 * One text style of a syntax definition: foreground, background and the
 * `@B`/`@I`/`@U`/`@S` decorations.
 */
data class MtsxStyle(
    val foreground: Int? = null,
    val background: Int? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strike: Boolean = false,
) {
    fun merge(other: MtsxStyle): MtsxStyle = MtsxStyle(
        foreground = other.foreground ?: foreground,
        background = other.background ?: background,
        bold = bold || other.bold,
        italic = italic || other.italic,
        underline = underline || other.underline,
        strike = strike || other.strike,
    )
}

/** Resolves style names to concrete colours for the current theme. */
class MtsxStyleTable(private val dark: Boolean) {

    private val entries = HashMap<String, Entry>()

    private class Entry(val parent: String?, val light: MtsxStyle?, val dark: MtsxStyle?, val flags: MtsxStyle)
    private val cache = HashMap<String, MtsxStyle>()

    init {
        for ((name, style) in builtinStyles(dark)) entries[name] = Entry(null, style, style, MtsxStyle())
    }

    fun define(name: String, parent: String?, light: MtsxStyle?, dark: MtsxStyle?, flags: MtsxStyle) {
        entries[name] = Entry(parent, light, dark, flags)
        cache.clear()
    }

    fun names(): Set<String> = entries.keys

    fun style(name: String?): MtsxStyle {
        if (name == null) return MtsxStyle()
        return cache.getOrPut(name) { resolve(name, 0) }
    }

    private fun resolve(name: String, depth: Int): MtsxStyle {
        val entry = entries[name]
        if (entry == null) return builtinStyles(dark)[name] ?: MtsxStyle()
        if (depth > 8) return MtsxStyle()
        val parent = entry.parent?.let { resolve(it, depth + 1) } ?: MtsxStyle()
        val own = if (dark) entry.dark ?: entry.light else entry.light ?: entry.dark
        return parent.merge(own ?: MtsxStyle()).merge(entry.flags)
    }

    companion object {

        fun builtinStyles(dark: Boolean): Map<String, MtsxStyle> {
            fun c(light: Int, darkColor: Int) = if (dark) darkColor else light
            return mapOf(
                "default" to MtsxStyle(),
                "comment" to MtsxStyle(foreground = c(0xFF3F7F5F.toInt(), 0xFF6A9955.toInt())),
                "docComment" to MtsxStyle(c(0xFF3F7F5F.toInt(), 0xFF6A9955.toInt()), italic = true),
                "doc-comment" to MtsxStyle(c(0xFF3F7F5F.toInt(), 0xFF6A9955.toInt()), italic = true),
                "string" to MtsxStyle(c(0xFFA31515.toInt(), 0xFFCE9178.toInt())),
                "str" to MtsxStyle(c(0xFFA31515.toInt(), 0xFFCE9178.toInt())),
                "strEscape" to MtsxStyle(c(0xFFE45649.toInt(), 0xFFD7BA7D.toInt())),
                "keyword" to MtsxStyle(c(0xFF0033B3.toInt(), 0xFF569CD6.toInt())),
                "keyword2" to MtsxStyle(c(0xFF7D26CD.toInt(), 0xFFC586C0.toInt())),
                "number" to MtsxStyle(c(0xFF1750EB.toInt(), 0xFFB5CEA8.toInt())),
                "literal" to MtsxStyle(c(0xFF1750EB.toInt(), 0xFFB5CEA8.toInt())),
                "meta" to MtsxStyle(c(0xFF9E880D.toInt(), 0xFFDCDCAA.toInt())),
                "annotation" to MtsxStyle(c(0xFF9E880D.toInt(), 0xFFDCDCAA.toInt())),
                "operator" to MtsxStyle(c(0xFF666666.toInt(), 0xFFD4D4D4.toInt())),
                "!!operator" to MtsxStyle(c(0xFF666666.toInt(), 0xFFD4D4D4.toInt())),
                "variable" to MtsxStyle(c(0xFF267F99.toInt(), 0xFF9CDCFE.toInt())),
                "constant" to MtsxStyle(c(0xFF0A7D7D.toInt(), 0xFF4FC1FF.toInt())),
                "function" to MtsxStyle(c(0xFF795E26.toInt(), 0xFFDCDCAA.toInt())),
                "namespace" to MtsxStyle(c(0xFF267F99.toInt(), 0xFF4EC9B0.toInt())),
                "class" to MtsxStyle(c(0xFF267F99.toInt(), 0xFF4EC9B0.toInt())),
                "type" to MtsxStyle(c(0xFF267F99.toInt(), 0xFF4EC9B0.toInt())),
                "error" to MtsxStyle(c(0xFFD32F2F.toInt(), 0xFFF44747.toInt())),
                "todo" to MtsxStyle(c(0xFF3F7F5F.toInt(), 0xFF6A9955.toInt()), bold = true),
                "mark" to MtsxStyle(c(0xFF8B4A00.toInt(), 0xFFCE9178.toInt())),
                "quote" to MtsxStyle(c(0xFF3F7F5F.toInt(), 0xFF6A9955.toInt()), italic = true),
                "heading" to MtsxStyle(c(0xFF000080.toInt(), 0xFF569CD6.toInt()), bold = true),
                "img" to MtsxStyle(c(0xFF267F99.toInt(), 0xFF9CDCFE.toInt())),
                "url" to MtsxStyle(c(0xFF1F42BC.toInt(), 0xFF4FC1FF.toInt())),
                "tagName" to MtsxStyle(c(0xFF1F42BC.toInt(), 0xFF4FC1FF.toInt())),
                "attrName" to MtsxStyle(c(0xFF1F42BC.toInt(), 0xFF4FC1FF.toInt())),
                "propVal" to MtsxStyle(c(0xFF1750EB.toInt(), 0xFFB5CEA8.toInt())),
                "propKey" to MtsxStyle(c(0xFF7C1E8F.toInt(), 0xFFBD80B8.toInt())),
                "propName" to MtsxStyle(c(0xFF267F99.toInt(), 0xFF9CDCFE.toInt())),
                "preprocessor" to MtsxStyle(c(0xFF7D26CD.toInt(), 0xFFC586C0.toInt())),
                "preproc" to MtsxStyle(c(0xFF7D26CD.toInt(), 0xFFC586C0.toInt())),
                "directive" to MtsxStyle(c(0xFF3F7F5F.toInt(), 0xFF6A9955.toInt()), bold = true),
                "sqlKeyword" to MtsxStyle(c(0xFF0033B3.toInt(), 0xFF569CD6.toInt())),
                "sqlIdentifier" to MtsxStyle(c(0xFF267F99.toInt(), 0xFF9CDCFE.toInt())),
            )
        }

        /** `#RGB`, `#RGBA`, `#RRGGBB` or `#AARRGGBB` to an ARGB colour. */
        fun parseColor(text: String?): Int? {
            if (text == null || text.isEmpty() || text.equals("NULL", true)) return null
            val hex = text.removePrefix("#")
            val expanded = when (hex.length) {
                3 -> hex.map { "$it$it" }.joinToString("")
                4 -> hex.map { "$it$it" }.joinToString("")
                else -> hex
            }
            val value = expanded.toLongOrNull(16) ?: return null
            return when (expanded.length) {
                6 -> (0xFF000000L or value).toInt()
                8 -> value.toInt()
                else -> null
            }
        }
    }
}

/** A single compiled rule: matched text style, group styles and nested content. */
class MtsxRule(
    val match: Pattern?,
    val style: String?,
    val groupStyles: Map<Int, String>,
    val start: Pattern?,
    val startStyles: Map<Int, String>,
    val end: Pattern?,
    val endStyles: Map<Int, String>,
    val endStyle: String?,
    val childrenStyle: String?,
    val children: List<MtsxRule>,
    val matchEndFirst: Boolean = false,
    val mustMatchEnd: Boolean = false,
    val fail: Boolean = false,
    val ignoreCase: Boolean = false,
    val lineBackground: String? = null,
    val childrenSyntax: String? = null,
) {
    val isBlock: Boolean get() = start != null && end != null
}

class MtsxGrammar(
    val name: String,
    val extensions: List<String>,
    val root: List<MtsxRule>,
    val hidden: Boolean,
    val source: String,
) {
    fun ruleCount(): Int = root.size
}

/**
 * Compiles a parsed `.mtsx` document into rules. Grammar level keys that only
 * affect formatting (`codeFormatter`, `bracketPairs`, `insertSpace`, ...) are
 * ignored, they do not change how text is highlighted.
 */
object MtsxCompiler {

    private const val MAX_DEPTH = 6

    fun compile(source: String, dark: Boolean): MtsxGrammar? {
        val root = MtsxParser.parse(source) as? MtsxValue.Obj ?: return null
        val names = (root.first("name") as? MtsxValue.Arr)?.items ?: emptyList()
        val title = (names.firstOrNull() as? MtsxValue.Text)?.text ?: "Unknown"
        val extensions = names.drop(1).mapNotNull { (it as? MtsxValue.Text)?.text }.filter { it.startsWith(".") }
            .map { it.removePrefix(".").lowercase() }
        val hidden = (root.first("hide") as? MtsxValue.Ident)?.name == "true"
        val ignoreCase = (root.first("ignoreCase") as? MtsxValue.Ident)?.name == "true"
        val styles = MtsxStyleTable(dark)
        readStyles(root.all("styles"), styles)
        val defineIndex = indexDefines(root.all("defines"))
        val defines = readDefines(root.all("defines"), ignoreCase, defineIndex)
        val rules = ArrayList<MtsxRule>()
        for (comment in root.all("comment")) {
            val obj = comment as? MtsxValue.Obj ?: continue
            val addToContains = (obj.first("addToContains") as? MtsxValue.Ident)?.name != "false"
            if (!addToContains) continue
            rules += commentRules(obj, ignoreCase)
        }
        rules += readRules(root.all("contains"), defines, ignoreCase, 0, defineIndex)
        return MtsxGrammar(title, extensions, rules, hidden, source)
    }

    fun stylesOf(grammarSource: String, dark: Boolean): MtsxStyleTable {
        val table = MtsxStyleTable(dark)
        val root = MtsxParser.parse(grammarSource) as? MtsxValue.Obj ?: return table
        readStyles(root.all("styles"), table)
        return table
    }

    private fun readStyles(blocks: List<MtsxValue>, table: MtsxStyleTable) {
        for (block in blocks) {
            val groups = when (block) {
                is MtsxValue.Arr -> block.items
                is MtsxValue.Obj -> block.pairs.map { it.second }
                else -> continue
            }
            for (group in groups) {
                val nodes = when (group) {
                    is MtsxValue.Arr -> group.items
                    is MtsxValue.Obj -> group.pairs.map { it.second }
                    else -> listOf(group)
                }
                val first = nodes.firstOrNull()
                val name: String?
                var parent: String? = null
                when (first) {
                    is MtsxValue.Text -> name = first.text
                    is MtsxValue.Inherit -> {
                        name = (first.child as? MtsxValue.Text)?.text
                        parent = (first.parent as? MtsxValue.Text)?.text
                    }
                    else -> {
                        val flat = first?.let { flatten(it) }.orEmpty()
                        name = (flat.firstOrNull() as? MtsxValue.Text)?.text
                    }
                }
                if (name == null) continue
                var light: MtsxStyle? = null
                var darkStyle: MtsxStyle? = null
                val flags = MtsxStyle()
                var colourIndex = 0
                var bold = false
                var italic = false
                var underline = false
                var strike = false
                for (node in nodes.drop(1)) {
                    when (node) {
                        is MtsxValue.Inherit -> {
                            parent = (node.parent as? MtsxValue.Text)?.text ?: parent
                        }
                        is MtsxValue.Color -> {
                            val style = MtsxStyle(
                                foreground = MtsxStyleTable.parseColor(node.foreground),
                                background = MtsxStyleTable.parseColor(node.background),
                            )
                            if (colourIndex == 0) light = style else darkStyle = style
                            colourIndex++
                        }
                        is MtsxValue.Flags -> {
                            bold = bold || node.bold
                            italic = italic || node.italic
                            underline = underline || node.underline
                            strike = strike || node.strike
                        }
                        else -> Unit
                    }
                }
                val mergedFlags = flags.copy(bold = bold, italic = italic, underline = underline, strike = strike)
                table.define(name, parent, light, darkStyle, mergedFlags)
            }
        }
    }

    /** Unwraps `child > parent` chains into a flat list. */
    private fun flatten(value: MtsxValue): List<MtsxValue> = when (value) {
        is MtsxValue.Inherit -> flatten(value.child) + listOf(value.parent)
        is MtsxValue.Fail -> flatten(value.rule)
        else -> listOf(value)
    }

    private fun readDefines(
        blocks: List<MtsxValue>,
        ignoreCase: Boolean,
        defineIndex: Map<String, String>,
    ): Map<String, List<MtsxRule>> {
        val out = HashMap<String, List<MtsxRule>>()
        for (block in blocks) {
            when (block) {
                is MtsxValue.Obj -> {
                    for ((name, value) in block.pairs) {
                        val rules = when (value) {
                            is MtsxValue.Arr -> readRules(value.items, out, ignoreCase, 1, defineIndex)
                            is MtsxValue.Obj -> readRules(listOf(value), out, ignoreCase, 1, defineIndex)
                            else -> emptyList()
                        }
                        out[defineName(name)] = rules
                    }
                }
                is MtsxValue.Arr -> {
                    for (item in block.items) {
                        val obj = item as? MtsxValue.Obj ?: continue
                        for ((name, value) in obj.pairs) {
                            val rules = when (value) {
                                is MtsxValue.Obj -> readRules(listOf(value), out, ignoreCase, 1, defineIndex)
                                is MtsxValue.Arr -> readRules(value.items, out, ignoreCase, 1, defineIndex)
                                else -> emptyList()
                            }
                            out[defineName(name)] = rules
                        }
                    }
                }
                else -> Unit
            }
        }
        return out
    }

    /** Define names are referenced with or without their `#`/`:`/`!` marker. */
    private fun defineName(name: String): String =
        name.removePrefix("!").removePrefix(":").removePrefix("#")

    private fun readRules(
        items: List<MtsxValue>,
        defines: Map<String, List<MtsxRule>>,
        ignoreCase: Boolean,
        depth: Int,
        defineIndex: Map<String, String>,
    ): List<MtsxRule> {
        if (depth > MAX_DEPTH) return emptyList()
        val out = ArrayList<MtsxRule>()
        for (item in items) {
            when (item) {
                is MtsxValue.Fail -> {
                    val inner = readRules(listOf(item.rule), defines, ignoreCase, depth + 1, defineIndex)
                    out += inner.map { rule -> copyWithFail(rule) }
                }
                is MtsxValue.Obj -> out += readRule(item, defines, ignoreCase, depth, defineIndex)
                is MtsxValue.Arr -> out += readRules(item.items, defines, ignoreCase, depth + 1, defineIndex)
                else -> Unit
            }
        }
        return out
    }

    private fun copyWithFail(rule: MtsxRule): MtsxRule = MtsxRule(
        match = rule.match,
        style = rule.style,
        groupStyles = rule.groupStyles,
        start = rule.start,
        startStyles = rule.startStyles,
        end = rule.end,
        endStyles = rule.endStyles,
        endStyle = rule.endStyle,
        childrenStyle = rule.childrenStyle,
        children = rule.children,
        matchEndFirst = rule.matchEndFirst,
        mustMatchEnd = rule.mustMatchEnd,
        fail = true,
        ignoreCase = rule.ignoreCase,
        lineBackground = rule.lineBackground,
        childrenSyntax = rule.childrenSyntax,
    )

    private fun readRule(
        obj: MtsxValue.Obj,
        defines: Map<String, List<MtsxRule>>,
        parentIgnoreCase: Boolean,
        depth: Int,
        defineIndex: Map<String, String>,
    ): List<MtsxRule> {
        val include = (obj.first("include") as? MtsxValue.Text)?.text
        if (include != null) {
            val key = defineName(include)
            val referenced = defines[key] ?: return emptyList()
            return referenced.map { rule ->
                MtsxRule(
                    match = rule.match,
                    style = rule.style,
                    groupStyles = rule.groupStyles,
                    start = rule.start,
                    startStyles = rule.startStyles,
                    end = rule.end,
                    endStyles = rule.endStyles,
                    endStyle = rule.endStyle,
                    childrenStyle = rule.childrenStyle,
                    children = rule.children,
                    matchEndFirst = rule.matchEndFirst,
                    mustMatchEnd = rule.mustMatchEnd,
                    fail = rule.fail,
                    ignoreCase = rule.ignoreCase,
                    lineBackground = rule.lineBackground,
                    childrenSyntax = rule.childrenSyntax,
                )
            }
        }

        val ignoreCase = parentIgnoreCase || (obj.first("ignoreCase") as? MtsxValue.Ident)?.name == "true"
        val children = readRules(obj.all("contains"), defines, ignoreCase, depth + 1, defineIndex)
        val groupName = (obj.first("group") as? MtsxValue.Text)?.text
        val isGroupContainer = obj.first("group") != null && obj.first("match") == null &&
            obj.first("start") == null && children.isNotEmpty()
        if (isGroupContainer || (obj.first("match") == null && obj.first("start") == null && (children.isNotEmpty() || groupName != null))) {
            val style = styleNameOf(obj)
            if (children.isEmpty() && obj.first("contains") == null) return emptyList()
            return listOf(
                MtsxRule(
                    match = null,
                    style = style,
                    groupStyles = emptyMap(),
                    start = null,
                    startStyles = emptyMap(),
                    end = null,
                    endStyles = emptyMap(),
                    endStyle = null,
                    childrenStyle = (obj.first("childrenStyle") as? MtsxValue.Text)?.text,
                    children = children,
                    mustMatchEnd = (obj.first("mustMatchEnd") as? MtsxValue.Ident)?.name == "true",
                    ignoreCase = ignoreCase,
                    lineBackground = (obj.first("lineBackground") as? MtsxValue.Text)?.text,
                    childrenSyntax = childrenSyntaxOf(obj),
                )
            )
        }

        val endPattern = (obj.first("end") as? MtsxValue.Obj)?.let { patternOf(it, ignoreCase, null, defineIndex) }
        val startPattern = (obj.first("start") as? MtsxValue.Obj)?.let { patternOf(it, ignoreCase, null, defineIndex) }
        val matchPattern = obj.first("match")?.let { patternOf(it, ignoreCase, obj, defineIndex)?.pattern }
        val style = styleNameOf(obj)
        val groupStyles = groupStylesOf(obj)
        return listOf(
            MtsxRule(
                match = matchPattern,
                style = style,
                groupStyles = groupStyles,
                start = startPattern?.pattern,
                startStyles = startPattern?.styles ?: emptyMap(),
                end = endPattern?.pattern,
                endStyles = endPattern?.styles ?: emptyMap(),
                endStyle = endPattern?.style,
                childrenStyle = (obj.first("childrenStyle") as? MtsxValue.Text)?.text ?: if (startPattern != null) style else null,
                children = children,
                matchEndFirst = (obj.first("matchEndFirst") as? MtsxValue.Ident)?.name == "true",
                mustMatchEnd = (obj.first("mustMatchEnd") as? MtsxValue.Ident)?.name == "true",
                ignoreCase = ignoreCase,
                lineBackground = (obj.first("lineBackground") as? MtsxValue.Text)?.text,
                childrenSyntax = childrenSyntaxOf(obj),
            )
        )
    }

    /** `childrenSyntax` names the grammar embedded into this block. */
    private fun childrenSyntaxOf(obj: MtsxValue.Obj): String? {
        val raw = obj.first("childrenSyntax") ?: return null
        val name = when (raw) {
            is MtsxValue.Text -> raw.text
            is MtsxValue.Obj -> raw.pairs.firstNotNullOfOrNull { (key, value) ->
                if (key == "capture") null else (value as? MtsxValue.Text)?.text?.takeIf { it.isNotBlank() }
            }
            else -> null
        } ?: return null
        val cleaned = name.substringBefore('/')
        return cleaned.ifBlank { null }
    }

    private fun styleNameOf(obj: MtsxValue.Obj): String? =
        (obj.first("style") as? MtsxValue.Text)?.text ?: (obj.first("color") as? MtsxValue.Text)?.text

    private fun groupStylesOf(obj: MtsxValue.Obj): Map<Int, String> {
        val out = LinkedHashMap<Int, String>()
        for ((key, value) in obj.pairs) {
            val index = key.toIntOrNull() ?: continue
            val name = when (value) {
                is MtsxValue.Text -> value.text
                is MtsxValue.Obj -> {
                    // {0: {include: "..."}} style references are resolved lazily elsewhere
                    (value.first("include") as? MtsxValue.Text)?.text
                }
                else -> null
            } ?: continue
            if (name == "default" || name.endsWith("Styl")) out[index] = name
            else out[index] = name
        }
        return out
    }

    private class CompiledPattern(val pattern: Pattern, val styles: Map<Int, String>, val style: String?)

    private fun patternOf(
        value: MtsxValue,
        ignoreCase: Boolean,
        owner: MtsxValue.Obj? = null,
        defineIndex: Map<String, String> = emptyMap(),
    ): CompiledPattern? {
        if (value is MtsxValue.Obj) {
            val include = (value.first("include") as? MtsxValue.Text)?.text
            if (include != null) {
                val body = defineIndex[defineName(include)] ?: return null
                val pattern = compilePattern(body, ignoreCase) ?: return null
                return CompiledPattern(pattern, emptyMap(), null)
            }
            val patternValue = value.first("match") ?: return null
            val styles = LinkedHashMap<Int, String>()
            for ((key, entry) in value.pairs) {
                val index = key.toIntOrNull() ?: continue
                (entry as? MtsxValue.Text)?.let { styles[index] = it.text }
            }
            val text = regexText(patternValue, defineIndex)
            val compiled = compilePattern(text, ignoreCase) ?: return null
            return CompiledPattern(compiled, styles, (value.first("style") as? MtsxValue.Text)?.text)
        }
        val text = regexText(value, defineIndex)
        val pattern = compilePattern(text, ignoreCase) ?: return null
        val styles = LinkedHashMap<Int, String>()
        if (owner != null) {
            val style = (owner.first("style") as? MtsxValue.Text)?.text ?: (owner.first("color") as? MtsxValue.Text)?.text
            if (style != null) styles[0] = style
        }
        return CompiledPattern(pattern, styles, null)
    }

    /** Turns a value tree into a regular expression body, resolving `include`. */
    private fun regexText(value: MtsxValue, defineIndex: Map<String, String>, depth: Int = 0): String = when (value) {
        is MtsxValue.Regex -> value.body
        is MtsxValue.Text -> value.text
        is MtsxValue.Builtin -> MtsxParser.builtinRegex(value.name)
        is MtsxValue.Ident -> when (value.name) {
            "true", "false" -> value.name
            else -> MtsxParser.escapeRegex(value.name)
        }
        is MtsxValue.Include -> if (depth > 8) "(?!)" else defineIndex[value.name] ?: "(?!)"
        is MtsxValue.Var -> "(?!)"
        is MtsxValue.Concat -> value.parts.joinToString("") { part -> regexText(part, defineIndex, depth) }
        is MtsxValue.Obj -> value.first("match")?.let { inner -> regexText(inner, defineIndex, depth + 1) } ?: ""
        is MtsxValue.Num -> value.value.toString()
        is MtsxValue.Inherit -> regexText(value.child, defineIndex, depth)
        is MtsxValue.Fail -> regexText(value.rule, defineIndex, depth)
        else -> ""
    }

    /** Defines may reference each other, so the index is rebuilt until it settles. */
    private fun indexDefines(blocks: List<MtsxValue>): Map<String, String> {
        val raw = LinkedHashMap<String, MtsxValue>()
        for (block in blocks) {
            when (block) {
                is MtsxValue.Obj -> block.pairs.forEach { raw[it.first] = it.second }
                is MtsxValue.Arr -> block.items.forEach { item ->
                    (item as? MtsxValue.Obj)?.pairs?.forEach { raw[it.first] = it.second }
                }
                else -> Unit
            }
        }
        val out = HashMap<String, String>()
        repeat(4) {
            for ((name, value) in raw) {
                val body = defineBody(value, out)
                if (body.isNotEmpty()) out[name] = body
            }
        }
        return out
    }

    private fun defineBody(value: MtsxValue, defineIndex: Map<String, String>): String = when (value) {
        is MtsxValue.Arr -> value.items.mapNotNull { item ->
            val obj = item as? MtsxValue.Obj ?: return@mapNotNull null
            val rule = obj.first("match") ?: obj.first("start") ?: return@mapNotNull null
            "(?:" + regexText(rule, defineIndex, 1) + ")"
        }.joinToString("|")
        is MtsxValue.Obj -> value.first("match")?.let { regexText(it, defineIndex, 1) } ?: ""
        else -> regexText(value, defineIndex)
    }

    private fun compilePattern(body: String, ignoreCase: Boolean): Pattern? {
        val flags = if (ignoreCase) Pattern.CASE_INSENSITIVE or Pattern.UNICODE_CASE else 0
        val pattern = normalizePattern(translateInlineFlags(body))
        return try {
            Pattern.compile(pattern, flags)
        } catch (_: RuntimeException) {
            null
        }
    }

    private val inlineFlags = Regex("\\(\\?([imsxU-]+)\\)")

    /**
     * MT definitions use Java/PCRE inline flags; Oniguruma used by the editor
     * has no `s` option and always treats `^`/`$` as line anchors. Map `s`
     * (dot-all) to Oniguruma's `m` and drop Java's `m`.
     */
    private fun translateInlineFlags(body: String): String = inlineFlags.replace(body) { match ->
        val flags = match.groupValues[1]
        val negative = flags.startsWith("-")
        val letters = if (negative) flags.drop(1) else flags
        if (negative) {
            val rest = letters.filter { it != 'm' && it != 's' }.toSet().joinToString("")
            if (rest.isEmpty()) "" else "(?-$rest)"
        } else {
            val out = buildString {
                if ('s' in letters) append('m')
                for (c in "ix") if (c in letters && c !in this) append(c)
            }
            if (out.isEmpty()) "" else "(?$out)"
        }
    }

    private val JAVA_PROPERTIES = mapOf(
        "javaUnicodeIdentifierStart" to "\\p{L}\\p{Nl}",
        "javaUnicodeIdentifierPart" to "\\p{L}\\p{Nl}\\p{Nd}\\p{Mn}\\p{Mc}\\p{Pc}\\x{200C}\\x{200D}",
        "javaJavaIdentifierStart" to "\\p{L}\\p{Nl}\\p{Sc}\\p{Pc}",
        "javaJavaIdentifierPart" to "\\p{L}\\p{Nl}\\p{Sc}\\p{Pc}\\p{Nd}\\p{Mn}\\p{Mc}\\x{200C}\\x{200D}",
        "javaLetter" to "\\p{L}",
        "javaLetterOrDigit" to "\\p{L}\\p{Nd}",
        "javaDigit" to "\\p{Nd}",
        "javaLowerCase" to "\\p{Ll}",
        "javaUpperCase" to "\\p{Lu}",
        "javaTitleCase" to "\\p{Lt}",
        "javaSpaceChar" to "\\p{Z}",
        "javaWhitespace" to "\\s",
        "javaISOControl" to "\\x{0000}-\\x{001F}\\x{007F}-\\x{009F}",
        "javaIdentifierIgnorable" to "\\x{0000}-\\x{0008}\\x{000E}-\\x{001B}\\x{007F}-\\x{009F}\\p{Cf}",
    )

    private fun isHex(c: Char): Boolean = c in '0'..'9' || c in 'a'..'f' || c in 'A'..'F'

    /**
     * Rewrites Java-only regex constructs into their Oniguruma equivalents.
     * Generated TextMate grammars are tokenized by Oniguruma/Joni, which
     * rejects Java character properties such as `\p{javaUnicodeIdentifierPart}`
     * and misparses a `\uXXXX` range endpoint next to a codepoint escape.
     */
    private fun normalizePattern(body: String): String {
        val out = StringBuilder(body.length + 16)
        var inClass = false
        var index = 0
        while (index < body.length) {
            val c = body[index]
            if (c == '\\' && index + 1 < body.length) {
                val next = body[index + 1]
                if (next == 'p' || next == 'P') {
                    val close = if (index + 2 < body.length && body[index + 2] == '{') body.indexOf('}', index + 3) else -1
                    if (close > index + 3) {
                        val mapped = JAVA_PROPERTIES[body.substring(index + 3, close)]
                        if (mapped != null) {
                            if (next == 'p') {
                                if (inClass) out.append(mapped) else out.append('[').append(mapped).append(']')
                            } else if (!inClass) {
                                out.append("[^").append(mapped).append(']')
                            } else {
                                out.append(body, index, close + 1)
                            }
                            index = close + 1
                            continue
                        }
                    }
                } else if (next == 'u' && index + 6 <= body.length &&
                    body.substring(index + 2, index + 6).all(::isHex)
                ) {
                    out.append("\\x{").append(body, index + 2, index + 6).append('}')
                    index += 6
                    continue
                } else if (next == 'U' && index + 10 <= body.length &&
                    body.substring(index + 2, index + 10).all(::isHex)
                ) {
                    out.append("\\x{").append(body, index + 2, index + 10).append('}')
                    index += 10
                    continue
                } else if (next == '\\') {
                    out.append("\\\\")
                    index += 2
                    continue
                }
                out.append('\\').append(next)
                index += 2
                continue
            }
            if (c == '[' && !inClass) inClass = true
            else if (c == ']' && inClass) inClass = false
            out.append(c)
            index++
        }
        return out.toString()
    }

    private fun commentRules(obj: MtsxValue.Obj, ignoreCase: Boolean): List<MtsxRule> {
        val start = (obj.first("startsWith") as? MtsxValue.Text)?.text ?: return emptyList()
        val end = (obj.first("endsWith") as? MtsxValue.Text)?.text
        val startPattern = compilePattern(MtsxParser.escapeRegex(start), ignoreCase) ?: return emptyList()
        if (end == null) {
            val single = compilePattern(MtsxParser.escapeRegex(start) + "[^\\n]*", ignoreCase) ?: return emptyList()
            return listOf(
                MtsxRule(
                    match = single,
                    style = "comment",
                    groupStyles = emptyMap(),
                    start = null,
                    startStyles = emptyMap(),
                    end = null,
                    endStyles = emptyMap(),
                    endStyle = null,
                    childrenStyle = null,
                    children = emptyList(),
                )
            )
        }
        val endPattern = compilePattern(MtsxParser.escapeRegex(end), ignoreCase) ?: return emptyList()
        return listOf(
            MtsxRule(
                match = null,
                style = "comment",
                groupStyles = emptyMap(),
                start = startPattern,
                startStyles = mapOf(0 to "comment"),
                end = endPattern,
                endStyles = mapOf(0 to "comment"),
                endStyle = "comment",
                childrenStyle = "comment",
                children = emptyList(),
            )
        )
    }
}
