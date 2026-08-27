package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivitySuggestion
import java.util.UUID

class ActivitySuggestionConflictException : IllegalStateException(
    "Activity suggestion conflicts with an existing resource"
)

interface ActivitySuggestionRepository {
    suspend fun create(
        teachingContextId: UUID,
        categoryId: UUID,
        name: String,
        description: String?,
    ): ActivitySuggestion
    suspend fun loadPage(offset: Int): List<ActivitySuggestion>
    suspend fun update(id: UUID, name: String, description: String?): ActivitySuggestion
    suspend fun delete(id: UUID)
}
