package dev.cluvex.strata.feature.update

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.m3.markdownTypography
import java.util.Locale

private data class NotesLanguage(val label: String, val anchor: String, val body: String)

private val notesLink = Regex("\\[([^\\]]+)]\\(#([^)]+)\\)")
private val notesAnchor = Regex("<a\\s+id=\"([^\"]+)\"\\s*></a>")

private val updateSectionTitles = setOf(
    "new features",
    "features",
    "highlights",
    "improvements",
    "fixes and improvements",
    "fixes",
    "behavior changes",
    "breaking changes",
    "新功能",
    "亮点",
    "改进",
    "修复与改进",
    "修复",
    "行为变化",
    "新機能",
    "主な新機能",
    "改善",
    "修正と改善",
    "修正",
    "動作の変更",
    "ویژگی‌های جدید",
    "نکات اصلی",
    "بهبودها",
    "اصلاحات و بهبودها",
    "رفع مشکل",
    "تغییرات رفتار",
    "новое",
    "главное",
    "улучшения",
    "исправления и улучшения",
    "исправления",
    "изменения поведения",
)

private fun updateSectionsOnly(markdown: String): String {
    val sections = ArrayList<Pair<String, StringBuilder>>()
    var current: Pair<String, StringBuilder>? = null
    for (line in markdown.lineSequence()) {
        if (line.startsWith("## ")) {
            val title = line.removePrefix("## ").trim().lowercase()
            if (title in updateSectionTitles) {
                val section = title to StringBuilder(line)
                sections += section
                current = section
            } else {
                current = null
            }
        } else if (current != null) {
            current.second.append('\n').append(line)
        }
    }
    if (sections.isEmpty()) return markdown
    return sections.joinToString("\n\n") { it.second.toString().trimEnd() }.trim()
}

private fun parseLanguages(markdown: String): List<NotesLanguage> {
    val anchors = notesAnchor.findAll(markdown).toList()
    if (anchors.size < 2) return emptyList()
    val labels = notesLink.findAll(markdown.substring(0, anchors.first().range.first))
        .associate { it.groupValues[2] to it.groupValues[1] }
    val languageAnchors = anchors.filter { it.groupValues[1] in labels }
    if (languageAnchors.size < 2) return emptyList()
    val out = ArrayList<NotesLanguage>()
    for ((index, match) in languageAnchors.withIndex()) {
        val end = if (index + 1 < languageAnchors.size) languageAnchors[index + 1].range.first else markdown.length
        val body = markdown.substring(match.range.last + 1, end)
            .trim()
            .removeSuffix("---")
            .trim()
        if (body.isNotEmpty()) {
            val anchor = match.groupValues[1]
            out += NotesLanguage(labels[anchor] ?: anchor, anchor, body)
        }
    }
    return out
}

private fun defaultAnchor(languages: List<NotesLanguage>): String {
    val tag = when (Locale.getDefault().language) {
        "zh" -> "简体中文"
        "ru" -> "русский"
        "fa" -> "فارسی"
        "ja" -> "日本語"
        else -> "english"
    }
    return languages.firstOrNull { it.anchor == tag }?.anchor ?: languages.first().anchor
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReleaseNotes(markdown: String, modifier: Modifier = Modifier, scrollContent: Boolean = false) {
    val languages = remember(markdown) { parseLanguages(markdown) }
    var selected by remember(markdown) { mutableStateOf(if (languages.isEmpty()) "" else defaultAnchor(languages)) }
    val typography = markdownTypography(
        h1 = MaterialTheme.typography.titleLarge,
        h2 = MaterialTheme.typography.titleMedium,
        h3 = MaterialTheme.typography.titleSmall,
        h4 = MaterialTheme.typography.bodyLarge,
        h5 = MaterialTheme.typography.bodyLarge,
        h6 = MaterialTheme.typography.bodyMedium,
        text = MaterialTheme.typography.bodyMedium,
        textLink = TextLinkStyles(
            style = SpanStyle(
                color = MaterialTheme.colorScheme.primary,
                textDecoration = TextDecoration.Underline,
            ),
        ),
    )
    Column(modifier) {
        if (languages.isNotEmpty()) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                for (language in languages) {
                    val selectedItem = language.anchor == selected
                    Text(
                        language.label,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = if (selectedItem) FontWeight.Bold else FontWeight.Medium,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier
                            .clickable { selected = language.anchor }
                            .padding(vertical = 6.dp),
                    )
                }
            }
            HorizontalDivider(Modifier.padding(bottom = 10.dp))
        }
        val rawBody = languages.firstOrNull { it.anchor == selected }?.body ?: markdown
        val body = remember(rawBody) { updateSectionsOnly(rawBody) }
        if (scrollContent) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
            ) {
                Markdown(
                    body,
                    typography = typography,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        } else {
            Markdown(
                body,
                typography = typography,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
