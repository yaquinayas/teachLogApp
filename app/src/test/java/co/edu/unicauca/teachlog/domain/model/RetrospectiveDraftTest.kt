package co.edu.unicauca.teachlog.domain.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetrospectiveDraftTest {
    @Test
    fun nonexistentDstTimeIsRejected() {
        val result = resolveLocalDateTime(
            LocalDateTime.parse("2026-03-08T02:30:00"),
            ZoneId.of("America/New_York"),
        )

        assertEquals(LocalDateTimeResolution.Nonexistent, result)
    }

    @Test
    fun ambiguousDstTimeReturnsBothInstants() {
        val result = resolveLocalDateTime(
            LocalDateTime.parse("2026-11-01T01:30:00"),
            ZoneId.of("America/New_York"),
        )

        assertTrue(result is LocalDateTimeResolution.Ambiguous)
        assertEquals(2, (result as LocalDateTimeResolution.Ambiguous).instants.size)
    }

    @Test
    fun incompleteDraftCanBeStoredButCannotBeSubmitted() {
        val draft = RetrospectiveDraft(
            id = UUID.randomUUID(),
            teachingContextId = UUID.randomUUID(),
            zoneId = "America/Bogota",
            startedAt = Instant.parse("2026-08-17T13:00:00Z"),
            endedAt = Instant.parse("2026-08-17T15:00:00Z"),
            periods = emptyList(),
        )

        assertFalse(draft.canSubmit)
        assertTrue(DraftValidationError.UNCLASSIFIED_TIME in draft.validationErrors())
    }

    @Test
    fun fullyCoveredDraftCanBeSubmitted() {
        val start = Instant.parse("2026-08-17T13:00:00Z")
        val end = Instant.parse("2026-08-17T15:00:00Z")
        val draft = RetrospectiveDraft(
            id = UUID.randomUUID(),
            teachingContextId = UUID.randomUUID(),
            zoneId = "America/Bogota",
            startedAt = start,
            endedAt = end,
            periods = listOf(
                DraftActivityPeriod(
                    id = UUID.randomUUID(),
                    activity = ActivityReference(UUID.randomUUID(), "Planeación"),
                    startedAt = start,
                    endedAt = end,
                )
            ),
        )

        assertTrue(draft.canSubmit)
    }
}
