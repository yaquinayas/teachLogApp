package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.DraftValidationError
import co.edu.unicauca.teachlog.domain.model.SessionEditDraft
import java.util.UUID

data class PreparedEditBatch(
    val batchId: UUID,
    val eventCount: Int,
)

class InvalidSessionEditDraftException(
    val errors: Set<DraftValidationError>,
) : IllegalStateException("Session edit draft is not valid for submission")

interface SessionEditDraftRepository {
    suspend fun saveDraft(teacherId: String, draft: SessionEditDraft)
    suspend fun getDraft(teacherId: String, sessionId: UUID): SessionEditDraft?
    suspend fun discardDraft(teacherId: String, sessionId: UUID)
    suspend fun prepareSubmission(teacherId: String, sessionId: UUID): PreparedEditBatch?
}
