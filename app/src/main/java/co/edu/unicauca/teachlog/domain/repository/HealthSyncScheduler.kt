package co.edu.unicauca.teachlog.domain.repository

interface HealthSyncScheduler {
    fun schedule(teacherId: String)
    fun cancel(teacherId: String)
}
