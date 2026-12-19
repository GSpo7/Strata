package dev.cluvex.strata.core.text.mtsx

/**
 * Parser for the `.mtsx` syntax definition format used by MT Manager.
 *
 * The format is a brace-based document: `{ key: value, ... }`. Keys can repeat
 * (`comment:` twice), values can be objects, arrays, strings, regular
 * expression literals, numbers, `#NAME#` built-ins, `#RRGGBB#RRGGBB` colors and
 * `@BIU` font flags. Concatenation with `+` joins regular expression pieces.
 */
sealed interface MtsxValue {

    data class Obj(val pairs: List<Pair<String, MtsxValue>>) : MtsxValue {
        fun all(key: String): List<MtsxValue> = pairs.filter { it.first == key }.map { it.second }
        fun first(key: String): MtsxValue? = pairs.firstOrNull { it.first == key }?.second
    }

    data class Arr(val items: List<MtsxValue>) : MtsxValue

    data class Text(val text: String) : MtsxValue

    data class Num(val value: Int) : MtsxValue

    /** Regular expression literal, [body] without the surrounding slashes. */
    data class Regex(val body: String) : MtsxValue

    /** `#RRGGBB` / `#RRGGBB#AARRGGBB` pair; a null part means "inherit". */
    data class Color(val foreground: String?, val background: String?) : MtsxValue

    data class Flags(val bold: Boolean, val italic: Boolean, val underline: Boolean, val strike: Boolean) : MtsxValue

    /** `#JAVA_QUOTED_STRING#` style macro, kept unresolved until compilation. */
    data class Builtin(val name: String) : MtsxValue

    /** `child > parent` style inheritance inside a `styles:` array. */
    data class Inherit(val child: MtsxValue, val parent: MtsxValue) : MtsxValue

    /** `rule => FAIL` marks a rule that cancels the surrounding block. */
    data class Fail(val rule: MtsxValue, val marker: MtsxValue) : MtsxValue

    data class Ident(val name: String) : MtsxValue

    /** Regex pieces joined with `+`, resolved against `defines` while compiling. */
    data class Concat(val parts: List<MtsxValue>) : MtsxValue

    /** `include("name")` embeds another define inside a concatenated regex. */
    data class Include(val name: String) : MtsxValue

    /** `var("name")` refers to a capture of the surrounding block rule. */
    data class Var(val name: String) : MtsxValue
}

class MtsxParseException(message: String, val offset: Int) : Exception("$message at $offset")

class MtsxParser(private val source: String) {

    private var index = 0
    private var newlineSeen = false

    fun parse(): MtsxValue {
        skipTrivia()
        val value = if (peek() == '{') readObject() else readValue()
        skipTrivia()
        return value
    }

    private fun peek(): Char = if (index < source.length) source[index] else '\u0000'

    private fun skipTrivia() {
        while (index < source.length) {
            val c = source[index]
            if (c == ' ' || c == '\t' || c == '\r' || c == '\n') {
                if (c == '\n') newlineSeen = true
                index++
            } else if (c == '/' && index + 1 < source.length && source[index + 1] == '/') {
                while (index < source.length && source[index] != '\n') index++
                newlineSeen = true
            } else {
                return
            }
        }
    }

    /** Entries may follow each other without any separator, so only `}` ends a block. */
    private fun canStartToken(c: Char): Boolean =
        c == '{' || c == '[' || c == '"' || c == '\'' || c == '/' || c == '#' || c == '@' ||
            c == '<' || c.isDigit() || c.isLetter() || c == '_'

