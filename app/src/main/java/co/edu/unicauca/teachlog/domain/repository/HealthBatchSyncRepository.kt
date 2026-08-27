package co.edu.unicauca.teachlog.domain.repository

data class HealthBatchSyncResult(
    val attempted: Int,
    val confirmed: Int,
    val blocked: Int,
    val authorizationDenied: Boolean = false,
)

interface HealthBatchSyncRepository {
    suspend fun syncNextBatch(teacherId: String): HealthBatchSyncResult
}
