package co.edu.unicauca.teachlog.domain.repository

import kotlinx.coroutines.flow.Flow

data class HealthSyncLocalStatus(
    val pendingCount: Int = 0,
    val blockedCount: Int = 0,
    val lastSuccessfulSyncEpochMillis: Long? = null,
)

interface HealthSyncStatusRepository {
    fun observe(teacherId: String): Flow<HealthSyncLocalStatus>
}
