package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "activity_segments",
    foreignKeys = [
        ForeignKey(
            entity = SessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("sessionId"), Index("activityDefinitionId")],
)
data class ActivitySegmentEntity(
    @PrimaryKey val id: String,
    val sessionId: String,
    val activityDefinitionId: String,
    val activityName: String?,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long?,
)
