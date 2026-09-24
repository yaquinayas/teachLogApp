package co.edu.unicauca.teachlog.domain.model

data class DailyReminderSettings(
    val enabled: Boolean = false,
    val hour: Int = 18,
    val minute: Int = 0,
)
