package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import java.util.UUID

data class PreparedRetrospectiveBatch(
    val batchId: UUID,
    val eventCount: Int,
)

data class ConflictingSession(
    val sessionId: UUID,
    val startedAt: java.time.Instant,
    val endedAt: java.time.Instant?,
)

class SessionTimeOverlapException(
    val conflict: ConflictingSession,
) : IllegalStateException("Retrospective session overlaps an existing session")

interface RetrospectiveDraftRepository {
    suspend fun save(teacherId: String, draft: RetrospectiveDraft)
    suspend fun get(teacherId: String, draftId: UUID): RetrospectiveDraft?
    suspend fun discard(teacherId: String, draftId: UUID)
    suspend fun prepareSubmission(
        teacherId: String,
        draftId: UUID,
    ): PreparedRetrospectiveBatch
}
