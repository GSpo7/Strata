@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package dev.cluvex.strata.feature.so

import androidx.compose.foundation.clickable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.R
import dev.cluvex.strata.core.elf.ElfDynamic
import dev.cluvex.strata.core.elf.ElfInfo
import dev.cluvex.strata.core.elf.ElfSection
import dev.cluvex.strata.core.elf.ElfSymbol
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.util.Formatters
import java.io.File

private enum class SoTab(val label: Int) {
    OVERVIEW(R.string.so_overview),
    SECTIONS(R.string.so_sections),
    SYMBOLS(R.string.so_symbols),
    IMPORTS(R.string.so_imports),
    EXPORTS(R.string.so_exports),
    STRINGS(R.string.so_strings),
    DYNAMIC(R.string.so_dynamic),
    SEARCH(R.string.so_search),
}

@Composable
fun SoEditorScreen(
    path: String,
    rootEnabled: Boolean,
    onBack: () -> Unit,
    onOpenHex: (() -> Unit)? = null,
    vm: SoEditorViewModel = viewModel(),
) {
    LaunchedEffect(path) { vm.load(path, rootEnabled) }
    val ui by vm.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(SoTab.OVERVIEW) }
    BackHandler(onBack = onBack)
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(File(path).name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.so_title), style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    if (onOpenHex != null) {
                        IconButton(onClick = onOpenHex) {
                            Icon(Icons.Rounded.Memory, contentDescription = stringResource(R.string.model_sheet_hex))
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when {
                ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                ui.error != null -> Text(
                    stringResource(R.string.so_invalid_detail, ui.error.orEmpty()),
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(24.dp),
                )
                else -> {
                    val info = ui.info ?: return@Box
                    Column(Modifier.fillMaxSize()) {
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            SoTab.entries.forEach { item ->
                                FilterChip(
                                    selected = tab == item,
                                    onClick = { tab = item },
                                    label = { Text(tr(item.label)) },
                                )
                            }
                        }
                        when (tab) {
                            SoTab.OVERVIEW -> OverviewTab(info, ui.size)
                            SoTab.SECTIONS -> SectionsTab(info.sections)
                            SoTab.SYMBOLS -> SymbolsTab(info.symbols)
                            SoTab.IMPORTS -> SymbolsTab(info.symbols.filter { it.imported })
                            SoTab.EXPORTS -> SymbolsTab(info.symbols.filter { !it.imported && it.bind != 0 })
                            SoTab.STRINGS -> StringsTab(info)
                            SoTab.DYNAMIC -> DynamicTab(info.dynamic)
                            SoTab.SEARCH -> SearchTab(info)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewTab(info: ElfInfo, size: Long) {
    val h = info.header
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                InfoRow(tr(R.string.so_class), if (h.bits == 64) "ELF64" else "ELF32")
                InfoRow(tr(R.string.so_endian), if (h.littleEndian) "Little endian" else "Big endian")
                InfoRow(tr(R.string.so_type), elfType(h.type))
                InfoRow(tr(R.string.so_machine), elfMachine(h.machine))
                InfoRow(tr(R.string.so_entry), "0x${h.entry.toString(16)}")
                InfoRow(tr(R.string.so_segments), h.programHeaders.toString())
                InfoRow(tr(R.string.so_sections), h.sectionHeaders.toString())
                InfoRow(tr(R.string.so_size), Formatters.size(size))
            }
        }
        Text(
            stringResource(R.string.so_ui_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace, textAlign = androidx.compose.ui.text.style.TextAlign.End)
    }
}

@Composable
private fun SectionsTab(sections: List<ElfSection>) {
    if (sections.isEmpty()) {
        EmptyNote(R.string.so_no_sections)
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(sections, key = { it.index }) { section ->
            ListItem(
                content = { Text(section.name.ifBlank { "[${section.index}]" }, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = {
                    Text(
                        "type=${section.type} flags=0x${section.flags.toString(16)} addr=0x${section.address.toString(16)} offset=0x${section.offset.toString(16)} size=0x${section.size.toString(16)}",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

@Composable
private fun SymbolsTab(symbols: List<ElfSymbol>) {
    var query by remember { mutableStateOf("") }
    val shown = remember(symbols, query) {
        val q = query.trim()
        if (q.isEmpty()) symbols else symbols.filter { it.name.contains(q, ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.so_filter)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (shown.isEmpty()) {
            EmptyNote(R.string.so_no_symbols)
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { "${it.name}:${it.section}:${it.dynamic}:${it.value}" }) { symbol ->
                    ListItem(
                        content = { Text(symbol.name, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(
                                "${symbol.bindName} ${symbol.typeName} value=0x${symbol.value.toString(16)} size=${symbol.size}${if (symbol.dynamic) " dyn" else ""}",
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun StringsTab(info: ElfInfo) {
    var query by remember { mutableStateOf("") }
    val shown = remember(info, query) {
        val q = query.trim()
        if (q.isEmpty()) info.strings else info.strings.filter { it.text.contains(q, ignoreCase = true) }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.so_filter)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        if (shown.isEmpty()) {
            EmptyNote(R.string.so_no_strings)
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(shown, key = { "${it.offset}:${it.text}" }) { item ->
                    ListItem(
                        content = { Text(item.text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) },
                        supportingContent = { Text("0x${item.offset.toString(16)}", fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DynamicTab(entries: List<ElfDynamic>) {
    if (entries.isEmpty()) {
        EmptyNote(R.string.so_no_dynamic)
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        items(entries, key = { "${it.tag}:${it.value}:${it.name}" }) { entry ->
            ListItem(
                content = { Text(entry.name, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                supportingContent = {
                    Text(
                        entry.value,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
            )
        }
    }
}

private enum class SearchScope { ALL, SECTIONS, SYMBOLS, STRINGS, DYNAMIC }

private data class SearchHit(val kind: String, val title: String, val detail: String)

@Composable
private fun SearchTab(info: ElfInfo) {
    var query by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf(SearchScope.ALL) }
    val hits = remember(info, query, scope) {
        val q = query.trim()
        if (q.isEmpty()) return@remember emptyList()
        fun match(text: String) = text.contains(q, ignoreCase = true)
        buildList {
            if (scope == SearchScope.ALL || scope == SearchScope.SECTIONS) {
                info.sections.filter { match(it.name) || match(it.type.toString()) }.take(300).forEach {
                    add(SearchHit(tr(R.string.so_search_sections), it.name.ifBlank { "[${it.index}]" }, "type=${it.type} flags=0x${it.flags.toString(16)} size=0x${it.size.toString(16)}"))
                }
            }
            if (scope == SearchScope.ALL || scope == SearchScope.SYMBOLS) {
                info.symbols.filter { match(it.name) }.take(500).forEach {
                    add(SearchHit(tr(R.string.so_search_symbols), it.name, "${it.bindName} ${it.typeName} value=0x${it.value.toString(16)} size=${it.size}${if (it.dynamic) " dyn" else ""}"))
                }
            }
            if (scope == SearchScope.ALL || scope == SearchScope.STRINGS) {
                info.strings.filter { match(it.text) }.take(500).forEach {
                    add(SearchHit(tr(R.string.so_search_strings), it.text, "0x${it.offset.toString(16)}"))
                }
            }
            if (scope == SearchScope.ALL || scope == SearchScope.DYNAMIC) {
                info.dynamic.filter { match(it.name) || match(it.value) }.take(300).forEach {
                    add(SearchHit(tr(R.string.so_search_dynamic), it.name, it.value))
                }
            }
        }
    }
    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.so_search_hint)) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            SearchScope.entries.forEach { item ->
                FilterChip(
                    selected = scope == item,
                    onClick = { scope = item },
                    label = {
                        Text(
                            when (item) {
                                SearchScope.ALL -> stringResource(R.string.so_search_all)
                                SearchScope.SECTIONS -> stringResource(R.string.so_search_sections)
                                SearchScope.SYMBOLS -> stringResource(R.string.so_search_symbols)
                                SearchScope.STRINGS -> stringResource(R.string.so_search_strings)
                                SearchScope.DYNAMIC -> stringResource(R.string.so_search_dynamic)
                            },
                        )
                    },
                )
            }
        }
        if (query.isBlank()) {
            Text(
                stringResource(R.string.so_search_hint),
                modifier = Modifier.padding(24.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else if (hits.isEmpty()) {
            EmptyNote(R.string.so_no_results)
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(hits, key = { "${it.kind}:${it.title}:${it.detail}" }) { hit ->
                    ListItem(
                        overlineContent = { Text(hit.kind, style = MaterialTheme.typography.labelSmall) },
                        content = { Text(hit.title, fontFamily = FontFamily.Monospace, maxLines = 2, overflow = TextOverflow.Ellipsis) },
                        supportingContent = {
                            Text(
                                hit.detail,
                                fontFamily = FontFamily.Monospace,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyNote(label: Int) {
    Text(
        stringResource(label),
        modifier = Modifier.padding(24.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private fun elfType(type: Int): String = when (type) {
    1 -> "REL"
    2 -> "EXEC"
    3 -> "DYN (shared object)"
    4 -> "CORE"
    else -> "TYPE_$type"
}

private fun elfMachine(machine: Int): String = when (machine) {
    3 -> "x86"
    40 -> "ARM"
    62 -> "x86-64"
    183 -> "AArch64"
    243 -> "RISC-V"
    else -> "MACHINE_$machine"
}
