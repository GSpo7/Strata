package dev.cluvex.strata.feature.markdown

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.view.ViewTreeObserver
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import dev.cluvex.strata.core.markdown.MarkdownHtml
import dev.cluvex.strata.core.root.RootManager
import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

/**
 * Hosts the preview WebView.
 *
 * Two kinds of requests are answered locally and everything else is handed to
 * the WebView: `_assets_` URIs come from the APK (`assets/preview`), and
 * `strata.file` URIs are mapped back to the file system, so remote images in a
 * README load like they do in MT Manager. [baseDir] only resolves relative links; the
 * preview deliberately does not restrict which directories can be read, same
 * as MT Manager, which leaves the choice to the user. [allowedRoot] exists for
 * callers that want a subtree.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewWebView(
    html: String?,
    filePath: String?,
    baseDir: String?,
    allowedRoot: String? = null,
    textZoom: Int,
    onExternalUrl: (String) -> Unit,
    onLocalFile: (String) -> Unit,
    modifier: Modifier = Modifier,
    controller: PreviewController = remember { PreviewController() },
    onHeading: ((Int) -> Unit)? = null,
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                setBackgroundColor(Color.TRANSPARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.allowFileAccess = false
                settings.allowContentAccess = false
                settings.loadsImagesAutomatically = true
                settings.textZoom = textZoom
                settings.setSupportZoom(true)
                settings.builtInZoomControls = true
                settings.displayZoomControls = false
                settings.useWideViewPort = true
                settings.loadWithOverviewMode = false
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                        val url = request.url
                        if (isLocalFile(url)) {
                            val target = url.buildUpon().fragment(null).build().toString()
                            if ((view.tag as? String) == target) return false
                            if (!request.isForMainFrame) return false
                            localPathOf(url)?.let(onLocalFile)
                            return true
                        }
                        return when (url.scheme) {
                            "http", "https" -> {
                                onExternalUrl(url.toString())
                                true
                            }
                            else -> true
                        }
                    }

                    override fun onPageFinished(view: WebView, url: String?) {
                        super.onPageFinished(view, url)
                        view.evaluateJavascript(FIX_VH_SCRIPT, null)
                    }

                    override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? {
                        val url = request.url ?: return null
                        if (request.method != "GET" && request.method != "HEAD") return status(405, "Method Not Allowed")
                        val path = url.path ?: return null
                        if (url.toString().startsWith(MarkdownHtml.ASSET_BASE)) {
                            val name = path.substringAfterLast('/')
                            if (name.isEmpty() || name !in ASSET_NAMES) return status(404, "Not Found")
                            val stream = runCatching { view.context.assets.open("preview/$name") }.getOrNull()
                                ?: return status(404, "Not Found")
                            val mime = if (name.endsWith(".js")) "application/javascript" else "text/css"
                            return WebResourceResponse(mime, "utf-8", 200, "OK", noStore(), stream)
                        }
                        if (!isLocalFile(url)) return null
                        val target = localPathOf(url) ?: return status(404, "Not Found")
                        if (!insideRoot(target, allowedRoot)) return status(403, "Forbidden")
                        val file = File(target)
                        val stream = openPreviewFile(file) ?: return status(404, "Not Found")
                        return WebResourceResponse(mimeOf(file), "utf-8", 200, "OK", noStore(), stream)
                    }
                }
                controller.webView = this
            }
        },
        update = { view ->
            view.settings.textZoom = textZoom
            controller.webView = view
            val mainPath = filePath
            if (mainPath != null) {
                val url = fileUrl(mainPath)
                if (view.tag != url) {
                    view.tag = url
                    view.loadWhenMeasured { loadUrl(url) }
                }
            } else if (html != null) {
                val key = html.hashCode()
                if (view.tag != key) {
                    view.tag = key
                    val base = baseDir?.let { root -> fileUrl(if (root.endsWith("/")) root else "$root/") }
                        ?: MarkdownHtml.ASSET_BASE
                    view.loadWhenMeasured { loadDataWithBaseURL(base, html, "text/html", "utf-8", null) }
                }
            }
        },
    )

    if (onHeading != null) {
        LaunchedEffect(controller, onHeading) {
            while (true) {
                delay(450)
                controller.webView?.evaluateJavascript(
                    "window.__strataCurrentHeading ? window.__strataCurrentHeading() : ''",
                ) { value ->
                    val id = value.trim().trim('"')
                    if (id.length > 1 && id[0] == 'h') {
                        id.substring(1).toIntOrNull()?.let(onHeading)
                    }
                }
            }
        }
    }

    LaunchedEffect(controller) {
        controller.scrollToLine = { line ->
            controller.webView?.evaluateJavascript("window.__strataScrollToLine && window.__strataScrollToLine($line)", null)
        }
        controller.scrollToAnchor = { anchor ->
            val safe = anchor.replace("\\", "\\\\").replace("'", "\\'")
            controller.webView?.evaluateJavascript("window.__strataScrollToAnchor && window.__strataScrollToAnchor('$safe')", null)
        }
        controller.find = { text ->
            val safe = text.replace("\\", "\\\\").replace("'", "\\'")
            controller.webView?.evaluateJavascript("window.__strataFindText && window.__strataFindText('$safe')", null)
        }
    }
}

/**
 * WebView resolves `100vh` against its current viewport, which is still zero
 * while the platform view is being attached, so documents with a full-height
 * layout used to render pinned to the top. Waiting for the first real measure
 * keeps `vh` units accurate.
 */
