package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.HealthConnectAccess

interface HealthConnectRepository {
    suspend fun getAccess(): HealthConnectAccess
    fun requiredPermissions(includeBackground: Boolean): Set<String>
    fun settingsAction(): String
}
