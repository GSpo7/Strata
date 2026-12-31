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

    fun encoding(): String = synchronized(lock) { book?.encoding?.takeIf { it.isNotBlank() } ?: "UTF-8" }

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
}
