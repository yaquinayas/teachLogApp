package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "teaching_contexts",
    primaryKeys = ["teacherId", "id"],
    indices = [Index(value = ["teacherId"])],
)
data class TeachingContextEntity(
    val teacherId: String,
    val id: String,
    val periodId: String,
    val periodCode: String,
    val periodLabel: String,
    val periodStartDate: String,
    val periodEndDate: String,
    val courseId: String,
    val courseCode: String,
    val courseName: String,
    val groupId: String,
    val groupCode: String,
    val groupName: String,
    val cachedAtEpochMillis: Long,
)
