package co.edu.unicauca.teachlog.domain.model

enum class HealthConnectAvailability {
    AVAILABLE,
    UPDATE_REQUIRED,
    UNAVAILABLE,
}

data class HealthConnectAccess(
    val availability: HealthConnectAvailability,
    val heartRateGranted: Boolean = false,
    val stepsGranted: Boolean = false,
    val backgroundReadAvailable: Boolean = false,
    val backgroundReadGranted: Boolean = false,
)
