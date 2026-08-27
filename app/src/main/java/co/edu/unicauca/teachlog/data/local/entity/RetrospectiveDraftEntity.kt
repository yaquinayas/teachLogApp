package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "retrospective_drafts",
    indices = [Index("teacherId"), Index("batchId")],
)
data class RetrospectiveDraftEntity(
    @PrimaryKey val id: String,
    val teacherId: String,
    val teachingContextId: String,
    val zoneId: String,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long,
    val status: String,
    val batchId: String?,
    val lastError: String?,
    val updatedAtEpochMillis: Long,
)
