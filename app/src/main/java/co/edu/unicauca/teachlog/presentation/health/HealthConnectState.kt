package co.edu.unicauca.teachlog.presentation.health

import co.edu.unicauca.teachlog.domain.model.HealthConnectAccess
import co.edu.unicauca.teachlog.domain.model.HealthConnectAvailability
import co.edu.unicauca.teachlog.domain.repository.HealthSyncLocalStatus

data class HealthConnectState(
    val isLoading: Boolean = true,
    val isEnabled: Boolean = false,
    val access: HealthConnectAccess = HealthConnectAccess(HealthConnectAvailability.UNAVAILABLE),
    val syncStatus: HealthSyncLocalStatus = HealthSyncLocalStatus(),
    val isSyncRunning: Boolean = false,
    val message: String? = null,
)
