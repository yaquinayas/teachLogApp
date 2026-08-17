package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "activity_definitions",
    primaryKeys = ["teacherId", "id"],
    indices = [
        Index(value = ["teacherId", "isActive", "name"]),
        Index(value = ["teacherId", "lastUsedAtEpochMillis"]),
    ],
)
data class ActivityDefinitionEntity(
    val teacherId: String,
    val id: String,
    val code: String,
    val name: String,
    val description: String?,
    val isActive: Boolean,
    val updatedAt: String,
    val cachedAtEpochMillis: Long,
    val lastUsedAtEpochMillis: Long?,
)
