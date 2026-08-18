package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "session_edit_drafts",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("teacherId"), Index("batchId")],
)
data class SessionEditDraftEntity(
    @PrimaryKey val sessionId: String,
    val teacherId: String,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long,
    val status: String,
    val batchId: String?,
    val lastError: String?,
    val updatedAtEpochMillis: Long,
)
