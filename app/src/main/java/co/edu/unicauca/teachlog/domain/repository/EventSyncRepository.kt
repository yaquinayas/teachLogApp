package co.edu.unicauca.teachlog.domain.repository

import kotlinx.coroutines.flow.Flow

data class EventSyncResult(
    val sentCount: Int,
    val syncedCount: Int,
    val errorCount: Int,
    val pendingCount: Int,
)

data class EventSyncLocalStatus(
    val pendingCount: Int = 0,
    val errorCount: Int = 0,
    val lastSuccessfulSyncEpochMillis: Long? = null,
)

interface EventSyncRepository {
    suspend fun syncNextBatch(teacherId: String): EventSyncResult
    fun observeLocalStatus(teacherId: String): Flow<EventSyncLocalStatus>
}
