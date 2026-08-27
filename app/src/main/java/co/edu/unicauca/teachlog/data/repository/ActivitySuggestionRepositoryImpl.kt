package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.remote.api.ActivitySuggestionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionUpdateRequestDto
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestion
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestionStatus
import co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference
import co.edu.unicauca.teachlog.domain.repository.ActivitySuggestionConflictException
import co.edu.unicauca.teachlog.domain.repository.ActivitySuggestionRepository
import java.time.Instant
import java.util.UUID
import retrofit2.HttpException

class ActivitySuggestionRepositoryImpl(
    private val api: ActivitySuggestionsApi,
) : ActivitySuggestionRepository {
    override suspend fun create(
        teachingContextId: UUID,
        categoryId: UUID,
        name: String,
        description: String?,
    ): ActivitySuggestion =
        translateConflict {
            val normalized = normalizedValues(name, description)
            api.create(
                ActivitySuggestionRequestDto(
                    teaching_context_id = teachingContextId.toString(),
                    category_id = categoryId.toString(),
                    proposed_name = normalized.first,
                    proposed_description = normalized.second,
                )
            ).toDomain()
        }

    override suspend fun loadPage(offset: Int): List<ActivitySuggestion> {
        require(offset >= 0) { "Offset cannot be negative" }
        return api.getSuggestions(limit = PAGE_SIZE, offset = offset).map { it.toDomain() }
    }

    override suspend fun update(
        id: UUID,
        name: String,
        description: String?,
    ): ActivitySuggestion {
        requirePending(id)
        return translateConflict {
            val normalized = normalizedValues(name, description)
            api.update(
                id.toString(),
                ActivitySuggestionUpdateRequestDto(normalized.first, normalized.second),
            ).toDomain()
        }
    }

    override suspend fun delete(id: UUID) {
        requirePending(id)
        translateConflict { api.delete(id.toString()) }
    }

    private suspend fun requirePending(id: UUID) {
        val suggestion = api.getSuggestion(id.toString()).toDomain()
        require(suggestion.status == ActivitySuggestionStatus.PENDING) {
            "Only pending suggestions can be changed"
        }
    }

    private fun normalizedValues(name: String, description: String?): Pair<String, String?> {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "Suggestion name is required" }
        return normalizedName to description?.trim()?.takeIf(String::isNotEmpty)
    }

    private suspend fun <T> translateConflict(block: suspend () -> T): T = try {
        block()
    } catch (error: HttpException) {
        if (error.code() == HTTP_CONFLICT) throw ActivitySuggestionConflictException()
        throw error
    }

    private fun ActivitySuggestionDto.toDomain() = ActivitySuggestion(
        id = UUID.fromString(id),
        teacherId = UUID.fromString(teacher_id),
        teachingContextId = UUID.fromString(teaching_context_id),
        category = ActivityTaxonomyReference(
            UUID.fromString(category.id), category.code, category.name
        ),
        model = ActivityTaxonomyReference(UUID.fromString(model.id), model.code, model.name),
        proposedName = proposed_name,
        proposedDescription = proposed_description,
        status = ActivitySuggestionStatus.valueOf(status.uppercase()),
        reviewComment = review_comment,
        createdActivityDefinitionId = created_activity_definition_id?.let(UUID::fromString),
        createdAt = Instant.parse(created_at),
        updatedAt = Instant.parse(updated_at),
    )

    private companion object {
        const val PAGE_SIZE = 20
        const val HTTP_CONFLICT = 409
    }
}
