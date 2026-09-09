package co.edu.unicauca.teachlog.presentation.sessioneditor

import co.edu.unicauca.teachlog.domain.model.ActivityReference
import co.edu.unicauca.teachlog.domain.model.DraftActivityPeriod
import java.time.Duration
import java.time.Instant
import java.util.UUID
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PeriodDistributionStateTest {
    private val originalActivity = ActivityReference(UUID.randomUUID(), "Planeación")
    private val secondActivity = ActivityReference(UUID.randomUUID(), "Evaluación")

    @Test
    fun reducingOriginalEnablesAddingAndNewActivityAbsorbsRemainingTime() {
        val original = period("13:00:00", "14:00:00", originalActivity)

        val result = PeriodDistributionState.from(original)
            .updateLastDuration(30)
            .addActivity(UUID.randomUUID())

        assertEquals(original.startedAt.plusSeconds(30 * 60), result.entries[0].endedAt)
        assertEquals(result.entries[0].endedAt, result.entries[1].startedAt)
        assertEquals(original.endedAt, result.entries[1].endedAt)
        assertTrue(result.remaining.isZero)
        assertFalse(result.canConfirm)
    }

    @Test
    fun deletingLastMakesPreviousAbsorbReleasedTime() {
        val original = period("13:00:00", "14:00:00", originalActivity)
        val result = PeriodDistributionState.from(original)
            .updateLastDuration(30)
            .addActivity(UUID.randomUUID())
            .assignLast(secondActivity)
            .removeLast()

        assertEquals(1, result.entries.size)
        assertEquals(original.endedAt, result.entries.single().endedAt)
        assertEquals(Duration.ZERO, result.remaining)
        assertTrue(result.canConfirm)
    }

    @Test
    fun assignedContiguousDistributionCanBeConfirmed() {
        val result = PeriodDistributionState.from(
            period("13:00:00", "14:00:00", originalActivity)
        ).updateLastDuration(20)
            .addActivity(UUID.randomUUID())
            .assignLast(secondActivity)

        assertTrue(result.canConfirm)
        assertEquals(2, result.toPeriods().size)
    }

    @Test
    fun lessThanOneCompleteMinuteRemainingCannotCreateAnotherEntry() {
        val result = PeriodDistributionState.from(
            period("13:00:00", "13:02:30", originalActivity)
        ).updateLastDuration(2)

        assertFalse(result.canAdd)
    }

    private fun period(start: String, end: String, activity: ActivityReference) =
        DraftActivityPeriod(
            id = UUID.randomUUID(),
            activity = activity,
            startedAt = Instant.parse("2026-08-17T${start}Z"),
            endedAt = Instant.parse("2026-08-17T${end}Z"),
        )
}