    /**
     * MT definitions use newlines instead of commas between entries, so a
     * separator only needs to be dropped when the entry really started on a
     * fresh line. Everything else stays strict to keep the grammar honest.
     */
    private fun readObject(): MtsxValue.Obj {
        expect('{')
        val pairs = ArrayList<Pair<String, MtsxValue>>()
        while (true) {
            skipTrivia()
            val c = peek()
            if (c == '}') {
                index++
                return MtsxValue.Obj(pairs)
            }
            if (c == '\u0000') throw MtsxParseException("unclosed object", index)
            newlineSeen = false
            val key = readKey()
            skipTrivia()
            when {
                peek() == ':' -> index++
                peek() == '=' && index + 1 < source.length && source[index + 1] == '>' -> index += 2
                else -> throw MtsxParseException("expected ':'", index)
            }
            skipTrivia()
            val value = if (key == "styles" && peek() == '[') readStyleList() else readValue()
            pairs += key to value
            skipTrivia()
            when {
                peek() == ',' -> index++
                peek() == '}' -> Unit
                peek() == '\u0000' -> throw MtsxParseException("unclosed object", index)
                canStartToken(peek()) -> Unit
                else -> throw MtsxParseException("unexpected '${peek()}' after value", index)
            }
            newlineSeen = false
        }
    }

    private fun readKey(): String {
        skipTrivia()
        val c = peek()
        return when {
            c == '"' || c == '\'' -> readString()
            c.isDigit() -> {
                val start = index
                while (index < source.length && source[index].isDigit()) index++
                source.substring(start, index)
            }
            else -> {
                val start = index
                while (index < source.length && (source[index].isLetterOrDigit() || source[index] == '_')) index++
                if (start == index) throw MtsxParseException("expected key", index)
                source.substring(start, index)
            }
        }
    }

    private fun readValue(): MtsxValue {
        skipTrivia()
        var value = readPrimary()
        skipTrivia()
        while (true) {
            when (peek()) {
                '+' -> {
                    index++
                    val next = readPrimary()
                    val parts = ArrayList<MtsxValue>()
                    when (value) {
                        is MtsxValue.Concat -> parts += value.parts
                        else -> parts += value
                    }
                    parts += next
                    value = MtsxValue.Concat(parts)
                }
                '>' -> {
                    index++
                    val parent = readPrimary()
                    value = MtsxValue.Inherit(value, parent)
                }
                '=' -> {
                    if (index + 1 < source.length && source[index + 1] == '>' &&
                        (value is MtsxValue.Obj || value is MtsxValue.Arr || value is MtsxValue.Num ||
                            value is MtsxValue.Text)
                    ) {
                        index += 2
                        val marker = readPrimary()
                        value = MtsxValue.Fail(value, marker)
                    } else {
                        return value
                    }
                }
                else -> return value
            }
            skipTrivia()
        }
    }

    private fun readPrimary(): MtsxValue {
        skipTrivia()
        val c = peek()
        return when {
            c == '{' -> readObject()
            c == '[' -> readArray()
            c == '"' || c == '\'' -> MtsxValue.Text(readString())
            c == '/' -> MtsxValue.Regex(readRegex())
            c == '#' -> readHash()
            c == '@' -> readFlags()
            c == '<' -> readAngle()
            c.isDigit() -> {
                val start = index
                while (index < source.length && source[index].isDigit()) index++
                MtsxValue.Num(source.substring(start, index).toIntOrNull() ?: 0)
            }
            c.isLetter() || c == '_' -> readWord()
            else -> throw MtsxParseException("unexpected '$c'", index)
        }
    }

    private fun readArray(): MtsxValue.Arr {
        expect('[')
        val items = ArrayList<MtsxValue>()
        while (true) {
            skipTrivia()
            if (peek() == ']') {
                index++
                return MtsxValue.Arr(items)
            }
            if (peek() == '\u0000') throw MtsxParseException("unclosed array", index)
            newlineSeen = false
            val cursor = index
            val first = readValue()
            when {
                peek() == ':' -> {
                    val key = (first as? MtsxValue.Text)?.text
                        ?: throw MtsxParseException("expected name before ':'", cursor)
                    index++
                    items += MtsxValue.Obj(listOf(key to readValue()))
                }
                first is MtsxValue.Fail && first.rule is MtsxValue.Text && first.marker is MtsxValue.Text -> {
                    items += MtsxValue.Obj(listOf((first.rule as MtsxValue.Text).text to first.marker))
                }
                else -> items += first
            }
            skipTrivia()
            when {
                peek() == ',' -> index++
                peek() == ']' -> Unit
                peek() == '\u0000' -> throw MtsxParseException("unclosed array", index)
                canStartToken(peek()) -> Unit
                else -> throw MtsxParseException("unexpected '${peek()}' in array", index)
            }
            newlineSeen = false
        }
    }

