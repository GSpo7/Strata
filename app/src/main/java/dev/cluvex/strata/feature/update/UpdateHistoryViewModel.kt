package dev.cluvex.strata.feature.update

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.cluvex.strata.core.update.UpdateRelease
import dev.cluvex.strata.core.update.UpdateRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class UpdateHistoryUiState(
    val loading: Boolean = false,
    val releases: List<UpdateRelease> = emptyList(),
    val error: String? = null,
)

class UpdateHistoryViewModel : ViewModel() {

    private val _state = MutableStateFlow(UpdateHistoryUiState())
    val state: StateFlow<UpdateHistoryUiState> = _state.asStateFlow()

    private var loaded = false

    fun load(mirror: String? = null, force: Boolean = false) {
        if (_state.value.loading) return
        if (loaded && !force) return
        loaded = true
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            UpdateRepository.history(mirror).fold(
                onSuccess = { list ->
                    _state.update { it.copy(loading = false, releases = list) }
                },
                onFailure = { error ->
                    loaded = false
                    _state.update {
                        it.copy(loading = false, error = error.message ?: error.javaClass.simpleName)
                    }
                },
            )
        }
    }
}
