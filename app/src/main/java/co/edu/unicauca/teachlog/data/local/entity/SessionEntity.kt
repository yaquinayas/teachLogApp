package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sessions",
    indices = [
        Index(value = ["teacherId", "state"]),
        Index(value = ["teacherId", "startedAtEpochMillis"]),
    ],
)
data class SessionEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val captureMode: String,
    val state: String,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long?,
    val version: Long?,
)