    /** `styles:` groups tokens by line, every line is one style definition. */
    private fun readStyleList(): MtsxValue.Arr {
        expect('[')
        val groups = ArrayList<MtsxValue>()
        while (true) {
            skipTrivia()
            if (peek() == ']') {
                index++
                return MtsxValue.Arr(groups)
            }
            if (peek() == '\u0000') throw MtsxParseException("unclosed styles", index)
            val tokens = ArrayList<MtsxValue>()
            tokens += readStyleToken()
            while (true) {
                skipTrivia()
                val c = peek()
                if (newlineSeen || c == ']' || c == '\u0000') break
                if (c == ',') {
                    index++
                    continue
                }
                tokens += readStyleToken()
            }
            groups += MtsxValue.Arr(tokens)
        }
    }

    private fun readStyleToken(): MtsxValue {
        newlineSeen = false
        val base = readPrimary()
        val afterBase = index
        skipTrivia()
        if (!newlineSeen && peek() == '>') {
            index++
            skipTrivia()
            return MtsxValue.Inherit(base, readPrimary())
        }
        index = afterBase
        newlineSeen = false
        return base
    }

    private fun readWord(): MtsxValue {
        val start = index
        while (index < source.length && (source[index].isLetterOrDigit() || source[index] == '_')) index++
        val word = source.substring(start, index)
        skipTrivia()
        if (peek() != '(') return MtsxValue.Ident(word)
        index++
        val args = ArrayList<String>()
        while (true) {
            skipTrivia()
            if (peek() == ')') {
                index++
                break
            }
            if (peek() == '\u0000') throw MtsxParseException("unclosed call", index)
            when {
                peek() == '"' || peek() == '\'' -> args += readString()
                peek() == ',' -> index++
                else -> {
                    val s = index
                    while (index < source.length && source[index] != ',' && source[index] != ')') index++
                    args += source.substring(s, index).trim()
                }
            }
        }
        return when (word) {
            "keywordsToRegex" -> MtsxValue.Regex(keywordsRegex(args))
            "include" -> MtsxValue.Include(args.firstOrNull().orEmpty())
            "var" -> MtsxValue.Var(args.firstOrNull().orEmpty())
            else -> MtsxValue.Ident(word)
        }
    }

    private fun readString(): String {
        val quote = peek()
        index++
        val out = StringBuilder()
        while (index < source.length) {
            val c = source[index]
            when {
                c == '\\' && index + 1 < source.length -> {
                    val next = source[index + 1]
                    index += 2
                    when (next) {
                        'n' -> out.append('\n')
                        't' -> out.append('\t')
                        'r' -> out.append('\r')
                        else -> out.append(next)
                    }
                }
                c == quote -> {
                    index++
                    return out.toString()
                }
                else -> {
                    out.append(c)
                    index++
                }
            }
        }
        throw MtsxParseException("unclosed string", index)
    }

    private fun readRegex(): String {
        index++
        val out = StringBuilder()
        while (index < source.length) {
            val c = source[index]
            when {
                c == '\\' && index + 1 < source.length -> {
                    out.append(c).append(source[index + 1])
                    index += 2
                }
                c == '/' -> {
                    index++
                    return out.toString()
                }
                else -> {
                    out.append(c)
                    index++
                }
            }
        }
        throw MtsxParseException("unclosed regular expression", index)
    }

