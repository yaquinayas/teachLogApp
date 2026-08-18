package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.remote.api.ActivitySuggestionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionRequestDto
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestion
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestionStatus
import co.edu.unicauca.teachlog.domain.repository.ActivitySuggestionConflictException
import co.edu.unicauca.teachlog.domain.repository.ActivitySuggestionRepository
import java.time.Instant
import java.util.UUID
import retrofit2.HttpException

class ActivitySuggestionRepositoryImpl(
    private val api: ActivitySuggestionsApi,
) : ActivitySuggestionRepository {
    override suspend fun create(name: String, description: String?): ActivitySuggestion =
        translateConflict {
            api.create(request(name, description)).toDomain()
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
            api.update(id.toString(), request(name, description)).toDomain()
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

    private fun request(name: String, description: String?): ActivitySuggestionRequestDto {
        val normalizedName = name.trim()
        require(normalizedName.isNotEmpty()) { "Suggestion name is required" }
        return ActivitySuggestionRequestDto(
            proposed_name = normalizedName,
            proposed_description = description?.trim()?.takeIf(String::isNotEmpty),
        )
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
