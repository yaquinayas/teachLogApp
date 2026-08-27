package co.edu.unicauca.teachlog.data.repository

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import co.edu.unicauca.teachlog.domain.model.HealthConnectAccess
import co.edu.unicauca.teachlog.domain.model.HealthConnectAvailability
import co.edu.unicauca.teachlog.domain.repository.HealthConnectRepository

class HealthConnectRepositoryImpl(private val context: Context) : HealthConnectRepository {
    override suspend fun getAccess(): HealthConnectAccess {
        val availability = when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectAvailability.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED ->
                HealthConnectAvailability.UPDATE_REQUIRED
            else -> HealthConnectAvailability.UNAVAILABLE
        }
        if (availability != HealthConnectAvailability.AVAILABLE) {
            return HealthConnectAccess(availability)
        }

        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        val backgroundAvailable = client.features.getFeatureStatus(
            HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND
        ) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        return HealthConnectAccess(
            availability = availability,
            heartRateGranted = HEART_RATE_PERMISSION in granted,
            stepsGranted = STEPS_PERMISSION in granted,
            backgroundReadAvailable = backgroundAvailable,
            backgroundReadGranted = BACKGROUND_PERMISSION in granted,
        )
    }

    override fun requiredPermissions(includeBackground: Boolean): Set<String> = buildSet {
        add(HEART_RATE_PERMISSION)
        add(STEPS_PERMISSION)
        if (includeBackground) add(BACKGROUND_PERMISSION)
    }

    override fun settingsAction(): String = HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS

    companion object {
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"
        val HEART_RATE_PERMISSION = HealthPermission.getReadPermission(HeartRateRecord::class)
        val STEPS_PERMISSION = HealthPermission.getReadPermission(StepsRecord::class)
        val BACKGROUND_PERMISSION = HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND
        val permissionContract get() = PermissionController.createRequestPermissionResultContract()
    }
}
