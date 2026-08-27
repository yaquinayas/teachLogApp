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
import androidx.work.WorkInfo
import co.edu.unicauca.teachlog.domain.repository.HealthSyncScheduler
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class WorkManagerHealthSyncScheduler(context: Context) : HealthSyncScheduler {
    private val workManager = WorkManager.getInstance(context.applicationContext)
    private val constraints = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    override fun schedule(teacherId: String) {
        val input = Data.Builder().putString(HealthSyncWorker.KEY_TEACHER_ID, teacherId).build()
        val oneTime = OneTimeWorkRequestBuilder<HealthSyncWorker>()
            .setInputData(input)
            .setConstraints(constraints)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, MIN_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniqueWork(onceName(teacherId), ExistingWorkPolicy.KEEP, oneTime)

        val periodic = PeriodicWorkRequestBuilder<HealthSyncWorker>(
            PERIODIC_INTERVAL_HOURS,
            TimeUnit.HOURS,
        )
            .setInputData(input)
            .setConstraints(constraints)
            .setInitialDelay(PERIODIC_INTERVAL_HOURS, TimeUnit.HOURS)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, MIN_BACKOFF_SECONDS, TimeUnit.SECONDS)
            .build()
        workManager.enqueueUniquePeriodicWork(
            periodicName(teacherId),
            ExistingPeriodicWorkPolicy.UPDATE,
            periodic,
        )
    }

    override fun cancel(teacherId: String) {
        workManager.cancelUniqueWork(onceName(teacherId))
        workManager.cancelUniqueWork(periodicName(teacherId))
    }

    override fun observeRunning(teacherId: String): Flow<Boolean> = combine(
        workManager.getWorkInfosForUniqueWorkFlow(onceName(teacherId)),
        workManager.getWorkInfosForUniqueWorkFlow(periodicName(teacherId)),
    ) { once, periodic ->
        once.any { it.state == WorkInfo.State.RUNNING } ||
            periodic.any { it.state == WorkInfo.State.RUNNING }
    }

    private fun onceName(teacherId: String) = "health-sync-once-$teacherId"
    private fun periodicName(teacherId: String) = "health-sync-periodic-$teacherId"

    private companion object {
        const val PERIODIC_INTERVAL_HOURS = 1L
        const val MIN_BACKOFF_SECONDS = 10L
    }
}
