package co.edu.unicauca.teachlog.presentation.retrospective

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import co.edu.unicauca.teachlog.domain.model.LocalDateTimeResolution
import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import co.edu.unicauca.teachlog.domain.model.resolveLocalDateTime
import co.edu.unicauca.teachlog.domain.repository.ActivityDefinitionRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.RetrospectiveDraftRepository
import co.edu.unicauca.teachlog.domain.repository.SessionTimeOverlapException
import co.edu.unicauca.teachlog.domain.repository.TeachingContextRepository
import java.time.Clock
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
        RetrospectiveState(now.toLocalDate(), now.toLocalTime().minusHours(1))
    )
    val state: StateFlow<RetrospectiveState> = _state
    private var teacherId: String? = null
    private var draftId = UUID.randomUUID()
    private var activityLoadJob: Job? = null
    private var activityLoadKey: Pair<String, String>? = null
    private var contextLoadJob: Job? = null

    init {
        loadContexts()
    }

    private fun loadContexts() {
        if (contextLoadJob?.isActive == true) return
        contextLoadJob = viewModelScope.launch {
            teacherId = teacherIdProvider()
            val teacher = teacherId
            if (teacher == null) {
                _state.update {
                    it.copy(isLoadingContexts = false, message = "No fue posible identificar al usuario.")
                }
                return@launch
            }
            val cached = runCatching {
                teachingContextRepository.getCachedSelectableContexts(teacher)
            }.getOrDefault(emptyList())
            val cachedAt = runCatching {
                teachingContextRepository.getCacheLastUpdatedAt(teacher)
            }.getOrNull()
            _state.update {
                it.copy(
                    teachingContexts = cached,
                    isLoadingContexts = cached.isEmpty(),
                    isRefreshingContexts = !isCacheFresh(cachedAt),
                )
            }
            if (isCacheFresh(cachedAt)) return@launch
            runCatching { teachingContextRepository.getSelectableContexts(teacher) }
                .onSuccess { contexts ->
                    _state.update {
                        it.copy(
                            teachingContexts = contexts,
                            isLoadingContexts = false,
                            isRefreshingContexts = false,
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
                            isRefreshingContexts = false,
                            message = "No fue posible cargar los contextos académicos.",
                        )
                    }
                }
        }
    }

    fun updateDate(value: LocalDate) = _state.update { it.copy(date = value, message = null) }
    fun updateStart(value: LocalTime) = _state.update { state ->
        val entries = if (state.entries.size == 1) {
            listOf(state.entries.single().copy(startedAt = state.date.atTime(value)))
        } else {
            state.entries
        }
        state.copy(startTime = value, entries = entries, message = null)
    }

    fun selectTeachingContext(value: co.edu.unicauca.teachlog.domain.model.TeachingContext) =
        _state.update {
            it.copy(
                selectedTeachingContext = value,
                activities = emptyList(),
                message = null,
            )
        }

    fun continueToActivities() {
        val state = _state.value
        val context = state.selectedTeachingContext
        if (context == null) {
            _state.update { it.copy(message = "Selecciona un contexto académico.") }
            return
        }
        if (state.date !in context.period.startDate..context.period.endDate) {
            _state.update { it.copy(message = "La fecha debe estar dentro del periodo ${context.period.label}.") }
            return
        }
        val start = state.date.atTime(state.startTime)
        if (resolve(start) == null) return
        _state.update {
            it.copy(
                step = RetrospectiveStep.ACTIVITIES,
                entries = listOf(RetrospectiveActivityEntry(startedAt = start)),
                message = null,
            )
        }
    }

    fun backToSetup() = _state.update {
        it.copy(step = RetrospectiveStep.SETUP, entries = emptyList(), message = null)
    }

    fun openSelector() {
        if (_state.value.selectedTeachingContext == null) return
        _state.update {
            it.copy(
                isSelectorOpen = true,
                isLoadingActivities = true,
                selectedActivity = it.entries.lastOrNull()?.activity,
                search = "",
            )
        }
        loadActivities("")
    }

    fun closeSelector() = _state.update {
        it.copy(isSelectorOpen = false, selectedActivity = null)
    }

    fun updateSearch(value: String) {
        _state.update { it.copy(search = value, isLoadingActivities = true) }
        loadActivities(value)
    }

    fun selectActivity(value: ActivityDefinition) = _state.update {
        it.copy(selectedActivity = value)
    }

    fun confirmActivitySelection() = _state.update { state ->
        val selectedActivity = state.selectedActivity ?: return@update state
        state.copy(
            entries = state.entries.replaceLast { it.copy(activity = selectedActivity) },
            isSelectorOpen = false,
            selectedActivity = null,
            message = null,
        )
    }

    fun updateDuration(value: String) = _state.update { state ->
        if (value.all(Char::isDigit)) {
            state.copy(
                entries = state.entries.replaceLast { it.copy(durationMinutes = value) },
                message = null,
            )
        } else {
            state
        }
    }

    fun addActivity() {
        val state = _state.value
        val end = validateCurrentEntry(state) ?: return
        if (!state.entries.last().canAddAnotherActivity()) {
            _state.update { it.copy(message = "Se requieren al menos 2 minutos para agregar otra actividad.") }
            return
        }
        _state.update {
            it.copy(
                entries = it.entries + RetrospectiveActivityEntry(startedAt = end),
                message = null,
            )
        }
    }

    fun removeCurrentActivity() = _state.update { state ->
        if (state.entries.size > 1) {
            state.copy(entries = state.entries.dropLast(1), message = null)
        } else {
            state
        }
    }

    fun discard(onDiscarded: () -> Unit) {
        val teacher = teacherId ?: return
        val discardedDraftId = draftId
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, message = null) }
            runCatching { repository.discard(teacher, discardedDraftId) }
                .onSuccess {
                    draftId = UUID.randomUUID()
                    val now = clock.instant().atZone(zoneId)
                    _state.update {
                        it.copy(
                            date = now.toLocalDate(),
                            startTime = now.toLocalTime().minusHours(1),
                            step = RetrospectiveStep.SETUP,
                            entries = emptyList(),
                            selectedTeachingContext = null,
                            activities = emptyList(),
                            search = "",
                            isSelectorOpen = false,
                            isSaving = false,
                            message = null,
                        )
                    }
                    onDiscarded()
                }
                .onFailure {
                    _state.update {
                        it.copy(isSaving = false, message = "No fue posible descartar el registro.")
                    }
                }
        }
    }

    fun save(onSaved: () -> Unit) {
        val draft = buildDraft() ?: return
        val teacher = teacherId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSaving = true, message = null) }
            runCatching {
                repository.save(teacher, draft)
                repository.prepareSubmission(teacher, draft.id)
            }.onSuccess {
                eventSyncScheduler.schedulePendingSync(teacher)
                draftId = UUID.randomUUID()
                _state.update {
                    it.copy(
                        step = RetrospectiveStep.SETUP,
                        entries = emptyList(),
                        selectedTeachingContext = null,
                        activities = emptyList(),
                        isSaving = false,
                        message = null,
                    )
                }
                onSaved()
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        isSaving = false,
                        message = if (error is SessionTimeOverlapException) {
                            "Conflicto: ${formatConflictTime(error.conflict.startedAt)} – " +
                                "${error.conflict.endedAt?.let(::formatConflictTime) ?: "en curso"}."
                        } else {
                            "No fue posible guardar el registro."
                        },
                    )
                }
            }
        }
    }

    private fun loadActivities(search: String) {
        val contextId = _state.value.selectedTeachingContext?.id?.toString() ?: return
        val key = contextId to search
        if (activityLoadKey == key && activityLoadJob?.isActive == true) return
        activityLoadJob?.cancel()
        activityLoadKey = key
        activityLoadJob = viewModelScope.launch {
            val teacher = teacherId ?: return@launch
            val cached = runCatching {
                activityRepository.getCachedPage(
                    teacherId = teacher,
                    search = search,
                    teachingContextId = contextId,
                )
            }.getOrDefault(emptyList())
            val cachedAt = runCatching {
                activityRepository.getCacheLastUpdatedAt(teacher, contextId)
            }.getOrNull()
            val shouldRefresh = search.isNotBlank() || !isCacheFresh(cachedAt)
            if (isCurrentActivityQuery(contextId, search)) {
                _state.update {
                    it.copy(
                        activities = cached,
                        isLoadingActivities = cached.isEmpty(),
                        isRefreshingActivities = shouldRefresh,
                    )
                }
            }
            if (!shouldRefresh) return@launch
            if (search.isNotBlank()) delay(SEARCH_DEBOUNCE_MILLIS)
            runCatching {
                activityRepository.loadPage(teacher, search, teachingContextId = contextId)
            }.onSuccess { page ->
                if (isCurrentActivityQuery(contextId, search)) {
                    _state.update {
                        it.copy(
                            activities = page,
                            isLoadingActivities = false,
                            isRefreshingActivities = false,
                        )
                    }
                }
            }.onFailure {
                if (isCurrentActivityQuery(contextId, search)) {
                    _state.update {
                        it.copy(
                            isLoadingActivities = false,
                            isRefreshingActivities = false,
                            message = if (cached.isEmpty()) {
                                "No fue posible cargar las actividades."
                            } else {
                                it.message
                            },
                        )
                    }
                }
            }
        }
    }

    private fun isCurrentActivityQuery(contextId: String, search: String): Boolean =
        _state.value.selectedTeachingContext?.id?.toString() == contextId &&
            _state.value.search == search

    private fun isCacheFresh(cachedAtEpochMillis: Long?): Boolean {
        val cachedAt = cachedAtEpochMillis ?: return false
        return clock.millis() - cachedAt in 0 until CACHE_TTL_MILLIS
    }

    private fun validateCurrentEntry(state: RetrospectiveState): LocalDateTime? {
        val entry = state.entries.lastOrNull()
        if (entry == null || entry.activity == null) {
            _state.update { it.copy(message = "Selecciona una actividad.") }
            return null
        }
        val end = entry.endedAt()
        if (end == null) {
            _state.update { it.copy(message = "Indica una duración mayor que cero.") }
            return null
        }
        val context = state.selectedTeachingContext ?: return null
        if (entry.startedAt.toLocalDate() < context.period.startDate ||
            end.toLocalDate() > context.period.endDate
        ) {
            _state.update { it.copy(message = "El bloque debe estar dentro del periodo ${context.period.label}.") }
            return null
        }
        if (resolve(entry.startedAt) == null || resolve(end) == null) return null
        return end
    }

    private fun buildDraft(): RetrospectiveDraft? {
        val state = _state.value
        val context = state.selectedTeachingContext ?: return null
        if (validateCurrentEntry(state) == null) return null
        val periods = state.entries.map { entry ->
            val activity = entry.activity ?: return null
            val end = entry.endedAt() ?: return null
            DraftActivityPeriod(
                id = entry.id,
                activity = ActivityReference(activity.id, activity.name),
                startedAt = resolve(entry.startedAt) ?: return null,
                endedAt = resolve(end) ?: return null,
            )
        }
        return RetrospectiveDraft(
            id = draftId,
            teachingContextId = context.id,
            zoneId = zoneId.id,
            startedAt = periods.first().startedAt,
            endedAt = periods.last().endedAt,
            periods = periods,
        )
    }

    private fun resolve(value: LocalDateTime): java.time.Instant? =
        when (val resolution = resolveLocalDateTime(value, zoneId)) {
            is LocalDateTimeResolution.Unique -> resolution.instant
            is LocalDateTimeResolution.Ambiguous -> resolution.instants.first()
            LocalDateTimeResolution.Nonexistent -> null.also {
                _state.update {
                    it.copy(message = "La hora seleccionada no existe en esta zona horaria.")
                }
            }
        }

    private companion object {
        const val CACHE_TTL_MILLIS = 5 * 60 * 1000L
        const val SEARCH_DEBOUNCE_MILLIS = 300L
    }
}

private val conflictDateTimeFormatter =
    DateTimeFormatter.ofPattern("dd/MM/yyyy hh:mm a", Locale.US)

private fun formatConflictTime(instant: java.time.Instant): String =
    conflictDateTimeFormatter.format(instant.atZone(java.time.ZoneId.systemDefault()))

private fun List<RetrospectiveActivityEntry>.replaceLast(
    transform: (RetrospectiveActivityEntry) -> RetrospectiveActivityEntry,
): List<RetrospectiveActivityEntry> =
    if (isEmpty()) this else dropLast(1) + transform(last())
