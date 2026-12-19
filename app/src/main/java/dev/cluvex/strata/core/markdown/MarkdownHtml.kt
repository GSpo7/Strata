package dev.cluvex.strata.core.markdown

import java.util.Locale

/**
 * Renders Markdown to the HTML document shown by the preview WebView.
 *
 * Every block element carries `data-source-start` / `data-source-end` so the
 * preview can map an element back to a source line and restore the scroll
 * position by line. Links are restricted to `http`, `https`, `mailto` and
 * `data`; any other scheme is replaced by [UNSAFE_LINK].
 */
object MarkdownHtml {

    const val UNSAFE_LINK = "https://markdown.invalid/"

    const val ASSET_BASE = "https://strata.preview/_assets_/"

    data class Rendered(val html: String, val outline: List<MarkdownHeading>, val title: String)

    fun render(source: String, dark: Boolean = true, baseUrl: String? = null): Rendered = Renderer(dark, baseUrl).render(source)

    fun inline(source: String): String = Renderer(true).inline(source)

    private class Renderer(private val dark: Boolean, private val base: String? = null) {

        private val outline = ArrayList<MarkdownHeading>()
        private var title = ""

        fun render(source: String): Rendered {
            val lines = source.replace("\r\n", "\n").replace('\r', '\n').split('\n')
            val body = StringBuilder()
            var index = 0
            while (index < lines.size) {
                if (lines[index].isBlank()) {
                    index++
                    continue
                }
                index = renderBlock(lines, index, body)
            }
            val html = buildString {
                append("<!doctype html><html data-theme=\"").append(if (dark) "dark" else "light").append("\">")
                append("<head><meta charset=\"utf-8\">")
                append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1, maximum-scale=3\">")
                append("<link rel=\"stylesheet\" href=\"").append(ASSET_BASE).append("preview.css\"></head>")
                append("<body><main class=\"markdown-body\">").append(body).append("</main>")
                append("<script src=\"").append(ASSET_BASE).append("preview.js\"></script></body></html>")
            }
            return Rendered(html, outline, title)
        }

