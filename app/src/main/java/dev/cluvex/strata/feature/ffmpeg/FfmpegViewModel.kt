package dev.cluvex.strata.feature.ffmpeg

import android.app.Application
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.R
import dev.cluvex.strata.core.fs.FsUtil
import dev.cluvex.strata.core.fs.LocalFileAccess
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.media.FfmpegCommands
import dev.cluvex.strata.core.media.FfmpegEngine
import dev.cluvex.strata.core.media.FfmpegRequest
import dev.cluvex.strata.core.media.MediaFiles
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

data class FfmpegInput(val path: String, val name: String, val local: File)

data class FfmpegUiState(
    val loading: Boolean = true,
    val error: String? = null,
    val inputs: List<FfmpegInput> = emptyList(),
    val audioOnlyInput: Boolean = false,
    val imageInput: Boolean = false,
    val running: Boolean = false,
    val progress: Float? = null,
    val probing: Boolean = false,
    val info: String? = null,
    val output: String? = null,
    val message: String? = null,
)

class FfmpegViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(FfmpegUiState())
    val state: StateFlow<FfmpegUiState> = _state.asStateFlow()

    private var cancelled = false

    fun load(paths: List<String>) {
        _state.value = FfmpegUiState(loading = true)
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val cache = File(getApplication<Application>().cacheDir, "ffmpeg-inputs")
                    paths.mapNotNull { path ->
                        val file = File(path)
                        val access: dev.cluvex.strata.core.fs.FileAccess = when {
                            file.canRead() -> LocalFileAccess
                            else -> {
                                val privileged = RootManager.access()
                                    ?: (if (ShizukuManager.isReady) ShizukuManager.access() else null)
                                privileged ?: LocalFileAccess
                            }
                        }
                        val local = MediaFiles.readable(file, access, cache)
                        if (local.exists()) FfmpegInput(path, file.name, local) else null
                    }
                }
            }
            result.onSuccess { inputs ->
                _state.update {
                    it.copy(
                        loading = false,
                        inputs = inputs,
                        audioOnlyInput = inputs.isNotEmpty() && inputs.all { input -> FfmpegCommands.isAudioName(input.name) },
                        imageInput = inputs.isNotEmpty() && inputs.all { input -> FfmpegCommands.isImageName(input.name) },
                        error = if (inputs.isEmpty()) tr(R.string.ffmpeg_no_input) else null,
                    )
                }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = error.message ?: error.javaClass.simpleName) }
            }
        }
    }

    fun consumeMessage() = _state.update { it.copy(message = null) }

    fun clearInfo() = _state.update { it.copy(info = null) }

    fun probe() {
        if (_state.value.running || _state.value.probing) return
        val input = _state.value.inputs.firstOrNull() ?: return
        _state.update { it.copy(probing = true) }
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                val info = FfmpegEngine.probe(input.local.path)
                if (info != null) FfmpegEngine.describe(info) else tr(R.string.ffmpeg_probe_failed)
            }
            _state.update { it.copy(probing = false, info = text) }
        }
    }

    fun cancel() {
        cancelled = true
        FfmpegEngine.cancelCurrent()
    }

    fun run(request: FfmpegRequest) {
        val current = _state.value
        if (current.running || current.inputs.isEmpty()) return
        if (!FfmpegEngine.supported) {
            _state.update { it.copy(message = tr(R.string.ffmpeg_unsupported)) }
            return
        }
        cancelled = false
        val effective = request.copy(
            audioOnlyInput = current.audioOnlyInput,
            imageInput = current.imageInput,
        )
        val first = current.inputs.first()
        val source = File(first.path)
        val extension = FfmpegCommands.outputExtension(effective, source)
        val base = effective.outputName.trim()
            .replace('/', '_')
            .ifBlank { source.nameWithoutExtension + "_ffmpeg" }
        val parent = source.parentFile?.takeIf { it.canWrite() }
            ?: Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        val sequence = FfmpegCommands.imageSequence(effective)
        val wanted = if (sequence) File(parent, "$base-%03d.$extension") else File(parent, "$base.$extension")
        val target = FsUtil.uniqueSibling(wanted, isDirectory = false)
        val outputPath = target.absolutePath
        val concatList = if (effective.merge && current.inputs.size > 1) {
            File(getApplication<Application>().cacheDir, "ffmpeg-concat-${System.nanoTime()}.txt").apply {
                parentFile?.mkdirs()
                writeText(
                    current.inputs.joinToString("\n") { input ->
                        val escaped = input.local.absolutePath.replace("'", "'\\''")
                        "file '$escaped'"
                    },
                )
            }
        } else null
        val args = FfmpegCommands.arguments(effective, current.inputs.map { it.local }, outputPath, concatList)
        _state.update { it.copy(running = true, progress = null, message = null, output = null) }
        FfmpegEngine.execute(
            arguments = args,
            onStatistics = { },
            onComplete = { ok, text ->
                concatList?.delete()
                val actual = if (sequence) {
                    parent.listFiles()
                        ?.filter { it.isFile && it.name.startsWith("$base-") && it.name.endsWith(".$extension") }
                        ?.minByOrNull { it.name }
                        ?: target
                } else target
                val message = when {
                    cancelled -> tr(R.string.ffmpeg_cancelled)
                    ok -> tr(R.string.ffmpeg_success, actual.name)
                    else -> tr(R.string.ffmpeg_failed, text.takeLast(400).ifBlank { tr(R.string.ffmpeg_failed_unknown) })
                }
                _state.update {
                    it.copy(
                        running = false,
                        output = if (ok) actual.absolutePath else null,
                        message = message,
                    )
                }
            },
        )
    }

    override fun onCleared() {
        FfmpegEngine.cancelCurrent()
        super.onCleared()
    }
}
