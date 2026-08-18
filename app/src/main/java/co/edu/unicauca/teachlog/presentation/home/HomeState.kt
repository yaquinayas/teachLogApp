package co.edu.unicauca.teachlog.presentation.home

import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivitySession

enum class SelectorPurpose { START_SESSION, RESUME_WITH_ANOTHER_ACTIVITY }

enum class SyncDisplayState { PENDING, SYNCED, ERROR }

data class HomeState(
    val isInitializing: Boolean = true,
    val isCheckingActiveSession: Boolean = false,
    val activeSession: ActivitySession? = null,
    val completedSession: ActivitySession? = null,
    val nowEpochMillis: Long = 0,
    val syncDisplayState: SyncDisplayState? = null,
    val isSelectorOpen: Boolean = false,
    val selectorPurpose: SelectorPurpose = SelectorPurpose.START_SESSION,
    val search: String = "",
    val activities: List<ActivityDefinition> = emptyList(),
    val recentActivities: List<ActivityDefinition> = emptyList(),
    val selectedActivity: ActivityDefinition? = null,
    val isLoadingActivities: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = false,
    val isStartingSession: Boolean = false,
    val isApplyingSessionAction: Boolean = false,
    val message: String? = null,
)
