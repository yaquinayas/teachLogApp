package co.edu.unicauca.teachlog.domain.repository

data class EventSyncResult(
    val sentCount: Int,
    val syncedCount: Int,
    val errorCount: Int,
    val pendingCount: Int,
)

interface EventSyncRepository {
    suspend fun syncNextBatch(teacherId: String): EventSyncResult
}
