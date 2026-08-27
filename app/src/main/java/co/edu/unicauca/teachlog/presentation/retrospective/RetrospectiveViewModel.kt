package co.edu.unicauca.teachlog.presentation.retrospective

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.LocalDateTimeResolution
import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import co.edu.unicauca.teachlog.domain.model.resolveLocalDateTime
import co.edu.unicauca.teachlog.domain.repository.ActivityDefinitionRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.RetrospectiveDraftRepository
import co.edu.unicauca.teachlog.domain.repository.SessionTimeOverlapException
import co.edu.unicauca.teachlog.domain.repository.TeachingContextRepository
import java.time.Clock
import java.time.Duration
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RetrospectiveViewModel(
    private val repository: RetrospectiveDraftRepository,
    private val activityRepository: ActivityDefinitionRepository,
    private val teachingContextRepository: TeachingContextRepository,
    private val eventSyncScheduler: EventSyncScheduler,
    private val teacherIdProvider: suspend () -> String?,
    private val clock: Clock = Clock.systemDefaultZone(),
) : ViewModel() {
    private val zoneId = clock.zone
    private val now = clock.instant().atZone(zoneId)
    private val _state = MutableStateFlow(
        RetrospectiveState(now.toLocalDate(), now.toLocalTime().minusHours(1), now.toLocalTime())
    )
    val state: StateFlow<RetrospectiveState> = _state
    private var teacherId: String? = null
    private var draftId = UUID.randomUUID()

    init {
        viewModelScope.launch {
            teacherId = teacherIdProvider()
            val teacher = teacherId
            if (teacher == null) {
                _state.update {
                    it.copy(isLoadingContexts = false, message = "No fue posible identificar al usuario.")
                }
                return@launch
            }
            runCatching { teachingContextRepository.getSelectableContexts(teacher) }
                .onSuccess { contexts ->
                    _state.update {
                        it.copy(
                            teachingContexts = contexts,
                            isLoadingContexts = false,
                            message = if (contexts.isEmpty()) {
                                "No tienes contextos académicos disponibles."
                            } else null,
                        )
                    }
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            isLoadingContexts = false,
                            message = "No fue posible cargar los contextos académicos.",
                        )
                    }
                }
        }
    }

    fun updateDate(value: LocalDate) = _state.update { it.copy(date = value, message = null) }
    fun updateStart(value: LocalTime) = _state.update { it.copy(startTime = value, message = null) }
    fun updateEnd(value: LocalTime) = _state.update { it.copy(endTime = value, message = null) }

    fun selectTeachingContext(value: co.edu.unicauca.teachlog.domain.model.TeachingContext) =
        _state.update {
            it.copy(
                selectedTeachingContext = value,
                selectedActivity = null,
                activities = emptyList(),
                message = null,
            )
        }

    fun openSelector() {
        if (_state.value.selectedTeachingContext == null) {
            _state.update { it.copy(message = "Selecciona primero un contexto académico.") }
            return
        }
        _state.update { it.copy(isSelectorOpen = true, isLoadingActivities = true) }
        loadActivities("")
    }

    fun closeSelector() = _state.update { it.copy(isSelectorOpen = false) }
    fun updateSearch(value: String) {
        _state.update { it.copy(search = value, isLoadingActivities = true) }
        loadActivities(value)
    }

    fun selectActivity(value: ActivityDefinition) = _state.update {
        it.copy(selectedActivity = value, isSelectorOpen = false)
    }

    fun distribute() {
        val draft = buildDraft() ?: return
        persist(draft) {
            val editor = draft.toEditorDraft()
            _state.update { it.copy(editorDraft = editor, editorErrors = editor.validateForSubmission()) }
        }
    }

    fun saveDirect(onSaved: () -> Unit) {
        val draft = buildDraft() ?: return
        if (!draft.canSubmit) {
            val editor = draft.toEditorDraft()
            _state.update {
                it.copy(
                    editorDraft = editor,
                    editorErrors = editor.validateForSubmission(),
                    message = "Clasifica todo el tiempo antes de guardar.",
                )
            }
            persist(draft)
            return
        }
        persistAndSubmit(draft, onSaved)
    }

    fun assignPeriod(periodId: UUID) {
        val selected = _state.value.selectedActivity ?: return
        updateEditor(requireNotNull(_state.value.editorDraft).assignActivity(
            periodId, ActivityReference(selected.id, selected.name)
        ))
    }

    fun selectEditorPeriod(periodId: UUID) {
        _state.update { it.copy(editingPeriodId = periodId) }
        openSelector()
    }

    fun applySelectedToPendingPeriod(activity: ActivityDefinition) {
        val periodId = _state.value.editingPeriodId
        _state.update {
            it.copy(
                selectedActivity = activity,
                isSelectorOpen = false,
                editingPeriodId = null,
                message = null,
            )
        }
        if (periodId != null) assignPeriod(periodId)
    }

    fun split(periodId: UUID) {
        val draft = _state.value.editorDraft ?: return
        val period = draft.periods.single { it.id == periodId }
        updateEditor(draft.splitPeriod(periodId, period.startedAt.plusSeconds(
            Duration.between(period.startedAt, period.endedAt).seconds / 2
        )))
    }

    fun updatePeriod(id: UUID, start: java.time.Instant, end: java.time.Instant) =
        updateEditor(requireNotNull(_state.value.editorDraft).updatePeriod(id, start, end))

    fun updateRange(start: java.time.Instant, end: java.time.Instant) =
        updateEditor(requireNotNull(_state.value.editorDraft).updateSessionRange(start, end))

    fun submitEditor(onSaved: () -> Unit) {
        val editor = _state.value.editorDraft ?: return
        if (editor.validateForSubmission().isNotEmpty()) return
        val contextId = _state.value.selectedTeachingContext?.id ?: return
        persistAndSubmit(editor.toRetrospectiveDraft(contextId, zoneId), onSaved)
    }

    fun closeEditor() = _state.update { it.copy(editorDraft = null, message = null) }

    private fun loadActivities(search: String) = viewModelScope.launch {
        val teacher = teacherId ?: return@launch
        val contextId = _state.value.selectedTeachingContext?.id?.toString() ?: return@launch
        runCatching {
            activityRepository.loadPage(teacher, search, teachingContextId = contextId)
        }
            .onSuccess { page -> _state.update { it.copy(activities = page, isLoadingActivities = false) } }
            .onFailure { _state.update { it.copy(isLoadingActivities = false, message = "No fue posible cargar las actividades.") } }
    }

    private fun buildDraft(): RetrospectiveDraft? {
        val state = _state.value
        val context = state.selectedTeachingContext ?: return null.also {
            _state.update { it.copy(message = "Selecciona un contexto académico.") }
        }
        val start = resolve(state.date, state.startTime) ?: return null
        val endDate = if (state.endTime > state.startTime) state.date else state.date.plusDays(1)
        val end = resolve(endDate, state.endTime) ?: return null
        if (state.date < context.period.startDate || endDate > context.period.endDate) {
            _state.update {
                it.copy(message = "El horario debe estar dentro del periodo ${context.period.label}.")
            }
            return null
        }
        return RetrospectiveDraft(
            draftId, context.id, zoneId.id, start, end,
            listOf(DraftActivityPeriod(UUID.randomUUID(), state.selectedActivity?.let {
                ActivityReference(it.id, it.name)
            }, start, end))
        )
    }

    private fun resolve(date: LocalDate, time: LocalTime): java.time.Instant? =
        when (val resolution = resolveLocalDateTime(date.atTime(time), zoneId)) {
            is LocalDateTimeResolution.Unique -> resolution.instant
            is LocalDateTimeResolution.Ambiguous -> resolution.instants.first()
            LocalDateTimeResolution.Nonexistent -> null.also {
                _state.update { state -> state.copy(message = "La hora seleccionada no existe en esta zona horaria.") }
            }
        }

    private fun persist(draft: RetrospectiveDraft, onSuccess: () -> Unit = {}) {
        val teacher = teacherId ?: return
        viewModelScope.launch {
            runCatching { repository.save(teacher, draft) }.onSuccess { onSuccess() }
        }
    }

    private fun persistAndSubmit(draft: RetrospectiveDraft, onSaved: () -> Unit) {
        val teacher = teacherId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, message = null) }
            runCatching {
                repository.save(teacher, draft)
                repository.prepareSubmission(teacher, draft.id)
            }.onSuccess {
                eventSyncScheduler.schedulePendingSync(teacher)
                _state.update { it.copy(isSaving = false) }
                onSaved()
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isSaving = false,
                        message = if (error is SessionTimeOverlapException) {
                            "Conflicto: ${error.conflict.startedAt} – ${error.conflict.endedAt ?: "en curso"}."
                        } else "No fue posible guardar el registro."
                    )
                }
            }
        }
    }

    private fun updateEditor(draft: SessionEditDraft) = _state.update {
        it.copy(editorDraft = draft, editorErrors = draft.validateForSubmission())
    }
}

private fun RetrospectiveDraft.toEditorDraft() =
    SessionEditDraft(id, startedAt, endedAt, periods, pauses = emptyList())
private fun SessionEditDraft.toRetrospectiveDraft(teachingContextId: UUID, zoneId: ZoneId) =
    RetrospectiveDraft(sessionId, teachingContextId, zoneId.id, startedAt, endedAt, periods)
