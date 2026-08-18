package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "retrospective_periods",
    foreignKeys = [
        ForeignKey(
            entity = RetrospectiveDraftEntity::class,
            parentColumns = ["id"],
            childColumns = ["draftId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("draftId")],
)
data class RetrospectivePeriodEntity(
    @PrimaryKey val id: String,
    val draftId: String,
    val activityDefinitionId: String?,
    val activityName: String?,
    val startedAtEpochMillis: Long,
    val endedAtEpochMillis: Long,
)
