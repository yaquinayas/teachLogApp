package co.edu.unicauca.teachlog.presentation.health

import co.edu.unicauca.teachlog.domain.model.HealthConnectAccess
import co.edu.unicauca.teachlog.domain.model.HealthConnectAvailability

data class HealthConnectState(
    val isLoading: Boolean = true,
    val isEnabled: Boolean = false,
    val access: HealthConnectAccess = HealthConnectAccess(HealthConnectAvailability.UNAVAILABLE),
    val message: String? = null,
)
