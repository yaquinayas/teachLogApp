package co.edu.unicauca.teachlog.domain.repository

data class HealthInitialReadResult(
    val heartRateRecords: Int,
    val stepsRecords: Int,
)

interface HealthDataRepository {
    suspend fun enqueueInitialRead(teacherId: String): HealthInitialReadResult
    suspend fun confirmCompletedInitialReads(teacherId: String): Int
}
