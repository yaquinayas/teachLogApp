package co.edu.unicauca.teachlog.presentation.retrospective

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RetrospectiveDateSelectionTest {
    private val today = LocalDate.parse("2026-09-05")

    @Test
    fun todayAndPastDatesAreSelectable() {
        assertTrue(isRetrospectiveDateSelectable(epochMillis("2026-09-05"), today))
        assertTrue(isRetrospectiveDateSelectable(epochMillis("2026-09-04"), today))
    }

    @Test
    fun futureDatesAreNotSelectable() {
        assertFalse(isRetrospectiveDateSelectable(epochMillis("2026-09-06"), today))
    }

    private fun epochMillis(date: String): Long = LocalDate.parse(date)
        .atStartOfDay(ZoneOffset.UTC)
        .toInstant()
        .toEpochMilli()
}
