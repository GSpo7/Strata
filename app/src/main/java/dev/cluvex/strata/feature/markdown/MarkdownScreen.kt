package dev.cluvex.strata.feature.markdown

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.R
import dev.cluvex.strata.core.fs.LocalFileAccess
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.markdown.MarkdownLink
import dev.cluvex.strata.core.markdown.MarkdownLinks
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.ui.isolated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private const val MIN_ZOOM = 0.5f

private const val MAX_ZOOM = 2.0f

private const val ZOOM_STEP = 0.1f

@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun MarkdownScreen(
    path: String,
    rootEnabled: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenLocal: (FileItem) -> Unit,
    vm: MarkdownViewModel = viewModel(key = "markdown"),
) {
    val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    LaunchedEffect(path, dark) { vm.load(path, rootEnabled, dark) }
    val s by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val folder = remember(path) { File(path).parent ?: "/" }
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val controller = remember(path) { PreviewController() }
    var zoom by rememberSaveable { mutableStateOf(1f) }
    var zoomMenu by remember { mutableStateOf(false) }
    var activeHeading by remember(path) { mutableStateOf(-1) }
    BackHandler(enabled = drawerState.isOpen) { scope.launch { drawerState.close() } }
    BackHandler(enabled = !drawerState.isOpen, onBack = onBack)

    fun say(text: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(text)
        }
    }
    suspend fun exists(p: String): Boolean = withContext(Dispatchers.IO) {
        if (File(p).exists()) return@withContext true
        if (!rootEnabled) return@withContext false
        RootManager.access()?.let { access ->
            runCatching { access.file(p).exists() }.getOrDefault(false)
        } ?: false
    }

    fun openLocal(target: String) {
        scope.launch {
            if (!exists(target)) {
                say(tr(R.string.markdown_not_found, target))
                return@launch
            }
            val access = if (File(target).canRead() || !rootEnabled) LocalFileAccess else RootManager.access() ?: LocalFileAccess
            onOpenLocal(FileItem.of(File(target), access))
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = false,
        drawerContent = {
            ModalDrawerSheet {
                Row(
                    Modifier.fillMaxWidth().padding(start = 24.dp, end = 12.dp, top = 20.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(R.string.markdown_outline),
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(onClick = { scope.launch { drawerState.close() } }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.common_close))
                    }
                }
                HorizontalDivider()
                if (s.outline.isEmpty()) {
                    Text(
                        stringResource(R.string.markdown_outline_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(24.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(s.outline) { heading ->
                            val current = activeHeading == heading.index
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .background(
                                        if (current) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                                    )
                                    .clickable {
                                        activeHeading = heading.index
                                        scope.launch {
                                            drawerState.close()
                                            controller.scrollToAnchor("h${heading.index + 1}")
                                        }
                                    }
                                    .padding(start = (16 + (heading.level - 1) * 16).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
                            ) {
                                Text(
                                    heading.title,
                                    style = if (heading.level <= 2) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
                                    color = if (current) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) {
        Scaffold(
            modifier = Modifier.testTag("markdown-screen"),
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(isolated(File(path).name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                s.title.ifEmpty { stringResource(R.string.markdown_preview) },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                        }
                    },
                    actions = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.AutoMirrored.Rounded.List, contentDescription = stringResource(R.string.markdown_outline))
                        }
                        Box {
                            IconButton(onClick = { zoomMenu = true }) {
                                Icon(Icons.Rounded.FormatSize, contentDescription = stringResource(R.string.markdown_text_size))
                            }
                            TextSizeMenu(
                                expanded = zoomMenu,
                                zoom = zoom,
                                onDismiss = { zoomMenu = false },
                                onZoom = { zoom = it.coerceIn(MIN_ZOOM, MAX_ZOOM) },
                            )
                        }
                        IconButton(onClick = onEdit) {
                            Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.common_edit))
                        }
                    },
                )
            },
            snackbarHost = { SnackbarHost(snackbar) },
        ) { padding ->
            when {
                s.error != null -> Column(
                    Modifier.fillMaxSize().padding(padding).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(s.error!!, color = MaterialTheme.colorScheme.error)
                    Button(onClick = onEdit) { Text(stringResource(R.string.markdown_open_in_editor)) }
                }
                s.html == null -> Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                    LoadingIndicator()
                }
                else -> PreviewWebView(
                    html = s.html,
                    filePath = null,
                    baseDir = folder,
                    textZoom = (zoom * 100).roundToInt(),
                    onExternalUrl = { url ->
                        when (val link = MarkdownLinks.resolve(folder, url)) {
                            is MarkdownLink.LocalFile -> openLocal(link.path)
                            else -> runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE),
                                )
                            }.onFailure { say(tr(R.string.markdown_no_app, url)) }
                        }
                    },
                    onLocalFile = { target -> openLocal(target) },
                    modifier = Modifier.fillMaxSize().padding(padding).testTag("markdown-content"),
                    controller = controller,
                    onHeading = { line ->
                        val index = line - 1
                        if (s.outline.any { it.index == index }) activeHeading = index
                    },
                )
            }
        }
    }
}

@Composable
internal fun TextSizeMenu(
    expanded: Boolean,
    zoom: Float,
    onDismiss: () -> Unit,
    onZoom: (Float) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        Row(
            Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = { onZoom(zoom - ZOOM_STEP) }, enabled = zoom > MIN_ZOOM) {
                Icon(Icons.Rounded.Remove, contentDescription = stringResource(R.string.markdown_text_smaller))
            }
            Text(
                "${(zoom * 100).roundToInt()}%",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 8.dp),
            )
            IconButton(onClick = { onZoom(zoom + ZOOM_STEP) }, enabled = zoom < MAX_ZOOM) {
                Icon(Icons.Rounded.Add, contentDescription = stringResource(R.string.markdown_text_larger))
            }
        }
    }
}
