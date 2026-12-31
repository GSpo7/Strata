package dev.cluvex.strata.feature.chm

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.cluvex.strata.R
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream

private const val CHM_HOST = "chm.local"

private fun chmUrl(path: String): String {
    val clean = path.trim().removePrefix("/")
    return "https://$CHM_HOST/$clean"
}

private fun mimeOf(path: String): String = when (path.substringAfterLast('.', "").lowercase()) {
    "html", "htm", "xhtml" -> "text/html"
    "css" -> "text/css"
    "js", "mjs" -> "application/javascript"
    "json" -> "application/json"
    "xml" -> "application/xml"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "bmp" -> "image/bmp"
    "svg" -> "image/svg+xml"
    "ico" -> "image/x-icon"
    "txt" -> "text/plain"
    "woff" -> "font/woff"
    "woff2" -> "font/woff2"
    "ttf" -> "font/ttf"
    else -> "application/octet-stream"
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun ChmReaderScreen(
    path: String,
    rootEnabled: Boolean,
    onBack: () -> Unit,
    vm: ChmReaderViewModel = viewModel(),
) {
    LaunchedEffect(path) { vm.load(path, rootEnabled) }
    val ui by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var currentUrl by remember(path) { mutableStateOf<String?>(null) }
    BackHandler(onBack = onBack)

    LaunchedEffect(ui.loading, ui.homePath) {
        if (!ui.loading && currentUrl == null) {
            currentUrl = chmUrl(ui.homePath ?: ui.topics.firstOrNull()?.path ?: "")
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !ui.loading && ui.topics.isNotEmpty(),
        drawerContent = {
            ModalDrawerSheet {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        ui.title.ifBlank { ui.name },
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        stringResource(R.string.chm_toc),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }
                if (ui.topics.isEmpty()) {
                    Text(
                        stringResource(R.string.chm_no_toc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                } else {
                    LazyColumn(Modifier.fillMaxSize()) {
                        items(ui.topics, key = { "${it.depth}:${it.path}:${it.title}" }) { topic ->
                            Text(
                                topic.title,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        currentUrl = chmUrl(topic.path)
                                        scope.launch { drawerState.close() }
                                    }
                                    .padding(
                                        start = (16 + topic.depth * 14).dp,
                                        end = 16.dp,
                                        top = 10.dp,
                                        bottom = 10.dp,
                                    ),
                            )
                        }
                    }
                }
            }
        },
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                ui.title.ifBlank { ui.name },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                stringResource(R.string.chm_reader),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back))
                        }
                    },
                    actions = {
                        if (ui.topics.isNotEmpty()) {
                            IconButton(onClick = { scope.launch { drawerState.open() } }) {
                                Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = stringResource(R.string.chm_toc))
                            }
                        }
                    },
                )
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                when {
                    ui.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(stringResource(R.string.common_loading), style = MaterialTheme.typography.bodyMedium)
                    }
                    ui.error != null -> Text(
                        stringResource(R.string.chm_error, ui.error.orEmpty()),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(24.dp),
                    )
                    else -> {
                        val target = currentUrl
                        if (target == null) {
                            Text(
                                stringResource(R.string.chm_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(24.dp),
                            )
                        } else {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        webViewClient = object : WebViewClient() {
                                            override fun shouldInterceptRequest(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                            ): WebResourceResponse? {
                                                val uri = request?.url ?: return null
                                                if (uri.host != CHM_HOST) return null
                                                val bytes = vm.read(uri.path ?: "/")
                                                    ?: return WebResourceResponse(
                                                        "text/plain",
                                                        "UTF-8",
                                                        404,
                                                        "Not Found",
                                                        emptyMap(),
                                                        ByteArrayInputStream(ByteArray(0)),
                                                    )
                                                val path = uri.path.orEmpty()
                                                val mime = mimeOf(path)
                                                val encoding = if (
                                                    mime.startsWith("text/") ||
                                                    mime.contains("javascript") ||
                                                    mime.contains("json") ||
                                                    mime.contains("xml")
                                                ) vm.charsetFor(path, bytes) else null
                                                return WebResourceResponse(
                                                    mime,
                                                    encoding,
                                                    200,
                                                    "OK",
                                                    emptyMap(),
                                                    ByteArrayInputStream(bytes),
                                                )
                                            }

                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                            ): Boolean {
                                                val uri = request?.url ?: return false
                                                if (uri.host == CHM_HOST) return false
                                                runCatching {
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, Uri.parse(uri.toString()))
                                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                                                    )
                                                }
                                                return true
                                            }
                                        }
                                    }
                                },
                                update = { web ->
                                    if (web.tag != target) {
                                        web.tag = target
                                        web.loadUrl(target)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