        private fun renderBlock(lines: List<String>, from: Int, out: StringBuilder): Int {
            var index = from
            val line = lines[index]

            val fence = FENCE.find(line)
            if (fence != null) {
                val marker = fence.groupValues[1]
                val info = fence.groupValues[2].trim()
                val start = index + 1
                index++
                val code = ArrayList<String>()
                while (index < lines.size && !lines[index].trimStart().startsWith(marker)) {
                    code += lines[index]
                    index++
                }
                val end = index + 1
                if (index < lines.size) index++
                val language = info.substringBefore(' ').substringBefore('\t')
                val cls = if (language.isEmpty()) "" else " class=\"language-${esc(language)}\""
                out.append("<pre data-source-start=\"").append(start).append("\" data-source-end=\"").append(end)
                    .append("\"><code").append(cls).append('>').append(esc(code.joinToString("\n"))).append("</code></pre>\n")
                return index
            }

            if (index == 0 && line.trim() == "---") {
                val start = index + 1
                index++
                val meta = ArrayList<String>()
                while (index < lines.size && lines[index].trim() != "---") {
                    meta += lines[index]
                    index++
                }
                if (index < lines.size) index++
                out.append("<pre class=\"front-matter\" data-source-start=\"").append(start).append("\"><code>")
                    .append(esc(meta.joinToString("\n"))).append("</code></pre>\n")
                return index
            }

            val heading = ATX.find(line)
            if (heading != null) {
                val level = heading.groupValues[1].length
                val text = heading.groupValues[2].trim().trimEnd('#').trim()
                emitHeading(level, text, index, out)
                return index + 1
            }

            if (index + 1 < lines.size && line.isNotBlank() && SETEXT.matches(lines[index + 1].trim())) {
                val level = if (lines[index + 1].trim().startsWith("=")) 1 else 2
                emitHeading(level, line.trim(), index, out)
                return index + 2
            }

            if (HR.matches(line)) {
                out.append("<hr data-source-start=\"").append(index + 1).append("\">\n")
                return index + 1
            }

            if (line.trimStart().startsWith(">")) {
                val start = index + 1
                val quote = ArrayList<String>()
                while (index < lines.size) {
                    val current = lines[index]
                    if (current.trimStart().startsWith(">")) {
                        quote += current.trimStart().removePrefix(">").removePrefix(" ")
                        index++
                    } else if (current.isBlank() && index + 1 < lines.size && lines[index + 1].trimStart().startsWith(">")) {
                        quote += ""
                        index++
                    } else {
                        break
                    }
                }
                val inner = Renderer(dark, base).renderBlocksOnly(quote.joinToString("\n"))
                out.append("<blockquote data-source-start=\"").append(start).append("\" data-source-end=\"")
                    .append(index).append("\">\n").append(inner).append("</blockquote>\n")
                return index
            }

            if (LIST.containsMatchIn(line)) {
                return renderList(lines, index, out)
            }

            if (line.contains('|') && index + 1 < lines.size && TABLE_DIVIDER.matches(lines[index + 1].trim())) {
                val start = index + 1
                val header = splitRow(line)
                val align = splitRow(lines[index + 1]).map {
                    when {
                        it.startsWith(":") && it.endsWith(":") -> "center"
                        it.endsWith(":") -> "right"
                        else -> "left"
                    }
                }
                index += 2
                val rows = ArrayList<List<String>>()
                while (index < lines.size && lines[index].isNotBlank() && lines[index].contains('|')) {
                    rows += splitRow(lines[index])
                    index++
                }
                val end = index
                out.append("<div class=\"table-wrap\" data-source-start=\"").append(start).append("\" data-source-end=\"")
                    .append(end).append("\"><table><thead><tr>")
                header.forEachIndexed { column, cell ->
                    out.append("<th").append(alignAttr(align, column)).append('>').append(inline(cell)).append("</th>")
                }
                out.append("</tr></thead><tbody>")
                for (row in rows) {
                    out.append("<tr>")
                    row.forEachIndexed { column, cell ->
                        out.append("<td").append(alignAttr(align, column)).append('>').append(inline(cell)).append("</td>")
                    }
                    out.append("</tr>")
                }
                out.append("</tbody></table></div>\n")
                return index
            }

            if (HTML_BLOCK.containsMatchIn(line)) {
                val start = index + 1
                val raw = StringBuilder()
                while (index < lines.size && lines[index].isNotBlank()) {
                    raw.append(lines[index]).append('\n')
                    index++
                }
                out.append("<div class=\"html-block\" data-source-start=\"").append(start)
                    .append("\" data-source-end=\"").append(index).append("\">\n")
                    .append(sanitize(raw.toString())).append("</div>\n")
                return index
            }

            val start = index + 1
            val paragraph = ArrayList<String>()
            while (index < lines.size && lines[index].isNotBlank()) {
                if (paragraph.isNotEmpty() && startsBlock(lines, index)) break
                paragraph += lines[index].trim()
                index++
            }
            out.append("<p data-source-start=\"").append(start).append("\" data-source-end=\"").append(index)
                .append("\">").append(inline(paragraph.joinToString(" "))).append("</p>\n")
            return index
        }

        private fun renderBlocksOnly(source: String): String {
            val lines = source.replace("\r\n", "\n").split('\n')
            val out = StringBuilder()
            var index = 0
            while (index < lines.size) {
                if (lines[index].isBlank()) {
                    index++
                    continue
                }
                index = renderBlock(lines, index, out)
            }
            return out.toString()
        }

