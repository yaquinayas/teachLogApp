package co.edu.unicauca.teachlog.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.EventSyncState
import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import co.edu.unicauca.teachlog.domain.repository.ActivityDefinitionRepository
import co.edu.unicauca.teachlog.domain.repository.ActivitySessionRepository
import co.edu.unicauca.teachlog.domain.repository.ActiveSessionRecoveryRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.SessionEditDraftRepository
import co.edu.unicauca.teachlog.domain.repository.SessionDiscardResult
import co.edu.unicauca.teachlog.domain.repository.TeachingContextRepository
import java.time.Clock
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeViewModel(
    private val activityRepository: ActivityDefinitionRepository,
    private val sessionRepository: ActivitySessionRepository,
    private val activeSessionRecoveryRepository: ActiveSessionRecoveryRepository,
    private val eventSyncRepository: EventSyncRepository,
    private val eventSyncScheduler: EventSyncScheduler,
    private val sessionEditDraftRepository: SessionEditDraftRepository,
    private val teachingContextRepository: TeachingContextRepository,
    private val observeEventSyncStates: (String) -> Flow<List<String>>,
    private val teacherIdProvider: suspend () -> String?,
    private val onboardingStatusProvider: suspend () -> OnboardingStatus,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    private val _state = MutableStateFlow(HomeState(nowEpochMillis = clock.millis()))
    val state: StateFlow<HomeState> = _state

    private var teacherId: String? = null
    private var searchJob: Job? = null
    private var syncStateJob: Job? = null
    private var contextLoadJob: Job? = null

    init {
        viewModelScope.launch {
            while (true) {
                _state.update { state ->
                    val now = clock.instant()
                    val active = state.activeSession
                    state.copy(
                        nowEpochMillis = now.toEpochMilli(),
                        isRecoveryRequired = active != null &&
                            state.acknowledgedRecoverySessionId != active.id &&
                            requiresSessionRecovery(active, now),
                    )
                }
                delay(TIMER_TICK_MILLIS)
            }
        }
        viewModelScope.launch {
            teacherId = teacherIdProvider()
            val currentTeacherId = teacherId
            if (currentTeacherId == null) {
                _state.update {
                    it.copy(isInitializing = false, message = "No fue posible identificar al usuario.")
                }
                return@launch
            }
            eventSyncScheduler.schedulePeriodicSync(currentTeacherId)
            eventSyncScheduler.schedulePendingSync(currentTeacherId)
            viewModelScope.launch {
                sessionRepository.observePendingClassificationSessions(currentTeacherId)
                    .collect { sessions ->
                        _state.update { it.copy(pendingClassificationSessions = sessions) }
                    }
            }
            runCatching { onboardingStatusProvider() }.onSuccess { status ->
                _state.update { it.copy(isOnboardingPending = status == OnboardingStatus.PENDING) }
            }
            _state.update { it.copy(isInitializing = false) }
            runCatching {
                activeSessionRecoveryRepository.canStartNewSession(currentTeacherId)
            }.onFailure {
                _state.update {
                    it.copy(message = "No fue posible verificar la sesión activa del servidor.")
                }
            }
            sessionRepository.observeActiveSession(currentTeacherId).collect { session ->
                _state.update { state ->
                    val acknowledged = state.acknowledgedRecoverySessionId
                        ?.takeIf { session?.id == it }
                    state.copy(
                        activeSession = session,
                        acknowledgedRecoverySessionId = acknowledged,
                        isRecoveryRequired = session != null && acknowledged != session.id &&
                            requiresSessionRecovery(session, clock.instant()),
                    )
                }
                syncStateJob?.cancel()
                if (session != null) observeSyncState(session.id.toString())
            }
        }
    }

    fun openActivitySelector() {
        if (_state.value.activeSession != null || teacherId == null || contextLoadJob?.isActive == true) return
        val currentTeacherId = teacherId ?: return
        contextLoadJob = viewModelScope.launch {
            _state.update { it.copy(isCheckingActiveSession = true, message = null) }
            runCatching {
                activeSessionRecoveryRepository.canStartNewSession(currentTeacherId)
            }.onSuccess { canStart ->
                _state.update { it.copy(isCheckingActiveSession = false) }
                if (canStart) loadTeachingContexts(currentTeacherId)
            }.onFailure {
                _state.update {
                    it.copy(
                        isCheckingActiveSession = false,
                        message = "No fue posible verificar la sesión activa del servidor.",
                    )
                }
            }
        }
    }

    fun selectTeachingContext(context: co.edu.unicauca.teachlog.domain.model.TeachingContext) {
        contextLoadJob?.cancel()
        _state.update {
            it.copy(
                isContextSelectorOpen = false,
                selectedTeachingContext = context,
                isLoadingContexts = false,
                isRefreshingContexts = false,
            )
        }
        openSelector(SelectorPurpose.START_SESSION)
    }

    fun closeTeachingContextSelector() {
        contextLoadJob?.cancel()
        _state.update {
            it.copy(
                isContextSelectorOpen = false,
                isLoadingContexts = false,
                isRefreshingContexts = false,
            )
        }
    }

    fun openActivitySelectorForResume() {
        if (_state.value.activeSession == null || teacherId == null) return
        openSelector(SelectorPurpose.RESUME_WITH_ANOTHER_ACTIVITY)
    }

    fun closeActivitySelector() {
        searchJob?.cancel()
        _state.update { it.copy(isSelectorOpen = false, selectedActivity = null) }
    }

    fun updateSearch(value: String) {
        _state.update { it.copy(search = value) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(SEARCH_DEBOUNCE_MILLIS)
            loadActivities(reset = true)
        }
    }

    fun selectActivity(activity: ActivityDefinition) {
        if (activity.isActive) _state.update { it.copy(selectedActivity = activity) }
    }

    fun loadMore() {
        if (_state.value.canLoadMore && !_state.value.isLoadingMore) loadActivities(reset = false)
    }

    fun confirmActivitySelection() {
        when (_state.value.selectorPurpose) {
            SelectorPurpose.START_SESSION -> startSession()
            SelectorPurpose.RESUME_WITH_ANOTHER_ACTIVITY -> resumeSession(_state.value.selectedActivity)
            SelectorPurpose.ASSIGN_EDITOR_PERIOD -> assignSelectedActivityToPeriod()
        }
    }

    fun pauseSession() = applyToActiveSession { teacher, sessionId, now ->
        sessionRepository.pauseSession(teacher, sessionId, now)
    }

    fun resumeSameActivity() = resumeSession(activity = null)

    fun continueRecoveredSession() {
        val session = _state.value.activeSession ?: return
        if (session.state == co.edu.unicauca.teachlog.domain.model.SessionState.PAUSED) {
            val teacher = teacherId ?: return
            viewModelScope.launch {
                _state.update { it.copy(isApplyingSessionAction = true, message = null) }
                runCatching {
                    sessionRepository.resumeSession(teacher, session.id, null, clock.instant())
                }.onSuccess {
                    eventSyncScheduler.schedulePendingSync(teacher)
                    _state.update {
                        it.copy(
                            acknowledgedRecoverySessionId = session.id,
                            isRecoveryRequired = false,
                            isApplyingSessionAction = false,
                        )
                    }
                }.onFailure { showActionError("No fue posible continuar la sesión.") }
            }
        } else {
            _state.update {
                it.copy(
                    acknowledgedRecoverySessionId = session.id,
                    isRecoveryRequired = false,
                )
            }
        }
    }

    fun completeRecoveredSession(endedAt: java.time.Instant) {
        val teacher = teacherId ?: return
        val session = _state.value.activeSession ?: return
        viewModelScope.launch {
            _state.update { it.copy(isApplyingSessionAction = true, message = null) }
            runCatching { sessionRepository.completeSession(teacher, session.id, endedAt) }
                .onSuccess { completed ->
                    eventSyncScheduler.schedulePendingSync(teacher)
                    _state.update {
                        it.copy(
                            completedSession = completed,
                            isRecoveryRequired = false,
                            acknowledgedRecoverySessionId = null,
                            isApplyingSessionAction = false,
                        )
                    }
                    openEditor()
                }
                .onFailure { showActionError("La hora de finalización no es válida.") }
        }
    }

    fun discardRecoveredSession() {
        val teacher = teacherId ?: return
        val session = _state.value.activeSession ?: return
        viewModelScope.launch {
            _state.update { it.copy(isApplyingSessionAction = true, message = null) }
            runCatching {
                sessionRepository.discardActiveSession(teacher, session.id, clock.instant())
            }.onSuccess { result ->
                if (result == SessionDiscardResult.CANCELLATION_PENDING) {
                    eventSyncScheduler.schedulePendingSync(teacher)
                }
                _state.update {
                    it.copy(
                        isApplyingSessionAction = false,
                        isRecoveryRequired = false,
                        acknowledgedRecoverySessionId = null,
                        message = if (result == SessionDiscardResult.CANCELLATION_PENDING) {
                            "Cancelación pendiente de sincronizar."
                        } else null,
                    )
                }
            }.onFailure { showActionError("No fue posible descartar la sesión.") }
        }
    }

    fun completeSession() = applyToActiveSession { teacher, sessionId, now ->
        val completed = sessionRepository.completeSession(teacher, sessionId, now)
        _state.update { it.copy(completedSession = completed) }
        runCatching { eventSyncRepository.syncNextBatch(teacher) }
            .onSuccess { result ->
                _state.update {
                    it.copy(
                        syncDisplayState = when {
                            result.errorCount > 0 -> SyncDisplayState.ERROR
                            result.pendingCount > 0 -> SyncDisplayState.PENDING
                            else -> SyncDisplayState.SYNCED
                        }
                    )
                }
            }
            .onFailure {
                _state.update {
                    it.copy(
                        syncDisplayState = SyncDisplayState.PENDING,
                        message = "Sin conexión. El registro se guardará en este dispositivo.",
                    )
                }
            }
        completed
    }

    fun closeSummary() {
        _state.update { it.copy(completedSession = null, message = null) }
    }

    fun openEditor() {
        val teacher = teacherId ?: return
        val session = _state.value.completedSession ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSavingEditor = true, message = null) }
            runCatching {
                sessionEditDraftRepository.getDraft(teacher, session.id)
                    ?: SessionEditDraft.from(session).also { draft ->
                        sessionEditDraftRepository.saveDraft(teacher, draft)
                    }
            }.onSuccess { draft ->
                _state.update {
                    it.copy(
                        isEditorOpen = true,
                        editDraft = draft,
                        editorErrors = draft.validateForSubmission(),
                        isSavingEditor = false,
                    )
                }
            }.onFailure { showEditorError("No fue posible abrir la distribución.") }
        }
    }

    fun openPendingSession(sessionId: java.util.UUID) {
        val session = _state.value.pendingClassificationSessions
            .singleOrNull { it.id == sessionId } ?: return
        _state.update { it.copy(completedSession = session, message = null) }
        openEditor()
    }

    fun closeEditor() {
        persistCurrentDraft(closeAfterSave = true)
    }

    fun discardEditorChanges() {
        val teacher = teacherId ?: return
        val draft = _state.value.editDraft ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSavingEditor = true, message = null) }
            runCatching { sessionEditDraftRepository.discardDraft(teacher, draft.sessionId) }
                .onSuccess {
                    _state.update {
                        it.copy(
                            isEditorOpen = false,
                            editDraft = null,
                            editorErrors = emptySet(),
                            isSavingEditor = false,
                            isSelectorOpen = false,
                            editingPeriodId = null,
                        )
                    }
                }
                .onFailure { showEditorError("No fue posible descartar los cambios.") }
        }
    }

    fun selectPeriodActivity(periodId: java.util.UUID) {
        _state.update { it.copy(editingPeriodId = periodId) }
        openSelector(SelectorPurpose.ASSIGN_EDITOR_PERIOD)
    }

    fun splitPeriod(periodId: java.util.UUID) {
        val draft = _state.value.editDraft ?: return
        val period = draft.periods.singleOrNull { it.id == periodId } ?: return
        val durationSeconds = java.time.Duration.between(period.startedAt, period.endedAt).seconds
        if (durationSeconds < 2) return
        val updated = draft.splitPeriod(
            periodId = periodId,
            splitAt = period.startedAt.plusSeconds(durationSeconds / 2),
        )
        updateDraft(updated)
    }

    fun updatePeriodTime(
        periodId: java.util.UUID,
        startedAt: java.time.Instant,
        endedAt: java.time.Instant,
    ) {
        val draft = _state.value.editDraft ?: return
        updateDraft(draft.updatePeriod(periodId, startedAt, endedAt))
    }

    fun updateSessionTime(startedAt: java.time.Instant, endedAt: java.time.Instant) {
        val draft = _state.value.editDraft ?: return
        updateDraft(draft.updateSessionRange(startedAt, endedAt))
    }

    fun submitEditor() {
        val teacher = teacherId ?: return
        val draft = _state.value.editDraft ?: return
        val errors = draft.validateForSubmission()
        if (errors.isNotEmpty()) {
            _state.update { it.copy(editorErrors = errors) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(isSavingEditor = true, message = null) }
            runCatching {
                sessionEditDraftRepository.saveDraft(teacher, draft)
                sessionEditDraftRepository.prepareSubmission(teacher, draft.sessionId)
            }.onSuccess {
                eventSyncScheduler.schedulePendingSync(teacher)
                _state.update {
                    it.copy(
                        isEditorOpen = false,
                        editDraft = null,
                        isSavingEditor = false,
                        syncDisplayState = SyncDisplayState.PENDING,
                        message = "Pendiente de sincronizar",
                    )
                }
            }.onFailure { showEditorError("No fue posible guardar los cambios.") }
        }
    }

    private fun startSession() {
        val currentTeacherId = teacherId ?: return
        val context = _state.value.selectedTeachingContext ?: return
        val selected = _state.value.selectedActivity ?: return
        if (_state.value.isStartingSession) return
        viewModelScope.launch {
            _state.update { it.copy(isStartingSession = true, message = null) }
            val now = clock.instant()
            if (!context.contains(now, clock.zone)) {
                showActionError("El contexto académico no corresponde a la fecha actual.")
                return@launch
            }
            runCatching {
                check(activeSessionRecoveryRepository.canStartNewSession(currentTeacherId)) {
                    "An active server session exists"
                }
                sessionRepository.startLiveSession(
                    currentTeacherId,
                    context.id,
                    ActivityReference(selected.id, selected.name),
                    now,
                )
                activityRepository.markUsed(
                    currentTeacherId,
                    selected.id.toString(),
                    now,
                    context.id.toString(),
                )
            }.onSuccess {
                eventSyncScheduler.schedulePendingSync(currentTeacherId)
                _state.update {
                    it.copy(
                        isStartingSession = false,
                        isSelectorOpen = false,
                        selectedActivity = null,
                        selectedTeachingContext = null,
                    )
                }
            }.onFailure { showActionError("No fue posible iniciar la sesión.") }
        }
    }

    private suspend fun loadTeachingContexts(currentTeacherId: String) {
        val cached = runCatching {
            teachingContextRepository.getCachedSelectableContexts(currentTeacherId)
        }.getOrDefault(emptyList())
        val cachedAt = runCatching {
            teachingContextRepository.getCacheLastUpdatedAt(currentTeacherId)
        }.getOrNull()
        val cacheIsFresh = isContextCacheFresh(cachedAt)
        _state.update {
            it.copy(
                teachingContexts = cached,
                isContextSelectorOpen = cached.isNotEmpty(),
                isLoadingContexts = cached.isEmpty(),
                isRefreshingContexts = !cacheIsFresh,
                message = null,
            )
        }
        if (cacheIsFresh) return

        runCatching {
            teachingContextRepository.getSelectableContexts(currentTeacherId)
        }.onSuccess { contexts ->
            _state.update {
                it.copy(
                    teachingContexts = contexts,
                    isContextSelectorOpen = it.isContextSelectorOpen ||
                        (cached.isEmpty() && contexts.isNotEmpty()),
                    isLoadingContexts = false,
                    isRefreshingContexts = false,
                    message = if (contexts.isEmpty()) {
                        "No tienes contextos académicos vigentes disponibles."
                    } else null,
                )
            }
        }.onFailure {
            _state.update {
                it.copy(
                    isLoadingContexts = false,
                    isRefreshingContexts = false,
                    message = if (cached.isEmpty()) {
                        "No fue posible cargar los contextos académicos."
                    } else null,
                )
            }
        }
    }

    private fun isContextCacheFresh(cachedAtEpochMillis: Long?): Boolean {
        val cachedAt = cachedAtEpochMillis ?: return false
        return clock.millis() - cachedAt in 0 until CONTEXT_CACHE_TTL_MILLIS
    }

    private fun assignSelectedActivityToPeriod() {
        val selected = _state.value.selectedActivity ?: return
        val periodId = _state.value.editingPeriodId ?: return
        val draft = _state.value.editDraft ?: return
        val updated = draft.assignActivity(periodId, ActivityReference(selected.id, selected.name))
        _state.update {
            it.copy(
                editDraft = updated,
                editorErrors = updated.validateForSubmission(),
                isSelectorOpen = false,
                selectedActivity = null,
                editingPeriodId = null,
            )
        }
        persistCurrentDraft(closeAfterSave = false)
    }

    private fun updateDraft(draft: SessionEditDraft) {
        _state.update {
            it.copy(editDraft = draft, editorErrors = draft.validateForSubmission())
        }
        persistCurrentDraft(closeAfterSave = false)
    }

    private fun persistCurrentDraft(closeAfterSave: Boolean) {
        val teacher = teacherId ?: return
        val draft = _state.value.editDraft ?: return
        viewModelScope.launch {
            _state.update { it.copy(isSavingEditor = true, message = null) }
            runCatching { sessionEditDraftRepository.saveDraft(teacher, draft) }
                .onSuccess {
                    _state.update {
                        it.copy(
                            isEditorOpen = if (closeAfterSave) false else it.isEditorOpen,
                            editDraft = if (closeAfterSave) null else it.editDraft,
                            isSavingEditor = false,
                        )
                    }
                }
                .onFailure { showEditorError("No fue posible conservar el borrador.") }
        }
    }

    private fun showEditorError(message: String) {
        _state.update { it.copy(isSavingEditor = false, message = message) }
    }

    private fun resumeSession(activity: ActivityDefinition?) =
        applyToActiveSession { teacher, sessionId, now ->
            val resumed = sessionRepository.resumeSession(
                teacher,
                sessionId,
                activity?.let { ActivityReference(it.id, it.name) },
                now,
            )
            if (activity != null) {
                activityRepository.markUsed(
                    teacher,
                    activity.id.toString(),
                    now,
                    _state.value.activeSession?.teachingContextId?.toString(),
                )
            }
            _state.update { it.copy(isSelectorOpen = false, selectedActivity = null) }
            resumed
        }

    private fun applyToActiveSession(
        action: suspend (String, java.util.UUID, java.time.Instant) -> Any,
    ) {
        val teacher = teacherId ?: return
        val session = _state.value.activeSession ?: return
        if (_state.value.isApplyingSessionAction) return
        viewModelScope.launch {
            _state.update { it.copy(isApplyingSessionAction = true, message = null) }
            runCatching { action(teacher, session.id, clock.instant()) }
                .onSuccess {
                    eventSyncScheduler.schedulePendingSync(teacher)
                    _state.update { it.copy(isApplyingSessionAction = false) }
                }
                .onFailure { showActionError("No fue posible actualizar la sesión.") }
        }
    }

    private fun showActionError(message: String) {
        _state.update {
            it.copy(isStartingSession = false, isApplyingSessionAction = false, message = message)
        }
    }

    private fun openSelector(purpose: SelectorPurpose) {
        val contextId = contextIdFor(purpose)
        if (contextId == null) {
            _state.update { it.copy(message = "La sesión no tiene un contexto académico disponible.") }
            return
        }
        _state.update {
            it.copy(
                isSelectorOpen = true,
                selectorPurpose = purpose,
                selectedActivity = null,
                search = "",
                message = null,
            )
        }
        loadActivities(reset = true)
        viewModelScope.launch {
            val currentTeacherId = teacherId ?: return@launch
            val recent = activityRepository.getRecent(currentTeacherId, contextId)
            _state.update { it.copy(recentActivities = recent) }
        }
    }

    private fun observeSyncState(sessionId: String) {
        syncStateJob = viewModelScope.launch {
            observeEventSyncStates(sessionId).collect { states ->
                _state.update {
                    it.copy(
                        syncDisplayState = when {
                            states.any { state -> state == EventSyncState.ERROR.name } -> SyncDisplayState.ERROR
                            states.isNotEmpty() && states.all { state -> state == EventSyncState.SYNCED.name } -> SyncDisplayState.SYNCED
                            states.isNotEmpty() -> SyncDisplayState.PENDING
                            else -> null
                        }
                    )
                }
            }
        }
    }

    private fun loadActivities(reset: Boolean) {
        val currentTeacherId = teacherId ?: return
        val current = _state.value
        if (current.isLoadingActivities || current.isLoadingMore) return
        val offset = if (reset) 0 else current.activities.size
        viewModelScope.launch {
            _state.update {
                if (reset) it.copy(isLoadingActivities = true, message = null)
                else it.copy(isLoadingMore = true, message = null)
            }
            runCatching {
                activityRepository.loadPage(
                    currentTeacherId,
                    _state.value.search,
                    offset,
                    contextIdFor(_state.value.selectorPurpose),
                )
            }.onSuccess { page ->
                _state.update {
                    it.copy(
                        activities = if (reset) page else (it.activities + page).distinctBy { item -> item.id },
                        isLoadingActivities = false,
                        isLoadingMore = false,
                        canLoadMore = page.size == PAGE_SIZE,
                    )
                }
            }.onFailure {
                _state.update {
                    it.copy(
                        isLoadingActivities = false,
                        isLoadingMore = false,
                        message = "No fue posible cargar las actividades.",
                    )
                }
            }
        }
    }

    private fun contextIdFor(purpose: SelectorPurpose): String? = when (purpose) {
        SelectorPurpose.START_SESSION -> _state.value.selectedTeachingContext?.id?.toString()
        SelectorPurpose.RESUME_WITH_ANOTHER_ACTIVITY ->
            _state.value.activeSession?.teachingContextId?.toString()
        SelectorPurpose.ASSIGN_EDITOR_PERIOD -> {
            val sessionId = _state.value.editDraft?.sessionId
            sequenceOf(_state.value.completedSession, _state.value.activeSession)
                .filterNotNull()
                .plus(_state.value.pendingClassificationSessions.asSequence())
                .firstOrNull { it.id == sessionId }
                ?.teachingContextId
                ?.toString()
        }
    }

    private companion object {
        const val CONTEXT_CACHE_TTL_MILLIS = 5 * 60 * 1000L
        const val SEARCH_DEBOUNCE_MILLIS = 300L
        const val TIMER_TICK_MILLIS = 1_000L
        const val PAGE_SIZE = 20
    }
}
