package co.edu.unicauca.teachlog.data.reminder

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import co.edu.unicauca.teachlog.domain.repository.DailyReminderScheduler
import java.time.Duration
import java.time.ZonedDateTime
import java.util.concurrent.TimeUnit

class WorkManagerDailyReminderScheduler(context: Context) : DailyReminderScheduler {
    private val workManager = WorkManager.getInstance(context.applicationContext)

    override fun schedule(teacherId: String, hour: Int, minute: Int) {
        val now = ZonedDateTime.now()
        val next = nextOccurrence(now, hour, minute)
        val request = OneTimeWorkRequestBuilder<DailyReminderWorker>()
            .setInitialDelay(Duration.between(now, next).toMillis(), TimeUnit.MILLISECONDS)
            .setInputData(Data.Builder().putString(DailyReminderWorker.KEY_TEACHER_ID, teacherId).build())
            .build()
        workManager.enqueueUniqueWork(workName(teacherId), ExistingWorkPolicy.REPLACE, request)
    }

    override fun cancel(teacherId: String) {
        workManager.cancelUniqueWork(workName(teacherId))
    }

    private fun workName(teacherId: String) = "daily-activity-reminder-$teacherId"

    companion object {
        internal fun nextOccurrence(now: ZonedDateTime, hour: Int, minute: Int): ZonedDateTime {
            var next = now.toLocalDate().atTime(hour, minute).atZone(now.zone)
            if (!next.isAfter(now)) next = next.plusDays(1)
            return next
        }
    }
}