        private fun startsBlock(lines: List<String>, index: Int): Boolean {
            val line = lines[index]
            return FENCE.containsMatchIn(line) || ATX.containsMatchIn(line) || HR.matches(line) ||
                line.trimStart().startsWith(">") || LIST.containsMatchIn(line) ||
                (line.contains('|') && index + 1 < lines.size && TABLE_DIVIDER.matches(lines[index + 1].trim()))
        }

        private fun emitHeading(level: Int, text: String, lineIndex: Int, out: StringBuilder) {
            val anchor = "h${lineIndex + 1}"
            val plain = plainText(text)
            outline += MarkdownHeading(plain, level, lineIndex)
            if (title.isEmpty() && level == 1) title = plain
            out.append("<h").append(level).append(" id=\"").append(anchor).append("\" data-source-start=\"")
                .append(lineIndex + 1).append("\">").append(inline(text)).append("</h").append(level).append(">\n")
        }

        private fun renderList(lines: List<String>, from: Int, out: StringBuilder): Int {
            val first = LIST.find(lines[from]) ?: return from + 1
            val baseIndent = indentOf(lines[from])
            val ordered = !first.groupValues[2].first().let { it == '-' || it == '*' || it == '+' }
            val tag = if (ordered) "ol" else "ul"
            out.append('<').append(tag).append(" data-source-start=\"").append(from + 1).append("\">\n")
            var index = from
            while (index < lines.size) {
                val line = lines[index]
                val match = LIST.find(line) ?: break
                if (indentOf(line) != baseIndent) break
                val markerOrdered = !match.groupValues[2].first().let { it == '-' || it == '*' || it == '+' }
                if (markerOrdered != ordered) break
                val itemStart = index + 1
                var content = match.groupValues[3]
                index++
                val nested = ArrayList<String>()
                while (index < lines.size) {
                    val current = lines[index]
                    if (current.isBlank()) {
                        val next = index + 1
                        if (next < lines.size && (indentOf(lines[next]) > baseIndent || indentOf(lines[next]) == baseIndent)) {
                            index = next
                            continue
                        }
                        break
                    }
                    if (indentOf(current) > baseIndent) {
                        nested += current.trimStart()
                        content += "\n" + current.trimStart()
                        index++
                        continue
                    }
                    break
                }
                out.append("<li data-source-start=\"").append(itemStart).append("\">")
                val task = TASK.find(content)
                if (task != null) {
                    val checked = task.groupValues[1].equals("x", true)
                    out.append("<input type=\"checkbox\" disabled").append(if (checked) " checked" else "").append("> ")
                    content = content.substring(task.range.last + 1).trimStart()
                }
                val nestedBlock = ArrayList<String>()
                val textLines = ArrayList<String>()
                for (line2 in content.split('\n')) {
                    if (LIST.containsMatchIn(line2) && nestedBlock.isNotEmpty()) nestedBlock += line2
                    else if (LIST.containsMatchIn(line2)) nestedBlock += line2
                    else if (nestedBlock.isNotEmpty()) nestedBlock += line2
                    else textLines += line2
                }
                out.append(inline(textLines.joinToString(" ")))
                if (nestedBlock.isNotEmpty()) out.append('\n').append(renderBlocksOnly(nestedBlock.joinToString("\n")))
                out.append("</li>\n")
                while (index < lines.size && lines[index].isBlank()) {
                    val next = index + 1
                    if (next < lines.size && LIST.find(lines[next])?.let { indentOf(lines[next]) == baseIndent } == true) index = next
                    else break
                }
            }
            out.append("</").append(tag).append(">\n")
            return index
        }

        private fun alignAttr(align: List<String>, column: Int): String {
            val value = align.getOrNull(column) ?: return ""
            return if (value == "left") "" else " style=\"text-align:$value\""
        }

        private fun indentOf(line: String): Int {
            var count = 0
            for (c in line) {
                if (c == ' ') count++ else if (c == '\t') count += 4 else break
            }
            return count
        }

