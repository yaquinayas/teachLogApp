package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "draft_activity_periods",
    foreignKeys = [
        ForeignKey(
            entity = SessionEditDraftEntity::class,
            parentColumns = ["sessionId"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId")],
)
data class DraftActivityPeriodEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val activityDefinitionId: String?,
    val activityName: String?,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long,
)
