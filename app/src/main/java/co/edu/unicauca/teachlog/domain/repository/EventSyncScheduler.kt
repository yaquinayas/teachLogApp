package co.edu.unicauca.teachlog.domain.repository

interface EventSyncScheduler {
    fun schedulePendingSync(teacherId: String)
    fun schedulePeriodicSync(teacherId: String)
}
