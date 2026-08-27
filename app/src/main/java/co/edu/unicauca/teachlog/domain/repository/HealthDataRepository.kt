package co.edu.unicauca.teachlog.domain.repository

data class HealthInitialReadResult(
    val heartRateRecords: Int,
    val stepsRecords: Int,
)

data class HealthChangesReadResult(
    val enqueued: Int,
    val hasMore: Boolean,
    val tokenExpired: Boolean,
)

interface HealthDataRepository {
    suspend fun enqueueInitialRead(teacherId: String): HealthInitialReadResult
    suspend fun enqueueNextChanges(teacherId: String, dataType: String): HealthChangesReadResult?
    suspend fun confirmPendingTokens(teacherId: String): Int
}
