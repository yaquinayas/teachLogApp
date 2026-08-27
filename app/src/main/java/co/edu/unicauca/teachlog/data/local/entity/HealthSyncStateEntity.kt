package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity

@Entity(
    tableName = "health_sync_states",
    primaryKeys = ["teacherId", "dataType"],
)
data class HealthSyncStateEntity(
    val teacherId: String,
    val dataType: String,
    val confirmedChangesToken: String?,
    val pendingChangesToken: String?,
    val initialSyncComplete: Boolean,
    val lastSuccessfulSyncEpochMillis: Long?,
    val lastError: String?,
)
