package dev.cluvex.strata.feature.markdown

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.markdown.MarkdownLink
import dev.cluvex.strata.core.markdown.MarkdownLinks
import dev.cluvex.strata.core.model.FileItem
import dev.cluvex.strata.ui.isolated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * HTML preview. The document is served through the local request handler, so
 * scripts and images can only be read from the directory of the document
 * itself; anything outside it returns 403.
 */
@OptIn(ExperimentalMaterial3Api::class, androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun HtmlPreviewScreen(
    path: String,
    rootEnabled: Boolean,
    onBack: () -> Unit,
    onOpenLocal: (FileItem) -> Unit,
    onEdit: () -> Unit,
) {
    val context = LocalContext.current
    val folder = remember(path) { File(path).parent ?: "/" }
    var resolved by remember(path) { mutableStateOf<String?>(null) }
    val controller = remember(path) { PreviewController() }
    var zoom by rememberSaveable { mutableStateOf(1f) }
    var zoomMenu by remember { mutableStateOf(false) }
    BackHandler(onBack = onBack)

    LaunchedEffect(path) {
        resolved = path
    }

    Scaffold(
        modifier = Modifier.testTag("html-preview-screen"),
        topBar = {
            TopAppBar(
                title = { Text(isolated(File(path).name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { zoomMenu = true }) {
                            Icon(Icons.Rounded.FormatSize, contentDescription = stringResource(R.string.markdown_text_size))
                        }
                        TextSizeMenu(
                            expanded = zoomMenu,
                            zoom = zoom,
                            onDismiss = { zoomMenu = false },
                            onZoom = { zoom = it.coerceIn(0.5f, 2f) },
                        )
                    }
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.common_edit))
                    }
                },
            )
        },
    ) { padding ->
        val target = resolved
        if (target == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = androidx.compose.ui.Alignment.Center) {
                LoadingIndicator()
            }
        } else {
            PreviewWebView(
                html = null,
                filePath = target,
                baseDir = folder,
                textZoom = (zoom * 100).roundToInt(),
                onExternalUrl = { url ->
                    when (val link = MarkdownLinks.resolve(folder, url)) {
                        is MarkdownLink.LocalFile -> onOpenLocal(FileItem.of(File(link.path), dev.cluvex.strata.core.fs.LocalFileAccess))
                        else -> runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addCategory(Intent.CATEGORY_BROWSABLE))
                        }
                    }
                },
                onLocalFile = { local ->
                    onOpenLocal(FileItem.of(File(local), dev.cluvex.strata.core.fs.LocalFileAccess))
                },
                modifier = Modifier.fillMaxSize().padding(padding),
                controller = controller,
            )
        }
    }
}
