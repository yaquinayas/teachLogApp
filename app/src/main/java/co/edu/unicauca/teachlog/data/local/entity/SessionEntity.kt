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
    val teachingContextId: String? = null,
    val periodId: String? = null,
    val periodCode: String? = null,
    val periodLabel: String? = null,
    val periodStartDate: String? = null,
    val periodEndDate: String? = null,
    val courseId: String? = null,
    val courseCode: String? = null,
    val courseName: String? = null,
    val groupId: String? = null,
    val groupCode: String? = null,
    val groupName: String? = null,
)
