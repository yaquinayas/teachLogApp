package co.edu.unicauca.teachlog.domain.repository

interface DailyReminderScheduler {
    fun schedule(teacherId: String, hour: Int, minute: Int)
    fun cancel(teacherId: String)
}
