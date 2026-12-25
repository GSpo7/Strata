package dev.cluvex.strata.feature.so

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.R
import dev.cluvex.strata.core.elf.ElfInfo
import dev.cluvex.strata.core.elf.ElfParser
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
import java.io.File

data class SoUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val path: String = "",
    val size: Long = 0,
    val info: ElfInfo? = null,
)

class SoEditorViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(SoUiState())
    val state: StateFlow<SoUiState> = _state.asStateFlow()

    fun load(path: String, rootEnabled: Boolean) {
        _state.value = SoUiState(path = path)
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val file = File(path)
                    if (file.canRead()) {
                        file.length() to ElfParser.parse(file)
                    } else {
                        val access = when {
                            rootEnabled -> RootManager.access()
                            else -> if (ShizukuManager.isReady) ShizukuManager.access() else null
                        } ?: LocalFileAccess
                        val cache = File(getApplication<Application>().cacheDir, "so-editor/${file.name}")
                        cache.parentFile?.mkdirs()
                        access.openInput(access.file(path)).use { input ->
                            cache.outputStream().use { output -> input.copyTo(output, 256 * 1024) }
                        }
                        cache.length() to ElfParser.parse(cache)
                    }
                }
            }
            result.onSuccess { (size, info) ->
                _state.update { it.copy(loading = false, size = size, info = info) }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = error.message ?: tr(R.string.so_invalid)) }
            }
        }
    }
}