private fun WebView.loadWhenMeasured(load: WebView.() -> Unit) {
    if (height > 0) {
        load()
        return
    }
    val observer = viewTreeObserver
    val listener = object : ViewTreeObserver.OnGlobalLayoutListener {
        override fun onGlobalLayout() {
            if (height <= 0) return
            viewTreeObserver.removeOnGlobalLayoutListener(this)
            load()
        }
    }
    observer.addOnGlobalLayoutListener(listener)
}

/** Imperative hooks the screens use to drive the preview. */
class PreviewController {
    internal var webView: WebView? = null
    var scrollToLine: (Int) -> Unit = {}
    var scrollToAnchor: (String) -> Unit = {}
    var find: (String) -> Unit = {}
}

/**
 * Some local documents size the body with `100vh`; if the WebView measured its
 * viewport before the page settled the value collapses, so the layout pins to
 * the top. Re-applying the real window height after load keeps it centred.
 */
internal const val FIX_VH_SCRIPT =
    "(function(){var h=window.innerHeight;var b=document.body;" +
        "if(!b||h<=0)return;var r=b.getBoundingClientRect();" +
        "if(r.height<h*0.5){b.style.height=h+'px';}})()"

internal const val FILE_HOST = "strata.file"

internal const val FILE_HOST_SCHEME = "https"

private val ASSET_NAMES = setOf("preview.css", "preview.js")

fun fileUrl(path: String): String = "https://$FILE_HOST${Uri.encode(path, "/")}"

fun mimeOf(file: File): String = when (file.extension.lowercase()) {
    "html", "htm", "xhtml" -> "text/html"
    "css" -> "text/css"
    "js", "mjs" -> "application/javascript"
    "json" -> "application/json"
    "svg" -> "image/svg+xml"
    "png" -> "image/png"
    "jpg", "jpeg" -> "image/jpeg"
    "gif" -> "image/gif"
    "webp" -> "image/webp"
    "bmp" -> "image/bmp"
    "ico" -> "image/x-icon"
    "woff" -> "font/woff"
    "woff2" -> "font/woff2"
    "ttf" -> "font/ttf"
    "otf" -> "font/otf"
    "txt" -> "text/plain"
    "md", "markdown" -> "text/markdown"
    else -> "application/octet-stream"
}

private fun isLocalFile(url: Uri): Boolean =
    url.scheme == FILE_HOST_SCHEME && url.host == FILE_HOST

private fun localPathOf(url: Uri): String? {
    val path = url.path ?: return null
    return path.ifEmpty { null }
}

private fun insideRoot(path: String, root: String?): Boolean {
    if (root == null) return true
    val canonicalPath = runCatching { File(path).canonicalPath }.getOrNull()
    val canonicalRoot = runCatching { File(root).canonicalPath }.getOrNull()
    if (canonicalPath != null && canonicalRoot != null) {
        return canonicalPath == canonicalRoot || canonicalPath.startsWith(canonicalRoot.trimEnd('/') + "/")
    }
    val plainPath = File(path).absolutePath
    val plainRoot = File(root).absolutePath
    return plainPath == plainRoot || plainPath.startsWith(plainRoot.trimEnd('/') + "/")
}

private fun noStore(): Map<String, String> = mapOf("Cache-Control" to "no-store")

/**
 * Opens a preview resource, falling back to root when the file lives in a
 * directory the app process cannot read itself.
 */
private fun openPreviewFile(file: File): InputStream? {
    if (runCatching { file.isFile }.getOrDefault(false)) {
        runCatching { file.inputStream() }.getOrNull()?.let { return it }
    }
    val root = runCatching { runBlocking { RootManager.access() } }.getOrNull()
    if (root != null) {
        runCatching { root.openInput(file) }.getOrNull()?.let { return it }
    }
    val shizuku = runCatching { runBlocking { dev.cluvex.strata.core.shizuku.ShizukuManager.access() } }.getOrNull()
    if (shizuku != null) {
        runCatching { shizuku.openInput(file) }.getOrNull()?.let { return it }
    }
    return null
}

private fun status(code: Int, message: String): WebResourceResponse =
    WebResourceResponse("text/plain", "utf-8", code, message, emptyMap(), ByteArrayInputStream(ByteArray(0)))
