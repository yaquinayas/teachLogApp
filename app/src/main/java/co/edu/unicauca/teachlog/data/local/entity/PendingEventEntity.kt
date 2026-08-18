package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "pending_events",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.NO_ACTION,
        ),
    ],
    indices = [
        Index("sessionId"),
        Index(value = ["teacherId", "syncState", "sequenceNumber"]),
        Index(value = ["deviceId", "sequenceNumber"], unique = true),
        Index("batchId"),
    ],
)
data class PendingEventEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val sessionId: String,
    val deviceId: String,
    val sequenceNumber: Long,
    val occurredAtEpochMillis: Long,
    val eventType: String,
    val payloadJson: String,
    val batchId: String?,
    val syncState: String,
    val attemptCount: Int,
    val lastAttemptAtEpochMillis: Long?,
    val lastError: String?,
)
