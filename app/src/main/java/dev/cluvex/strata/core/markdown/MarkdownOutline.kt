package dev.cluvex.strata.core.markdown

import com.mikepenz.markdown.model.State
import com.mikepenz.markdown.utils.getUnescapedTextInNode
import org.intellij.markdown.MarkdownElementTypes

data class MarkdownHeading(
    val title: String,
    val level: Int,
    val index: Int,
)

object MarkdownOutline {

    fun of(document: State.Success): List<MarkdownHeading> =
        document.node.children.mapIndexedNotNull { index, node ->
            val level = when (node.type) {
                MarkdownElementTypes.ATX_1, MarkdownElementTypes.SETEXT_1 -> 1
                MarkdownElementTypes.ATX_2, MarkdownElementTypes.SETEXT_2 -> 2
                MarkdownElementTypes.ATX_3 -> 3
                MarkdownElementTypes.ATX_4 -> 4
                MarkdownElementTypes.ATX_5 -> 5
                MarkdownElementTypes.ATX_6 -> 6
                else -> return@mapIndexedNotNull null
            }
            val title = cleanTitle(node.getUnescapedTextInNode(document.content))
            if (title.isEmpty()) null else MarkdownHeading(title, level, index)
        }

    private fun cleanTitle(raw: String): String {
        val line = raw.lineSequence().firstOrNull { it.isNotBlank() } ?: return ""
        return line.trim().trimStart('#').trimEnd('#').trim()
    }
}