        private fun splitRow(line: String): List<String> {
            var text = line.trim()
            if (text.startsWith("|")) text = text.substring(1)
            if (text.endsWith("|")) text = text.dropLast(1)
            return text.split('|').map { it.trim() }
        }

        fun inline(source: String): String {
            val out = StringBuilder()
            var index = 0
            while (index < source.length) {
                val c = source[index]
                when {
                    c == '\\' && index + 1 < source.length -> {
                        out.append(esc(source[index + 1].toString()))
                        index += 2
                    }
                    c == '`' -> {
                        val ticks = countRun(source, index, '`')
                        val fence = "`".repeat(ticks)
                        val close = source.indexOf(fence, index + ticks)
                        if (close < 0) {
                            out.append(esc(fence))
                            index += ticks
                        } else {
                            out.append("<code>").append(esc(source.substring(index + ticks, close))).append("</code>")
                            index = close + ticks
                        }
                    }
                    c == '!' && index + 1 < source.length && source[index + 1] == '[' -> {
                        val image = IMAGE.find(source, index)
                        if (image == null || image.range.first != index) {
                            out.append('!')
                            index++
                        } else {
                            out.append("<img src=\"").append(safeUrl(image.groupValues[2], base)).append("\" alt=\"")
                                .append(esc(image.groupValues[1])).append("\">")
                            index = image.range.last + 1
                        }
                    }
                    c == '[' -> {
                        val link = LINK.find(source, index)
                        if (link == null || link.range.first != index) {
                            out.append('[')
                            index++
                        } else {
                            out.append("<a href=\"").append(safeUrl(link.groupValues[2], base)).append("\">")
                                .append(inline(link.groupValues[1])).append("</a>")
                            index = link.range.last + 1
                        }
                    }
                    c == '<' -> {
                        val close = source.indexOf('>', index)
                        val body = if (close > index) source.substring(index + 1, close) else ""
                        if (AUTOLINK.matches(body)) {
                            out.append("<a href=\"").append(safeUrl(body, base)).append("\">").append(esc(body)).append("</a>")
                            index = close + 1
                        } else if (RAW_TAG.matches(body)) {
                            out.append(sanitize("<$body>"))
                            index = close + 1
                        } else {
                            out.append("&lt;")
                            index++
                        }
                    }
                    c == '*' || c == '_' || c == '~' -> {
                        val ticks = countRun(source, index, c)
                        val length = when {
                            ticks >= 3 -> 3
                            ticks == 2 -> 2
                            else -> 1
                        }
                        val marker = c.toString().repeat(length)
                        val close = source.indexOf(marker, index + length)
                        if (close > index) {
                            val inner = inline(source.substring(index + length, close))
                            out.append(
                                when {
                                    length == 3 -> "<strong><em>$inner</em></strong>"
                                    length == 2 -> if (c == '~') "<del>$inner</del>" else "<strong>$inner</strong>"
                                    else -> "<em>$inner</em>"
                                }
                            )
                            index = close + length
                        } else {
                            out.append(esc(marker))
                            index += length
                        }
                    }
                    else -> {
                        out.append(esc(c.toString()))
                        index++
                    }
                }
            }
            return out.toString()
        }

        private fun countRun(source: String, from: Int, c: Char): Int {
            var count = 0
            var index = from
            while (index < source.length && source[index] == c) {
                count++
                index++
            }
            return count
        }

        private fun plainText(markdown: String): String {
            var text = markdown
            text = IMAGE.replace(text) { it.groupValues[1] }
            text = LINK.replace(text) { it.groupValues[1] }
            text = text.replace(Regex("`+([^`]*)`+"), "$1")
            text = text.replace(Regex("[*_~]{1,3}"), "")
            text = RAW_TAG_LENIENT.replace(text, "")
            return text.trim()
        }

        /** Removes event handlers and script URLs so inline HTML stays safe. */
        private fun sanitize(html: String): String {
            var out = html
            out = SCRIPT_BLOCK.replace(out, "")
            out = EVENT_ATTR.replace(out, "")
            out = JS_URL.replace(out, "href=\"#>")
            return out
        }

