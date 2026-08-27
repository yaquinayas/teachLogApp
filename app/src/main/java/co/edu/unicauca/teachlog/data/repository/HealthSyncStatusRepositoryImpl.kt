package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.domain.repository.HealthSyncLocalStatus
import co.edu.unicauca.teachlog.domain.repository.HealthSyncStatusRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

class HealthSyncStatusRepositoryImpl(database: TeachLogDatabase) : HealthSyncStatusRepository {
    private val dao = database.healthSyncDao()

    override fun observe(teacherId: String): Flow<HealthSyncLocalStatus> = combine(
        dao.observePendingCount(teacherId),
        dao.observeBlockedCount(teacherId),
        dao.observeStates(teacherId),
    ) { pending, blocked, states ->
        HealthSyncLocalStatus(
            pendingCount = pending,
            blockedCount = blocked,
            lastSuccessfulSyncEpochMillis = states.maxOfOrNull {
                it.lastSuccessfulSyncEpochMillis ?: Long.MIN_VALUE
            }?.takeUnless { it == Long.MIN_VALUE },
        )
    }
}
