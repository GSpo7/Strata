package dev.cluvex.strata.feature.chm

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.R
import dev.cluvex.strata.core.fs.LocalFileAccess
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.root.RootManager
import dev.cluvex.strata.core.shizuku.ShizukuManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.jchmlib.ChmFile
import org.jchmlib.ChmTopicsTree
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.util.Locale

data class ChmTopic(val title: String, val path: String, val depth: Int)

data class ChmUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val name: String = "",
    val title: String = "",
    val encoding: String = "UTF-8",
    val homePath: String? = null,
    val topics: List<ChmTopic> = emptyList(),
)

class ChmReaderViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(ChmUiState())
    val state: StateFlow<ChmUiState> = _state.asStateFlow()

    private val lock = Any()
    private var book: ChmFile? = null
    private var tempFile: File? = null

    fun load(path: String, rootEnabled: Boolean) {
        closeBook()
        _state.value = ChmUiState(loading = true, name = File(path).name)
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val local = readableFile(path, rootEnabled)
                    if (local != null) tempFile = local
                    val opened = ChmFile(local?.absolutePath ?: path)
                    synchronized(lock) { book = opened }
                    val topics = ArrayList<ChmTopic>()
                    flattenTopics(opened.topicsTree, 0, topics)
                    Triple(
                        opened.title.orEmpty().ifBlank { File(path).name },
                        opened.homeFile?.takeIf { it.isNotBlank() },
                        topics,
                    ) to opened.encoding.orEmpty().ifBlank { "UTF-8" }
                }
            }
            result.onSuccess { (info, encoding) ->
                val (title, home, topics) = info
                _state.update {
                    it.copy(
                        loading = false,
                        error = null,
                        title = title,
                        encoding = encoding,
                        homePath = home,
                        topics = topics,
                    )
                }
            }.onFailure { error ->
                closeBook()
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: tr(R.string.so_invalid),
                    )
                }
            }
        }
    }

    private suspend fun readableFile(path: String, rootEnabled: Boolean): File? {
        val file = File(path)
        if (file.canRead()) return null
        val access = when {
            rootEnabled -> RootManager.access()
            ShizukuManager.isReady -> ShizukuManager.access()
            else -> null
        } ?: LocalFileAccess
        val cache = File(getApplication<Application>().cacheDir, "chm-reader/${file.name}")
        cache.parentFile?.mkdirs()
        access.openInput(access.file(path)).use { input ->
            cache.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
        }
        return cache
    }

    private fun flattenTopics(node: ChmTopicsTree?, depth: Int, out: MutableList<ChmTopic>) {
        if (node == null || out.size > 5000) return
        val path = node.path.orEmpty()
        if (path.isNotBlank() && !node.title.isNullOrBlank()) {
            out += ChmTopic(node.title, path, depth)
        }
        for (child in node.children) flattenTopics(child, depth + 1, out)
    }

    fun read(requestPath: String): ByteArray? = synchronized(lock) {
        val opened = book ?: return null
        val normalized = if (requestPath.startsWith("/")) requestPath else "/$requestPath"
        val unit = runCatching {
            opened.resolveObject(normalized) ?: opened.resolveObject(requestPath)
        }.getOrNull() ?: return null
        val buffer = runCatching { opened.retrieveObject(unit) }.getOrNull() ?: return null
        val bytes = ByteArray(buffer.remaining())
        buffer.duplicate().get(bytes)
        bytes
    }

    /**
     * CHM pages can be encoded differently from the archive's LCID (many
     * generators store UTF-8 while declaring a Chinese LCID). Prefer a BOM,
     * an explicit meta/XML/CSS charset, then strict UTF-8, and only then the
     * CHM fallback encoding.
     */
    fun charsetFor(path: String, bytes: ByteArray): String {
        bomCharset(bytes)?.let { return it }
        val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
        val declared = when (ext) {
            "html", "htm", "xhtml" -> htmlCharset(bytes)
            "css" -> cssCharset(bytes)
            "xml", "svg" -> xmlCharset(bytes)
            else -> null
        }
        normalizeCharset(declared)?.let { return it }
        if (isUtf8(bytes)) return "UTF-8"
        return normalizeCharset(fallbackEncoding()) ?: "UTF-8"
    }

    private fun fallbackEncoding(): String = synchronized(lock) { book?.encoding?.takeIf { it.isNotBlank() } ?: "UTF-8" }

    private fun bomCharset(bytes: ByteArray): String? = when {
        bytes.size >= 3 && (bytes[0].toInt() and 0xFF) == 0xEF &&
            (bytes[1].toInt() and 0xFF) == 0xBB && (bytes[2].toInt() and 0xFF) == 0xBF -> "UTF-8"
        bytes.size >= 2 && (bytes[0].toInt() and 0xFF) == 0xFF && (bytes[1].toInt() and 0xFF) == 0xFE -> "UTF-16LE"
        bytes.size >= 2 && (bytes[0].toInt() and 0xFF) == 0xFE && (bytes[1].toInt() and 0xFF) == 0xFF -> "UTF-16BE"
        else -> null
    }

    private fun headText(bytes: ByteArray): String =
        String(bytes, 0, minOf(bytes.size, 8192), StandardCharsets.ISO_8859_1)

    private fun htmlCharset(bytes: ByteArray): String? {
        val head = headText(bytes)
        return HTML_CHARSET.find(head)?.groupValues?.getOrNull(1)
            ?: xmlCharset(bytes)
    }

    private fun xmlCharset(bytes: ByteArray): String? =
        XML_ENCODING.find(headText(bytes))?.groupValues?.getOrNull(1)

    private fun cssCharset(bytes: ByteArray): String? =
        CSS_CHARSET.find(headText(bytes))?.groupValues?.getOrNull(1)

    private fun normalizeCharset(raw: String?): String? {
        val label = raw?.trim()?.trim('"', '\'')?.lowercase(Locale.ROOT)?.takeIf { it.isNotEmpty() } ?: return null
        val mapped = when (label) {
            "utf8", "utf-8" -> "UTF-8"
            "gb2312", "gbk", "x-gbk", "gb_2312-80", "csgb2312", "gb2313" -> "GBK"
            "gb18030" -> "GB18030"
            "big5", "big5-hkscs", "x-x-big5" -> "Big5"
            "shift_jis", "shift-jis", "sjis", "x-sjis", "ms_kanji", "windows-31j" -> "Shift_JIS"
            "euc-kr", "euckr", "ks_c_5601-1987" -> "EUC-KR"
            "iso-8859-1", "latin1", "latin-1" -> "ISO-8859-1"
            "windows-1252", "cp1252" -> "windows-1252"
            else -> label
        }
        return runCatching { Charset.forName(mapped).name() }.getOrNull()
            ?: if (mapped == "windows-1252") "ISO-8859-1" else null
    }

    private fun isUtf8(bytes: ByteArray): Boolean {
        var nonAscii = false
        for (b in bytes) {
            if ((b.toInt() and 0x80) != 0) {
                nonAscii = true
                break
            }
        }
        if (!nonAscii) return false
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
            true
        } catch (e: CharacterCodingException) {
            false
        }
    }

    private fun closeBook() {
        synchronized(lock) {
            runCatching { book?.close() }
            book = null
        }
        tempFile?.delete()
        tempFile = null
    }

    override fun onCleared() {
        closeBook()
        super.onCleared()
    }

    private companion object {
        val HTML_CHARSET = Regex("""<meta[^>]*charset\s*=\s*["']?\s*([A-Za-z0-9._-]+)""", RegexOption.IGNORE_CASE)
        val XML_ENCODING = Regex("""<\?xml[^>]*encoding\s*=\s*["']([A-Za-z0-9._-]+)["']""", RegexOption.IGNORE_CASE)
        val CSS_CHARSET = Regex("""@charset\s+["']([A-Za-z0-9._-]+)["']""", RegexOption.IGNORE_CASE)
    }
}
