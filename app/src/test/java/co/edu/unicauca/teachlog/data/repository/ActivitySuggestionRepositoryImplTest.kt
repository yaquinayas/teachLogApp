package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.remote.api.ActivitySuggestionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivitySuggestionUpdateRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.ActivityTaxonomyDto
import co.edu.unicauca.teachlog.domain.model.ActivitySuggestionStatus
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ActivitySuggestionRepositoryImplTest {
    @Test
    fun createNormalizesPayloadAndMapsPendingStatus() = runBlocking {
        val api = FakeApi()
        val repository = ActivitySuggestionRepositoryImpl(api)

        val created = repository.create(
            UUID.fromString(CONTEXT_ID),
            UUID.fromString(CATEGORY_ID),
            "  Nueva actividad  ",
            "  Descripción  ",
        )

        assertEquals("Nueva actividad", api.lastRequest?.proposed_name)
        assertEquals("Descripción", api.lastRequest?.proposed_description)
        assertEquals(CONTEXT_ID, api.lastRequest?.teaching_context_id)
        assertEquals(CATEGORY_ID, api.lastRequest?.category_id)
        assertEquals(ActivitySuggestionStatus.PENDING, created.status)
    }

    @Test
    fun approvedSuggestionCannotBeDeletedByTeacherFlow() = runBlocking {
        val api = FakeApi(status = "Approved")
        val repository = ActivitySuggestionRepositoryImpl(api)

        val result = runCatching { repository.delete(UUID.fromString(SUGGESTION_ID)) }

        assertTrue(result.isFailure)
        assertEquals(0, api.deleteCalls)
    }

    private class FakeApi(
        private val status: String = "Pending",
    ) : ActivitySuggestionsApi {
        var lastRequest: ActivitySuggestionRequestDto? = null
        var deleteCalls = 0

        override suspend fun create(request: ActivitySuggestionRequestDto): ActivitySuggestionDto {
            lastRequest = request
            return dto(request.proposed_name, request.proposed_description)
        }

        override suspend fun getSuggestions(
            status: String?,
            limit: Int,
            offset: Int,
        ): List<ActivitySuggestionDto> = listOf(dto("Nueva actividad", null))

        override suspend fun getSuggestion(id: String): ActivitySuggestionDto =
            dto("Nueva actividad", null)

        override suspend fun update(
            id: String,
            request: ActivitySuggestionUpdateRequestDto,
        ): ActivitySuggestionDto = dto(request.proposed_name, request.proposed_description)

        override suspend fun delete(id: String) {
            deleteCalls += 1
        }

        private fun dto(name: String, description: String?) = ActivitySuggestionDto(
            id = SUGGESTION_ID,
            teacher_id = TEACHER_ID,
            teaching_context_id = CONTEXT_ID,
            category = ActivityTaxonomyDto(CATEGORY_ID, "DESIGN", "Diseño"),
            model = ActivityTaxonomyDto(MODEL_ID, "ADDIE", "ADDIE"),
            proposed_name = name,
            proposed_description = description,
            status = status,
            review_comment = null,
            reviewed_at = null,
            reviewed_by = null,
            created_activity_definition_id = null,
            created_at = "2026-08-17T13:00:00Z",
            updated_at = "2026-08-17T13:00:00Z",
        )
    }

    private companion object {
        const val SUGGESTION_ID = "11111111-1111-4111-8111-111111111111"
        const val TEACHER_ID = "22222222-2222-4222-8222-222222222222"
        const val CONTEXT_ID = "33333333-3333-4333-8333-333333333333"
        const val CATEGORY_ID = "44444444-4444-4444-8444-444444444444"
        const val MODEL_ID = "55555555-5555-4555-8555-555555555555"
    }
}