    /** `<EndMatcher>` style markers are kept as plain identifiers. */
    private fun readAngle(): MtsxValue {
        index++
        val start = index
        while (index < source.length && source[index] != '>') index++
        val name = source.substring(start, minOf(index, source.length))
        if (index < source.length) index++
        return MtsxValue.Ident(name)
    }

    private fun readHash(): MtsxValue {
        index++
        val start = index
        while (index < source.length) {
            val c = source[index]
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == ',' || c == ']' || c == '}' ||
                c == ')' || c == '/' || c == '+' || c == '>' || c == '(' || c == '=' || c == '['
            ) {
                break
            }
            index++
        }
        val raw = source.substring(start, index)
        val parts = raw.split('#', '$').filter { it.isNotEmpty() }
        if (parts.isEmpty()) return MtsxValue.Color(null, null)
        val first = parts[0].uppercase()
        val isColor = first == "NULL" || (first.all { it in "0123456789ABCDEF" } && first.length >= 3)
        if (isColor) {
            val background = parts.getOrNull(1)
            return MtsxValue.Color(normalizeColor(parts[0]), background?.let(::normalizeColor))
        }
        return MtsxValue.Builtin(parts[0])
    }

    private fun normalizeColor(text: String): String? {
        val upper = text.uppercase()
        if (upper == "NULL" || upper.isEmpty()) return null
        return upper
    }

    private fun readFlags(): MtsxValue {
        index++
        var bold = false
        var italic = false
        var underline = false
        var strike = false
        while (index < source.length) {
            when (source[index].uppercaseChar()) {
                'B' -> bold = true
                'I' -> italic = true
                'U' -> underline = true
                'S' -> strike = true
                '_' -> Unit
                else -> return MtsxValue.Flags(bold, italic, underline, strike)
            }
            index++
        }
        return MtsxValue.Flags(bold, italic, underline, strike)
    }

    private fun expect(c: Char) {
        skipTrivia()
        if (peek() != c) throw MtsxParseException("expected '$c'", index)
        index++
    }

    companion object {

        fun parse(source: String): MtsxValue = MtsxParser(source).parse()

        /** Keywords separated by whitespace become one alternation. */
        fun keywordsRegex(words: List<String>): String {
            val keywords = words.flatMap { it.split(' ', '\t', '\n', '\r') }.filter { it.isNotEmpty() }
            if (keywords.isEmpty()) return "(?!)"
            val sorted = keywords.sortedByDescending { it.length }
            val body = sorted.joinToString("|") { keyword ->
                val escaped = escapeRegex(keyword)
                val head = if (keyword.first().isLetterOrDigit() || keyword.first() == '_') "\\b" else ""
                val tail = if (keyword.last().isLetterOrDigit() || keyword.last() == '_') "\\b" else ""
                head + escaped + tail
            }
            return "(?:$body)"
        }

        fun escapeRegex(text: String): String {
            val out = StringBuilder()
            for (c in text) {
                if (!c.isLetterOrDigit() && c != '_') out.append('\\')
                out.append(c)
            }
            return out.toString()
        }

        /** Expansion of the grammar macros that appear inside `match: /.../`. */
        fun builtinRegex(name: String): String = when (name.uppercase()) {
            "JAVA_QUOTED_STRING", "JAVA_DOUBLE_QUOTED_STRING", "DOUBLE_QUOTED_STRING" ->
                "\"(?:\\\\.|[^\"\\\\])*\""
            "JAVA_SINGLE_QUOTED_STRING" -> "'(?:\\\\.|[^'\\\\])*'"
            "C_QUOTED_STRING" -> "\"(?:\\\\.|[^\"\\\\])*\""
            "JAVA_ESCAPED_CHAR", "ESCAPED_CHAR" -> "\\\\."
            "JAVA_NUMBER", "C_NUMBER" ->
                "(?:0[xX][0-9a-fA-F_]+[lL]?|[0-9][0-9_]*(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?[fFdDlL]?)"
            else -> "(?!)"
        }
    }
}
