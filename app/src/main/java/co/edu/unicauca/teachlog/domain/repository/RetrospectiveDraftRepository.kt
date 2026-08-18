package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.RetrospectiveDraft
import java.util.UUID

interface RetrospectiveDraftRepository {
    suspend fun save(teacherId: String, draft: RetrospectiveDraft)
    suspend fun get(teacherId: String, draftId: UUID): RetrospectiveDraft?
}
