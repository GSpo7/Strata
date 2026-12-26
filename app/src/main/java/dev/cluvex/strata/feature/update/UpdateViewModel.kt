package dev.cluvex.strata.feature.update

import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.R
import dev.cluvex.strata.core.i18n.tr
import dev.cluvex.strata.core.update.NoReleaseException
import dev.cluvex.strata.core.update.UpdateDownloader
import dev.cluvex.strata.core.update.UpdateRelease
import dev.cluvex.strata.core.update.UpdateRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class UpdateUiState(
    val checking: Boolean = false,
    val release: UpdateRelease? = null,
    val upToDate: Boolean = false,
    val noRelease: Boolean = false,
    val checkError: String? = null,
    val downloading: Boolean = false,
    val paused: Boolean = false,
    val progress: Float = 0f,
    val installFile: File? = null,
    val downloadError: String? = null,
    val autoPrompt: Boolean = false,
)

class UpdateViewModel(app: Application) : AndroidViewModel(app) {

    private val _state = MutableStateFlow(UpdateUiState())
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var job: Job? = null
    private var downloader: UpdateDownloader? = null
    private var autoDownloadedVersion: String? = null
    private var autoChecked = false

    fun autoCheck(mirror: String? = null) {
        if (autoChecked) return
        autoChecked = true
        if (!_state.value.checking && !_state.value.downloading) check(mirror, auto = true)
    }

    fun check(mirror: String? = null, auto: Boolean = false) {
        if (_state.value.checking || _state.value.downloading) return
        downloader?.cancel()
        downloader = null
        job?.cancel()
        _state.update {
            it.copy(
                checking = true,
                paused = false,
                release = null,
                upToDate = false,
                noRelease = false,
                checkError = null,
                downloadError = null,
                installFile = null,
            )
        }
        job = viewModelScope.launch {
            UpdateRepository.latest(mirror).fold(
                onSuccess = { release ->
                    val newer = UpdateRepository.isNewer(release.tag, dev.cluvex.strata.BuildConfig.VERSION_NAME)
                    _state.update {
                        it.copy(
                            checking = false,
                            release = release.takeIf { newer },
                            upToDate = !newer,
                            autoPrompt = auto && newer,
                        )
                    }
                },
                onFailure = { error ->
                    if (error is NoReleaseException) {
                        _state.update { it.copy(checking = false, noRelease = true) }
                    } else {
                        _state.update {
                            it.copy(
                                checking = false,
                                checkError = error.message ?: error.javaClass.simpleName,
                            )
                        }
                    }
                },
            )
        }
    }

    fun claimAutoDownload(version: String): Boolean {
        if (autoDownloadedVersion == version) return false
        autoDownloadedVersion = version
        return true
    }

    fun dismissPrompt() {
        _state.update { it.copy(autoPrompt = false) }
    }

    fun download(mirror: String? = null) {
        val release = _state.value.release ?: return
        if (_state.value.downloading) return
        val asset = UpdateRepository.pickAsset(release, Build.SUPPORTED_ABIS.toList())
        if (asset == null) {
            _state.update { it.copy(downloadError = tr(R.string.update_no_apk)) }
            return
        }
        val resume = _state.value.paused
        val dir = File(getApplication<Application>().cacheDir, "updates")
        val newDownloader = UpdateDownloader(asset, dir, mirror)
        downloader = newDownloader
        _state.update {
            it.copy(
                downloading = true,
                paused = false,
                progress = if (resume) it.progress else 0f,
                downloadError = null,
                installFile = null,
            )
        }
        job = viewModelScope.launch {
            runCatching {
                newDownloader.download(resume) { progress ->
                    _state.update { it.copy(progress = progress) }
                }
            }.onSuccess { file ->
                if (downloader !== newDownloader) return@onSuccess
                _state.update { it.copy(downloading = false, progress = 1f, installFile = file) }
            }.onFailure { error ->
                if (downloader !== newDownloader) return@onFailure
                _state.update {
                    it.copy(
                        downloading = false,
                        downloadError = error.message ?: error.javaClass.simpleName,
                    )
                }
            }
        }
    }

    fun pause() {
        if (!_state.value.downloading || _state.value.paused) return
        downloader?.cancel()
        downloader = null
        job?.cancel()
        _state.update { it.copy(downloading = false, paused = true) }
    }

    fun resume(mirror: String? = null) {
        if (!_state.value.paused) return
        download(mirror)
    }

    fun cancelDownload() {
        downloader?.cancel()
        downloader = null
        job?.cancel()
        val release = _state.value.release
        if (release != null) {
            val asset = UpdateRepository.pickAsset(release, Build.SUPPORTED_ABIS.toList())
            if (asset != null) {
                val dir = File(getApplication<Application>().cacheDir, "updates")
                val safeName = File(asset.name).name.ifBlank { "strata-update.apk" }
                File(dir, safeName).delete()
                File(dir, "$safeName.part").delete()
            }
        }
        _state.value.installFile?.delete()
        _state.update {
            it.copy(
                downloading = false,
                paused = false,
                progress = 0f,
                installFile = null,
                downloadError = null,
            )
        }
    }

    fun consumeInstall() {
        _state.update { it.copy(installFile = null) }
    }

    fun installFailed() {
        _state.update { it.copy(installFile = null, downloadError = tr(R.string.update_install_failed)) }
    }
}
