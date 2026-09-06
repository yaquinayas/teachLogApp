package co.edu.unicauca.teachlog.presentation.home

import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import java.util.UUID
import java.time.Duration
import java.time.Instant

enum class SelectorPurpose { START_SESSION, RESUME_WITH_ANOTHER_ACTIVITY, ASSIGN_EDITOR_PERIOD }

enum class SyncDisplayState { PENDING, SYNCED, ERROR }

data class HomeState(
    val isInitializing: Boolean = true,
    val isCheckingActiveSession: Boolean = false,
    val activeSession: ActivitySession? = null,
    val pendingClassificationSessions: List<ActivitySession> = emptyList(),
    val isOnboardingPending: Boolean = false,
    val completedSession: ActivitySession? = null,
    val isEditorOpen: Boolean = false,
    val editDraft: SessionEditDraft? = null,
    val editorErrors: Set<DraftValidationError> = emptySet(),
    val editingPeriodId: UUID? = null,
    val isSavingEditor: Boolean = false,
    val nowEpochMillis: Long = 0,
    val syncDisplayState: SyncDisplayState? = null,
    val isSelectorOpen: Boolean = false,
    val isContextSelectorOpen: Boolean = false,
    val teachingContexts: List<TeachingContext> = emptyList(),
    val selectedTeachingContext: TeachingContext? = null,
    val isLoadingContexts: Boolean = false,
    val isRefreshingContexts: Boolean = false,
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
    val isRecoveryRequired: Boolean = false,
    val acknowledgedRecoverySessionId: UUID? = null,
    val message: String? = null,
)

fun requiresSessionRecovery(
    session: ActivitySession,
    now: Instant,
    thresholdHours: Long = SESSION_RECOVERY_THRESHOLD_HOURS,
): Boolean = Duration.between(session.startedAt, now) >= Duration.ofHours(thresholdHours)

const val SESSION_RECOVERY_THRESHOLD_HOURS = 4L
