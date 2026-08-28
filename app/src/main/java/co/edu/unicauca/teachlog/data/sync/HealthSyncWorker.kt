package co.edu.unicauca.teachlog.data.sync

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import co.edu.unicauca.teachlog.BuildConfig
import co.edu.unicauca.teachlog.core.auth.JwtClaimsReader
import co.edu.unicauca.teachlog.core.datastore.HealthConnectDataStore
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.core.network.ApiClient
import co.edu.unicauca.teachlog.core.network.ServiceFactory
import co.edu.unicauca.teachlog.data.local.DatabaseFactory
import co.edu.unicauca.teachlog.data.repository.HealthBatchSyncRepositoryImpl
import co.edu.unicauca.teachlog.data.repository.HealthDataRepositoryImpl
import java.io.IOException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout

class HealthSyncWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val teacherId = inputData.getString(KEY_TEACHER_ID) ?: return Result.failure()
        val tokenStore = TokenDataStore(applicationContext)
        val authenticatedTeacher = tokenStore.getTokenOnce()?.let(JwtClaimsReader()::subject)
        if (authenticatedTeacher != teacherId) return Result.success()
        if (!HealthConnectDataStore(applicationContext).isEnabled(teacherId)) return Result.success()
        if (HealthConnectClient.getSdkStatus(applicationContext) != HealthConnectClient.SDK_AVAILABLE) {
            return Result.success()
        }

        return executionMutex.withLock { runSync(teacherId, tokenStore) }
    }

    private suspend fun runSync(teacherId: String, tokenStore: TokenDataStore): Result {
        ApiClient.init(tokenStore)
        val database = DatabaseFactory.create(applicationContext)
        debug("Inicio")
        return try {
            val healthData = HealthDataRepositoryImpl(
                database,
                HealthConnectClient.getOrCreate(applicationContext),
                debugLog = ::debug,
            )
            val batchSync = HealthBatchSyncRepositoryImpl(
                database,
                ServiceFactory.provideHealthDataApi(),
            )
            val enqueued = withTimeout(HEALTH_READ_TIMEOUT_MILLIS) {
                healthData.enqueueInitialRead(teacherId)
            }
            debug("Carga inicial: heartRate=${enqueued.heartRateRecords}, steps=${enqueued.stepsRecords}")
            var confirmed = drainOutbox(teacherId, batchSync)
            var tokens = healthData.confirmPendingTokens(teacherId)

            suspend fun processIncrementalChanges(): Boolean {
                var tokenExpired = false
                for (dataType in DATA_TYPES) {
                    while (true) {
                        val changes = withTimeout(HEALTH_READ_TIMEOUT_MILLIS) {
                            healthData.enqueueNextChanges(teacherId, dataType)
                        } ?: break
                        if (changes.tokenExpired) {
                            tokenExpired = true
                            break
                        }
                        val pageConfirmed = drainOutbox(teacherId, batchSync)
                        confirmed += pageConfirmed
                        val pageTokens = healthData.confirmPendingTokens(teacherId)
                        tokens += pageTokens
                        if (pageTokens == 0 || !changes.hasMore) break
                    }
                }
                return tokenExpired
            }

            if (processIncrementalChanges()) {
                val recovered = withTimeout(HEALTH_READ_TIMEOUT_MILLIS) {
                    healthData.enqueueInitialRead(teacherId)
                }
                debug(
                    "Recuperación: heartRate=${recovered.heartRateRecords}, " +
                        "steps=${recovered.stepsRecords}"
                )
                confirmed += drainOutbox(teacherId, batchSync)
                tokens += healthData.confirmPendingTokens(teacherId)
                processIncrementalChanges()
            }
            debug("Fin: confirmed=$confirmed, tokens=$tokens")
            Result.success()
        } catch (_: SecurityException) {
            debug("Fin: permisos insuficientes")
            Result.success()
        } catch (_: IOException) {
            debug("Fin: error recuperable")
            Result.retry()
        } catch (_: Exception) {
            debug("Fin: error recuperable")
            Result.retry()
        } finally {
            database.close()
        }
    }

    private suspend fun drainOutbox(
        teacherId: String,
        batchSync: HealthBatchSyncRepositoryImpl,
    ): Int {
        var confirmed = 0
        while (true) {
            val batch = batchSync.syncNextBatch(teacherId)
            confirmed += batch.confirmed
            debug(
                "Lote: attempted=${batch.attempted}, confirmed=${batch.confirmed}, " +
                    "blocked=${batch.blocked}, denied=${batch.authorizationDenied}"
            )
            if (batch.authorizationDenied || batch.attempted == 0 || batch.confirmed == 0) {
                return confirmed
            }
        }
    }

    private fun debug(message: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message)
    }

    companion object {
        const val KEY_TEACHER_ID = "teacher_id"
        private const val TAG = "TeachLogHealthSync"
        private const val HEALTH_READ_TIMEOUT_MILLIS = 120_000L
        private val DATA_TYPES = listOf("HEART_RATE", "STEPS")
        private val executionMutex = Mutex()
    }
}
