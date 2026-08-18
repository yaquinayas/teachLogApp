package co.edu.unicauca.teachlog.presentation.sessioneditor

import java.time.Instant
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class SessionTimeEditingTest {
    private val bogota = ZoneId.of("America/Bogota")

    @Test
    fun changedBoundaryKeepsLocalDateAndSetsSecondsToZero() {
        val original = Instant.parse("2026-08-17T18:12:47.523Z")

        val changed = replaceLocalTime(original, hour = 9, minute = 35, zoneId = bogota)
        val local = changed.atZone(bogota)

        assertEquals(original.atZone(bogota).toLocalDate(), local.toLocalDate())
        assertEquals(9, local.hour)
        assertEquals(35, local.minute)
        assertEquals(0, local.second)
        assertEquals(0, local.nano)
    }

    @Test
    fun editingEndOfCrossDaySessionKeepsEndDate() {
        val originalEnd = Instant.parse("2026-08-18T06:15:42Z")

        val changed = replaceLocalTime(originalEnd, hour = 2, minute = 5, zoneId = bogota)

        assertEquals(
            originalEnd.atZone(bogota).toLocalDate(),
            changed.atZone(bogota).toLocalDate(),
        )
    }
}
