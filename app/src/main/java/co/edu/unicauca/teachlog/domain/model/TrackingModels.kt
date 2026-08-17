package co.edu.unicauca.teachlog.domain.model

import java.time.Instant
import java.util.UUID

enum class CaptureMode { LIVE, RETROSPECTIVE }

enum class SessionState { STARTED, PAUSED, COMPLETED, CANCELLED }

enum class EventSyncState { PENDING, SYNCING, SYNCED, ERROR }

enum class SessionSyncState { PENDING, SYNCING, SYNCED, ERROR }

enum class ClassificationState { UNCLASSIFIED, PARTIALLY_CLASSIFIED, CLASSIFIED }

data class ActivityDefinition(
    val id: UUID,
    val code: String,
    val name: String,
    val description: String?,
    val isActive: Boolean,
)

data class ActivityReference(
    val id: UUID,
    val name: String?,
)

data class ActivitySegment(
    val id: UUID,
    val sessionId: UUID,
    val activity: ActivityReference,
    val startedAt: Instant,
    val endedAt: Instant?,
)

data class SessionPause(
    val startedAt: Instant,
    val endedAt: Instant?,
)

data class ActivitySession(
    val id: UUID,
    val captureMode: CaptureMode,
    val state: SessionState,
    val startedAt: Instant,
    val endedAt: Instant?,
    val segments: List<ActivitySegment>,
    val pauses: List<SessionPause>,
    val version: Long?,
)

sealed interface ActivityEvent {
    data class SessionStarted(val captureMode: CaptureMode) : ActivityEvent
    data class ActivityStarted(
        val segmentId: UUID,
        val activityDefinitionId: UUID,
    ) : ActivityEvent
    data object SessionPaused : ActivityEvent
    data class SessionResumed(
        val segmentId: UUID,
        val activityDefinitionId: UUID?,
    ) : ActivityEvent
    data object SessionCompleted : ActivityEvent
    data class ActivityEdited(
        val segmentId: UUID,
        val activityDefinitionId: UUID,
        val startedAt: Instant,
        val endedAt: Instant,
    ) : ActivityEvent
    data class ActivityDeleted(val segmentId: UUID) : ActivityEvent
    data class SessionEdited(
        val startedAt: Instant,
        val endedAt: Instant,
    ) : ActivityEvent
    data class SessionCancelled(val reason: String?) : ActivityEvent
}

data class PendingEvent(
    val id: UUID,
    val sessionId: UUID,
    val deviceId: String,
    val sequenceNumber: Long,
    val occurredAt: Instant,
    val payload: ActivityEvent,
    val syncState: EventSyncState,
    val attemptCount: Int,
    val lastAttemptAt: Instant?,
    val lastError: String?,
)
