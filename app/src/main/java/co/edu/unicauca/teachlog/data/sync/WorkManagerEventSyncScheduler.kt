package co.edu.unicauca.teachlog.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
import java.util.concurrent.TimeUnit

class WorkManagerEventSyncScheduler(context: Context) : EventSyncScheduler {
    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val networkConstraint = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    override fun schedulePendingSync(teacherId: String) {
        val request = OneTimeWorkRequestBuilder<EventSyncWorker>()
            .setInputData(inputData(teacherId))
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, MIN_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(
            "event-sync-once-$teacherId",
            ExistingWorkPolicy.KEEP,
            request,
        )
    }

    override fun schedulePeriodicSync(teacherId: String) {
        val request = PeriodicWorkRequestBuilder<EventSyncWorker>(
            PERIODIC_INTERVAL_MINUTES,
            TimeUnit.MINUTES,
        )
            .setInputData(inputData(teacherId))
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, MIN_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            "event-sync-periodic-$teacherId",
            ExistingPeriodicWorkPolicy.UPDATE,
            request,
        )
    }

    override fun cancelSync(teacherId: String) {
        workManager.cancelUniqueWork("event-sync-once-$teacherId")
        workManager.cancelUniqueWork("event-sync-periodic-$teacherId")
    }

    private fun inputData(teacherId: String): Data =
        Data.Builder().putString(EventSyncWorker.KEY_TEACHER_ID, teacherId).build()

    private companion object {
        const val PERIODIC_INTERVAL_MINUTES = 15L
        const val MIN_BACKOFF_SECONDS = 10L
    }
}
