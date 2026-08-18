package co.edu.unicauca.teachlog.presentation.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.EventSyncState
import co.edu.unicauca.teachlog.domain.repository.ActivityDefinitionRepository
import co.edu.unicauca.teachlog.domain.repository.ActivitySessionRepository
import co.edu.unicauca.teachlog.domain.repository.ActiveSessionRecoveryRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncRepository
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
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
    private val observeEventSyncStates: (String) -> Flow<List<String>>,
    private val teacherIdProvider: suspend () -> String?,
    private val clock: Clock = Clock.systemUTC(),
) : ViewModel() {
    private val _state = MutableStateFlow(HomeState(nowEpochMillis = clock.millis()))
    val state: StateFlow<HomeState> = _state

    private var teacherId: String? = null
    private var searchJob: Job? = null
    private var syncStateJob: Job? = null

    init {
        viewModelScope.launch {
            while (true) {
                _state.update { it.copy(nowEpochMillis = clock.millis()) }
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
            _state.update { it.copy(isInitializing = false) }
            runCatching {
                activeSessionRecoveryRepository.canStartNewSession(currentTeacherId)
            }.onFailure {
                _state.update {
                    it.copy(message = "No fue posible verificar la sesión activa del servidor.")
                }
            }
            sessionRepository.observeActiveSession(currentTeacherId).collect { session ->
                _state.update { it.copy(activeSession = session) }
                syncStateJob?.cancel()
                if (session != null) observeSyncState(session.id.toString())
            }
        }
    }

    fun openActivitySelector() {
        if (_state.value.activeSession != null || teacherId == null) return
        val currentTeacherId = teacherId ?: return
        viewModelScope.launch {
            _state.update { it.copy(isCheckingActiveSession = true, message = null) }
            runCatching {
                activeSessionRecoveryRepository.canStartNewSession(currentTeacherId)
            }.onSuccess { canStart ->
                _state.update { it.copy(isCheckingActiveSession = false) }
                if (canStart) openSelector(SelectorPurpose.START_SESSION)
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
        }
    }

    fun pauseSession() = applyToActiveSession { teacher, sessionId, now ->
        sessionRepository.pauseSession(teacher, sessionId, now)
    }

    fun resumeSameActivity() = resumeSession(activity = null)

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

    private fun startSession() {
        val currentTeacherId = teacherId ?: return
        val selected = _state.value.selectedActivity ?: return
        if (_state.value.isStartingSession) return
        viewModelScope.launch {
            _state.update { it.copy(isStartingSession = true, message = null) }
            runCatching {
                check(activeSessionRecoveryRepository.canStartNewSession(currentTeacherId)) {
                    "An active server session exists"
                }
                val now = clock.instant()
                sessionRepository.startLiveSession(
                    currentTeacherId,
                    ActivityReference(selected.id, selected.name),
                    now,
                )
                activityRepository.markUsed(currentTeacherId, selected.id.toString(), now)
            }.onSuccess {
                eventSyncScheduler.schedulePendingSync(currentTeacherId)
                _state.update {
                    it.copy(
                        isStartingSession = false,
                        isSelectorOpen = false,
                        selectedActivity = null,
                    )
                }
            }.onFailure { showActionError("No fue posible iniciar la sesión.") }
        }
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
                activityRepository.markUsed(teacher, activity.id.toString(), now)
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
            val recent = activityRepository.getRecent(currentTeacherId)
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
                activityRepository.loadPage(currentTeacherId, _state.value.search, offset)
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

    private companion object {
        const val SEARCH_DEBOUNCE_MILLIS = 300L
        const val TIMER_TICK_MILLIS = 1_000L
        const val PAGE_SIZE = 20
    }
}
