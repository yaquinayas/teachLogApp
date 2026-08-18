package co.edu.unicauca.teachlog.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import co.edu.unicauca.teachlog.core.auth.JwtClaimsReader
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.core.network.ApiClient
import co.edu.unicauca.teachlog.core.network.ServiceFactory
import co.edu.unicauca.teachlog.data.local.DatabaseFactory
import co.edu.unicauca.teachlog.data.repository.EventSyncRepositoryImpl

class EventSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val teacherId = inputData.getString(KEY_TEACHER_ID) ?: return Result.failure()
        val tokenStore = TokenDataStore(applicationContext)
        val authenticatedTeacher = tokenStore.getTokenOnce()?.let(JwtClaimsReader()::subject)
        if (authenticatedTeacher != teacherId) return Result.success()

        ApiClient.init(tokenStore)
        val database = DatabaseFactory.create(applicationContext)
        return try {
            val repository = EventSyncRepositoryImpl(
                database = database,
                api = ServiceFactory.provideTrackingEventsApi(),
            )
            while (true) {
                val result = repository.syncNextBatch(teacherId)
                if (result.sentCount == 0) break
                if (result.syncedCount + result.errorCount == 0) break
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        } finally {
            database.close()
        }
    }

    companion object {
        const val KEY_TEACHER_ID = "teacher_id"
    }
}
