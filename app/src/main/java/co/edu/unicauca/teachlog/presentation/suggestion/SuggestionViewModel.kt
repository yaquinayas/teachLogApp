package co.edu.unicauca.teachlog.presentation.suggestion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestion
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestionStatus
import co.edu.unicauca.teachlog.domain.repository.ActivitySuggestionConflictException
import co.edu.unicauca.teachlog.domain.repository.ActivitySuggestionRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SuggestionViewModel(
    private val repository: ActivitySuggestionRepository,
) : ViewModel() {
    private val _state = MutableStateFlow(SuggestionState())
    val state: StateFlow<SuggestionState> = _state

    fun updateName(value: String) = _state.update { it.copy(name = value, message = null) }
    fun updateDescription(value: String) = _state.update { it.copy(description = value, message = null) }

    fun openForm() = _state.update {
        it.copy(mode = SuggestionMode.FORM, name = "", description = "", editingId = null, message = null)
    }

    fun openList() {
        _state.update { it.copy(mode = SuggestionMode.LIST, message = null) }
        load(reset = true)
    }

    fun edit(suggestion: ActivitySuggestion) {
        if (suggestion.status != ActivitySuggestionStatus.PENDING) return
        _state.update {
            it.copy(
                mode = SuggestionMode.FORM,
                name = suggestion.proposedName,
                description = suggestion.proposedDescription.orEmpty(),
                editingId = suggestion.id,
                message = null,
            )
        }
    }

    fun submit() {
        val current = _state.value
        if (current.name.isBlank() || current.isSaving) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, message = null) }
            runCatching {
                current.editingId?.let { id ->
                    repository.update(id, current.name, current.description)
                } ?: repository.create(current.name, current.description)
            }.onSuccess {
                _state.update {
                    it.copy(
                        mode = SuggestionMode.LIST,
                        name = "",
                        description = "",
                        editingId = null,
                        isSaving = false,
                        message = "Sugerencia pendiente de revisión.",
                    )
                }
                load(reset = true)
            }.onFailure(::showError)
        }
    }

    fun delete(suggestion: ActivitySuggestion) {
        if (suggestion.status != ActivitySuggestionStatus.PENDING) return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, message = null) }
            runCatching { repository.delete(suggestion.id) }
                .onSuccess {
                    _state.update { it.copy(isSaving = false, message = "Sugerencia eliminada.") }
                    load(reset = true)
                }
                .onFailure(::showError)
        }
    }

    fun loadMore() {
        if (_state.value.hasMore && !_state.value.isLoading) load(reset = false)
    }

    private fun load(reset: Boolean) = viewModelScope.launch {
        val offset = if (reset) 0 else _state.value.suggestions.size
        _state.update { it.copy(isLoading = true) }
        runCatching { repository.loadPage(offset) }
            .onSuccess { page ->
                _state.update {
                    it.copy(
                        suggestions = if (reset) page else (it.suggestions + page).distinctBy { item -> item.id },
                        isLoading = false,
                        hasMore = page.size == PAGE_SIZE,
                    )
                }
            }
            .onFailure(::showError)
    }

    private fun showError(error: Throwable) = _state.update {
        it.copy(
            isLoading = false,
            isSaving = false,
            message = if (error is ActivitySuggestionConflictException) {
                "La operación no puede realizarse porque existe un conflicto con otra actividad."
            } else {
                "No fue posible actualizar las sugerencias."
            },
        )
    }

    private companion object { const val PAGE_SIZE = 20 }
}
