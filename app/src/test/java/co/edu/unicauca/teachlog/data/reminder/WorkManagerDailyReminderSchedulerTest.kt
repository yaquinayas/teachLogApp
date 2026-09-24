package co.edu.unicauca.teachlog.data.reminder

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class WorkManagerDailyReminderSchedulerTest {
    private val zone = ZoneId.of("America/Bogota")

    @Test
    fun `schedules today when configured time has not passed`() {
        val now = ZonedDateTime.of(2026, 9, 20, 10, 0, 0, 0, zone)

        val next = WorkManagerDailyReminderScheduler.nextOccurrence(now, 18, 30)

        assertEquals(ZonedDateTime.of(2026, 9, 20, 18, 30, 0, 0, zone), next)
    }

    @Test
    fun `schedules next day when configured time already passed`() {
        val now = ZonedDateTime.of(2026, 9, 20, 19, 0, 0, 0, zone)

        val next = WorkManagerDailyReminderScheduler.nextOccurrence(now, 18, 30)

        assertEquals(ZonedDateTime.of(2026, 9, 21, 18, 30, 0, 0, zone), next)
    }
}
