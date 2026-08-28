package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "health_outbox",
    indices = [
        Index(value = ["teacherId", "syncState", "createdAtEpochMillis"]),
        Index(value = ["teacherId", "dataType", "healthConnectRecordId", "operation"], unique = true),
        Index(value = ["teacherId", "pendingChangesToken"]),
    ],
)
data class HealthOutboxEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val dataType: String,
    val operation: String,
    val healthConnectRecordId: String,
    val payloadJson: String?,
    val pendingChangesToken: String?,
    val syncState: String,
    val attemptCount: Int,
    val createdAtEpochMillis: Long,
    val lastAttemptAtEpochMillis: Long?,
    val lastError: String?,
)

data class HealthOutboxCandidate(
    val id: String,
    val teacherId: String,
    val dataType: String,
    val operation: String,
    val healthConnectRecordId: String,
    val pendingChangesToken: String?,
    val syncState: String,
    val attemptCount: Int,
    val createdAtEpochMillis: Long,
    val lastAttemptAtEpochMillis: Long?,
    val lastError: String?,
    val payloadByteSize: Long,
    val payloadCharLength: Int,
) {
    fun withPayload(payloadJson: String?) = HealthOutboxEntity(
        id = id,
        teacherId = teacherId,
        dataType = dataType,
        operation = operation,
        healthConnectRecordId = healthConnectRecordId,
        payloadJson = payloadJson,
        pendingChangesToken = pendingChangesToken,
        syncState = syncState,
        attemptCount = attemptCount,
        createdAtEpochMillis = createdAtEpochMillis,
        lastAttemptAtEpochMillis = lastAttemptAtEpochMillis,
        lastError = lastError,
    )
}
