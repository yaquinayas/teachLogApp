package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.ActivitySession
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow

interface ActivitySessionRepository {
    fun observeActiveSession(teacherId: String): Flow<ActivitySession?>
    fun observePendingClassificationSessions(teacherId: String): Flow<List<ActivitySession>>

    suspend fun startLiveSession(
        teacherId: String,
        teachingContextId: UUID,
        activity: ActivityReference,
        startedAt: Instant,
    ): ActivitySession

    suspend fun pauseSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
    ): ActivitySession

    suspend fun resumeSession(
        teacherId: String,
        sessionId: UUID,
        activity: ActivityReference?,
        occurredAt: Instant,
    ): ActivitySession

    suspend fun completeSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
    ): ActivitySession

    suspend fun cancelSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
        reason: String?,
    ): ActivitySession

    suspend fun discardActiveSession(
        teacherId: String,
        sessionId: UUID,
        occurredAt: Instant,
    ): SessionDiscardResult
}

enum class SessionDiscardResult { DELETED_LOCAL, CANCELLATION_PENDING }
