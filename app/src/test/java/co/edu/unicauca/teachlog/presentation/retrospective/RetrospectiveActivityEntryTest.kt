package co.edu.unicauca.teachlog.presentation.retrospective

import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RetrospectiveActivityEntryTest {
    @Test
    fun endIsCalculatedFromStartAndDuration() {
        val entry = RetrospectiveActivityEntry(
            startedAt = LocalDateTime.parse("2026-09-05T08:00:00"),
            durationMinutes = "90",
        )

        assertEquals(LocalDateTime.parse("2026-09-05T09:30:00"), entry.endedAt())
    }

    @Test
    fun zeroOrInvalidDurationHasNoEnd() {
        val start = LocalDateTime.parse("2026-09-05T08:00:00")

        assertNull(RetrospectiveActivityEntry(startedAt = start, durationMinutes = "0").endedAt())
        assertNull(RetrospectiveActivityEntry(startedAt = start, durationMinutes = "abc").endedAt())
    }

    @Test
    fun anotherActivityRequiresTwoCompleteMinutes() {
        val start = LocalDateTime.parse("2026-09-05T08:00:00")

        assertFalse(
            RetrospectiveActivityEntry(startedAt = start, durationMinutes = "1")
                .canAddAnotherActivity()
        )
        assertTrue(
            RetrospectiveActivityEntry(startedAt = start, durationMinutes = "2")
                .canAddAnotherActivity()
        )
    }
}
