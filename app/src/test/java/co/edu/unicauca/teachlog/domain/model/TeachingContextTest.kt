package co.edu.unicauca.teachlog.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TeachingContextTest {
    private val context = TeachingContext(
        id = UUID.randomUUID(),
        period = AcademicPeriod(
            id = UUID.randomUUID(),
            code = "2026A",
            label = "Primer periodo 2026",
            startDate = LocalDate.parse("2026-01-01"),
            endDate = LocalDate.parse("2026-06-30"),
        ),
        course = Course(UUID.randomUUID(), "PROG_I", "Programación I"),
        group = AcademicGroup(UUID.randomUUID(), "A", "Grupo A"),
    )
    private val zone = ZoneId.of("America/Bogota")

    @Test
    fun periodLimitsAreInclusive() {
        assertTrue(context.contains(Instant.parse("2026-01-01T05:00:00Z"), zone))
        assertTrue(context.contains(Instant.parse("2026-07-01T04:59:59Z"), zone))
    }

    @Test
    fun datesOutsidePeriodAreRejected() {
        assertFalse(context.contains(Instant.parse("2026-01-01T04:59:59Z"), zone))
        assertFalse(context.contains(Instant.parse("2026-07-01T05:00:00Z"), zone))
    }
}
