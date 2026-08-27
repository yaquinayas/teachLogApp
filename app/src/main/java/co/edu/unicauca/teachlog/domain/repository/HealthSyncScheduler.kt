package co.edu.unicauca.teachlog.domain.repository

import kotlinx.coroutines.flow.Flow

interface HealthSyncScheduler {
    fun schedule(teacherId: String)
    fun cancel(teacherId: String)
    fun observeRunning(teacherId: String): Flow<Boolean>
}
