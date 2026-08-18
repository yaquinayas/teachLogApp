package co.edu.unicauca.teachlog.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.repository.SessionHistoryRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HistoryViewModel(
    private val repository: SessionHistoryRepository,
    private val teacherIdProvider: suspend () -> String?,
) : ViewModel() {
    private val _state = MutableStateFlow(HistoryState())
    val state: StateFlow<HistoryState> = _state

    init { load(reset = true) }

    fun retry() = load(reset = true)
    fun loadMore() {
        if (_state.value.hasMore && !_state.value.isLoadingMore) load(reset = false)
    }

    private fun load(reset: Boolean) = viewModelScope.launch {
        val teacherId = teacherIdProvider()
        if (teacherId == null) {
            _state.update { it.copy(isLoading = false, message = "No fue posible identificar al usuario.") }
            return@launch
        }
        _state.update {
            if (reset) it.copy(isLoading = true, message = null)
            else it.copy(isLoadingMore = true, message = null)
        }
        val offset = if (reset) 0 else _state.value.sessions.size
        runCatching { repository.loadPage(teacherId, offset) }
            .onSuccess { page ->
                _state.update {
                    val sessions = if (reset) page.sessions else
                        (it.sessions + page.sessions).distinctBy { session -> session.id }
                    it.copy(
                        sessions = sessions,
                        syncStates = if (reset) page.syncStates else it.syncStates + page.syncStates,
                        isLoading = false,
                        isLoadingMore = false,
                        hasMore = page.hasMore,
                    )
                }
            }
            .onFailure {
                _state.update { state ->
                    state.copy(
                        isLoading = false,
                        isLoadingMore = false,
                        message = "No fue posible cargar el historial.",
                    )
                }
            }
    }
}
