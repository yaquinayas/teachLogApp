package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

@Entity(
    tableName = "session_pauses",
    primaryKeys = ["sessionId", "startedAtEpochMillis"],
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class SessionPauseEntity(
    val sessionId: String,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long?,
)
