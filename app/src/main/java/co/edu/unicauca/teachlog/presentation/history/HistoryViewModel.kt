package co.edu.unicauca.teachlog.presentation.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.repository.SessionHistoryRepository
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import co.edu.unicauca.teachlog.domain.repository.ActivityDefinitionRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.SessionEditDraftRepository
import co.edu.unicauca.teachlog.domain.repository.SessionTimeOverlapException
import co.edu.unicauca.teachlog.presentation.sessioneditor.PeriodDistributionState
import co.edu.unicauca.teachlog.presentation.sessioneditor.MIN_DISTRIBUTABLE_DURATION
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.Job

class HistoryViewModel(
    private val repository: SessionHistoryRepository,
    private val editRepository: SessionEditDraftRepository,
    private val activityRepository: ActivityDefinitionRepository,
    private val eventSyncScheduler: EventSyncScheduler,
    private val teacherIdProvider: suspend () -> String?,
) : ViewModel() {
    private val _state = MutableStateFlow(HistoryState())
    val state: StateFlow<HistoryState> = _state
    private var localHistoryJob: Job? = null
    private var refreshJob: Job? = null

    fun onVisible() {
        observeLocalHistory()
        load(reset = true)
    }

    fun retry() = load(reset = true)
    fun loadMore() {
        if (_state.value.hasMore && !_state.value.isLoadingMore) load(reset = false)
    }

    fun openDetail(sessionId: UUID) {
        _state.update { state ->
            state.copy(selectedSession = state.sessions.singleOrNull { it.id == sessionId }, message = null)
        }
    }

    fun closeDetail() = _state.update {
        it.copy(
            selectedSession = null,
            editorDraft = null,
            periodDistribution = null,
            message = null,
        )
    }

    fun openEditor() {
        val session = _state.value.selectedSession ?: return
        viewModelScope.launch {
            val teacher = teacherIdProvider() ?: return@launch
            _state.update { it.copy(isSavingEditor = true, message = null) }
            runCatching {
                val refreshed = repository.refreshDetail(teacher, session.id.toString())
                val draft = editRepository.getDraft(teacher, session.id)
                    ?: SessionEditDraft.from(refreshed).also {
                        editRepository.saveDraft(teacher, it)
                    }
                refreshed to draft
            }.onSuccess { (refreshed, draft) ->
                _state.update {
                    it.copy(
                        selectedSession = refreshed,
                        editorDraft = draft,
                        editorErrors = draft.validateForSubmission(),
                        isSavingEditor = false,
                    )
                }
            }.onFailure {
                _state.update { it.copy(isSavingEditor = false, message = "No fue posible abrir la sesión.") }
            }
        }
    }

    fun closeEditor() {
        _state.update { it.copy(periodDistribution = null) }
        persistDraft(close = true)
    }

    fun discardEditorChanges() {
        val draft = _state.value.editorDraft ?: return
        viewModelScope.launch {
            val teacher = teacherIdProvider() ?: return@launch
            _state.update { it.copy(isSavingEditor = true, message = null) }
            runCatching { editRepository.discardDraft(teacher, draft.sessionId) }
                .onSuccess {
                    _state.update {
                        it.copy(
                            editorDraft = null,
                            editorErrors = emptySet(),
                            periodDistribution = null,
                            isSelectorOpen = false,
                            editingPeriodId = null,
                            isSavingEditor = false,
                        )
                    }
                }
                .onFailure {
                    _state.update {
                        it.copy(isSavingEditor = false, message = "No fue posible descartar los cambios.")
                    }
                }
        }
    }

    fun selectPeriodActivity(periodId: UUID) {
        _state.update {
            it.copy(editingPeriodId = periodId, isSelectorOpen = true, search = "", message = null)
        }
        loadActivities(reset = true)
    }

    fun closeActivitySelector() = _state.update {
        it.copy(isSelectorOpen = false, selectedActivity = null, editingPeriodId = null)
    }

    fun updateSearch(value: String) {
        _state.update { it.copy(search = value) }
        loadActivities(reset = true)
    }

    fun selectActivity(activity: ActivityDefinition) = _state.update {
        it.copy(selectedActivity = activity)
    }

    fun confirmActivitySelection() {
        val activity = _state.value.selectedActivity ?: return
        val distribution = _state.value.periodDistribution
        if (distribution != null) {
            _state.update {
                it.copy(
                    periodDistribution = distribution.assignLast(
                        ActivityReference(activity.id, activity.name)
                    ),
                )
            }
        } else {
            val draft = _state.value.editorDraft ?: return
            val periodId = _state.value.editingPeriodId ?: return
            updateDraft(draft.assignActivity(periodId, ActivityReference(activity.id, activity.name)))
        }
        _state.update {
            it.copy(isSelectorOpen = false, selectedActivity = null, editingPeriodId = null)
        }
        if (distribution == null) persistDraft(close = false)
    }

    fun openPeriodDistribution(periodId: UUID) {
        val period = _state.value.editorDraft?.periods?.singleOrNull { it.id == periodId } ?: return
        if (Duration.between(period.startedAt, period.endedAt) < MIN_DISTRIBUTABLE_DURATION) return
        _state.update {
            it.copy(
                periodDistribution = PeriodDistributionState.from(period),
                message = null,
            )
        }
    }

    fun cancelPeriodDistribution() = _state.update {
        it.copy(periodDistribution = null, message = null)
    }

    fun updateDistributionDuration(minutes: Long) {
        val distribution = _state.value.periodDistribution ?: return
        runCatching { distribution.updateLastDuration(minutes) }
            .onSuccess { changed ->
                _state.update { it.copy(periodDistribution = changed, message = null) }
            }
            .onFailure {
                _state.update { it.copy(message = "La duración supera el periodo disponible.") }
            }
    }

    fun addDistributionActivity() {
        val distribution = _state.value.periodDistribution ?: return
        runCatching { distribution.addActivity() }
            .onSuccess { changed ->
                _state.update { it.copy(periodDistribution = changed, message = null) }
            }
    }

    fun removeLastDistributionActivity() {
        val distribution = _state.value.periodDistribution ?: return
        runCatching { distribution.removeLast() }
            .onSuccess { changed ->
                _state.update { it.copy(periodDistribution = changed, message = null) }
            }
    }

    fun selectDistributionActivity() {
        val entryId = _state.value.periodDistribution?.entries?.lastOrNull()?.id ?: return
        selectPeriodActivity(entryId)
    }

    fun confirmPeriodDistribution() {
        val draft = _state.value.editorDraft ?: return
        val distribution = _state.value.periodDistribution ?: return
        if (!distribution.canConfirm) return
        val changed = draft.replacePeriodDistribution(
            distribution.originalPeriodId,
            distribution.toPeriods(),
        )
        updateDraft(changed)
        _state.update { it.copy(periodDistribution = null, message = null) }
        persistDraft(close = false)
    }

    fun loadMoreActivities() {
        if (_state.value.canLoadMoreActivities) loadActivities(reset = false)
    }

    fun splitPeriod(periodId: UUID) {
        val draft = _state.value.editorDraft ?: return
        val period = draft.periods.single { it.id == periodId }
        val duration = Duration.between(period.startedAt, period.endedAt)
        if (duration >= MIN_DISTRIBUTABLE_DURATION) {
            updateDraft(draft.splitPeriod(periodId, period.startedAt.plusSeconds(duration.seconds / 2)))
        }
    }

    fun updatePeriodTime(periodId: UUID, startedAt: Instant, endedAt: Instant) {
        val draft = _state.value.editorDraft ?: return
        updateDraft(draft.updatePeriod(periodId, startedAt, endedAt))
    }

    fun updateSessionTime(startedAt: Instant, endedAt: Instant) {
        val draft = _state.value.editorDraft ?: return
        updateDraft(draft.updateSessionRange(startedAt, endedAt))
    }

    fun submitEditor() {
        val draft = _state.value.editorDraft ?: return
        val errors = draft.validateForSubmission()
        if (errors.isNotEmpty()) {
            _state.update { it.copy(editorErrors = errors) }
            return
        }
        viewModelScope.launch {
            val teacher = teacherIdProvider() ?: return@launch
            _state.update { it.copy(isSavingEditor = true, message = null) }
            runCatching {
                editRepository.saveDraft(teacher, draft)
                editRepository.prepareSubmission(teacher, draft.sessionId)
            }.onSuccess {
                eventSyncScheduler.schedulePendingSync(teacher)
                _state.update {
                    it.copy(
                        editorDraft = null,
                        periodDistribution = null,
                        selectedSession = null,
                        isSavingEditor = false,
                        message = "Cambios pendientes de sincronizar.",
                    )
                }
                load(reset = true)
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isSavingEditor = false,
                        message = if (error is SessionTimeOverlapException) {
                            "Conflicto: ${formatConflictTime(error.conflict.startedAt)} – " +
                                "${error.conflict.endedAt?.let(::formatConflictTime) ?: "en curso"}."
                        } else {
                            "No fue posible guardar los cambios."
                        },
                    )
                }
            }
        }
    }

    private fun updateDraft(draft: SessionEditDraft) = _state.update {
        it.copy(editorDraft = draft, editorErrors = draft.validateForSubmission())
    }

    private fun persistDraft(close: Boolean) {
        val draft = _state.value.editorDraft ?: return
        viewModelScope.launch {
            val teacher = teacherIdProvider() ?: return@launch
            runCatching { editRepository.saveDraft(teacher, draft) }.onSuccess {
                _state.update { state ->
                    state.copy(editorDraft = if (close) null else state.editorDraft)
                }
            }
        }
    }

    private fun observeLocalHistory() {
        if (localHistoryJob != null) return
        localHistoryJob = viewModelScope.launch {
            val teacher = teacherIdProvider()
            if (teacher == null) {
                _state.update {
                    it.copy(isLoading = false, message = "No fue posible identificar al usuario.")
                }
                return@launch
            }
            repository.observeLocalHistory(teacher).collect { local ->
                _state.update {
                    it.copy(
                        sessions = local.sessions,
                        syncStates = local.syncStates,
                        isLoading = false,
                    )
                }
            }
        }
    }

    private fun loadActivities(reset: Boolean) = viewModelScope.launch {
        val teacher = teacherIdProvider() ?: return@launch
        val offset = if (reset) 0 else _state.value.activities.size
        _state.update { it.copy(isLoadingActivities = true) }
        val contextId = _state.value.selectedSession?.teachingContextId?.toString()
        if (contextId == null) {
            _state.update {
                it.copy(
                    isLoadingActivities = false,
                    message = "La sesión no tiene un contexto académico disponible.",
                )
            }
            return@launch
        }
        runCatching {
            activityRepository.loadPage(
                teacher,
                _state.value.search,
                offset,
                teachingContextId = contextId,
            )
        }
            .onSuccess { page ->
                _state.update {
                    it.copy(
                        activities = if (reset) page else (it.activities + page).distinctBy { item -> item.id },
                        isLoadingActivities = false,
                        canLoadMoreActivities = page.size == 20,
                    )
                }
            }.onFailure {
                _state.update { it.copy(isLoadingActivities = false, message = "No fue posible cargar las actividades.") }
            }
    }

    private fun load(reset: Boolean) {
        if (reset && refreshJob?.isActive == true) return
        val job = viewModelScope.launch {
            val teacherId = teacherIdProvider()
            if (teacherId == null) {
                _state.update {
                    it.copy(
                        isLoading = false,
                        isRefreshing = false,
                        message = "No fue posible identificar al usuario.",
                    )
                }
                return@launch
            }
            _state.update {
                when {
                    !reset -> it.copy(isLoadingMore = true, message = null)
                    it.sessions.isEmpty() -> it.copy(isLoading = true, message = null)
                    else -> it.copy(isRefreshing = true, message = null)
                }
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
                            isRefreshing = false,
                            isLoadingMore = false,
                            hasMore = page.hasMore,
                        )
                    }
                }
                .onFailure {
                    _state.update { state ->
                        state.copy(
                            isLoading = false,
                            isRefreshing = false,
                            isLoadingMore = false,
                            message = "No fue posible cargar el historial.",
                        )
                    }
                }
        }
        if (reset) refreshJob = job
    }
}

private val conflictDateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.US)

private fun formatConflictTime(instant: Instant): String =
    conflictDateTimeFormatter.format(instant.atZone(ZoneId.systemDefault()))