        private fun esc(text: String): String = buildString(text.length + 16) {
            for (c in text) {
                when (c) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    else -> append(c)
                }
            }
        }
    }

    fun safeUrl(raw: String, base: String? = null): String {
        val url = raw.trim()
        if (url.isEmpty()) return UNSAFE_LINK
        if (url.startsWith("#")) return url
        val scheme = url.substringBefore(':', "").lowercase(Locale.ROOT)
        if (scheme !in setOf("", "http", "https", "mailto", "data")) return UNSAFE_LINK
        if (scheme.isNotEmpty()) return url
        if (url.startsWith("//")) return "https:$url"
        if (base == null) return url
        val root = base.substringBefore('?').let { if (it.endsWith("/")) it else "$it/" }
        if (url.startsWith("/")) {
            val prefix = root.substringBefore("://") + "://" + root.substringAfter("://").substringBefore('/')
            return prefix + url
        }
        val prefix = root.substringBefore("://") + "://"
        val rest = (root + url).substringAfter("://")
        val host = rest.substringBefore('/')
        val path = rest.substringAfter('/', "")
        val segments = ArrayList<String>()
        for (segment in path.split('/')) {
            when (segment) {
                "", "." -> Unit
                ".." -> if (segments.isNotEmpty()) segments.removeAt(segments.size - 1)
                else -> segments += segment
            }
        }
        return prefix + host + "/" + segments.joinToString("/")
    }

    private val FENCE = Regex("""^ {0,3}(`{3,}|~{3,})[ \t]*(.*)$""")
    private val ATX = Regex("""^ {0,3}(#{1,6})[ \t]+(.*)$""")
    private val SETEXT = Regex("""^=+$|^-+$""")
    private val HR = Regex("""^ {0,3}([-*_])(?:[ \t]*\1){2,}[ \t]*$""")
    private val LIST = Regex("""^([ \t]*)([-*+]|\d+[.)])[ \t]+(.*)$""")
    private val TASK = Regex("""^\[([ xX])][ \t]+""")
    private val TABLE_DIVIDER = Regex("""^\|?[ \t]*:?-{2,}:?[ \t]*(\|[ \t]*:?-{2,}:?[ \t]*)*\|?$""")
    private val AUTOLINK = Regex("""^[a-zA-Z][a-zA-Z0-9+.-]*://\S+$""")
    private val RAW_TAG = Regex("""^/?(?:[a-zA-Z][a-zA-Z0-9-]*)(?:\s+[a-zA-Z_:][\w:.-]*(?:\s*=\s*(?:"[^"]*"|'[^']*'|[^\s"'=<>`]+))?)*\s*/?$""", RegexOption.IGNORE_CASE)
    private val RAW_TAG_LENIENT = Regex("""<[^>]*>""")
    private val HTML_BLOCK = Regex(
        """^ {0,3}(?:<!--|<(?:p|div|center|img|a|table|details|summary|figure|figcaption|picture|source|video|audio|h[1-6]|br|hr|span|ul|ol|li|dl|pre|blockquote)\b)""",
        RegexOption.IGNORE_CASE,
    )
    private val SCRIPT_BLOCK = Regex("""(?is)<(script|style|iframe|object|embed)\b[^>]*>.*?</\1>""")
    private val EVENT_ATTR = Regex("""(?i)\s+on[a-z]+\s*=\s*(?:"[^"]*"|'[^']*'|[^\s>]+)""")
    private val JS_URL = Regex("""(?i)href\s*=\s*["']\s*javascript:[^"']*["']""")
    private val IMAGE = Regex("""!\[([^\]]*)]\(\s*([^)\s]+)\s*\)""")
    private val LINK = Regex("""\[((?:[^\[\]]|\[[^\]]*])*)]\(\s*([^)\s]+)\s*\)""")
}
