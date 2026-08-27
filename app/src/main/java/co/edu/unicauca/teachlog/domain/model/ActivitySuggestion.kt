package co.edu.unicauca.teachlog.domain.model

import java.time.Instant
import java.util.UUID

enum class ActivitySuggestionStatus { PENDING, APPROVED, REJECTED, CANCELLED }

data class ActivitySuggestion(
    val id: UUID,
    val teacherId: UUID,
    val teachingContextId: UUID,
    val category: ActivityTaxonomyReference,
    val model: ActivityTaxonomyReference,
    val proposedName: String,
    val proposedDescription: String?,
    val status: ActivitySuggestionStatus,
    val reviewComment: String?,
    val createdActivityDefinitionId: UUID?,
    val createdAt: Instant,
    val updatedAt: Instant,
)
