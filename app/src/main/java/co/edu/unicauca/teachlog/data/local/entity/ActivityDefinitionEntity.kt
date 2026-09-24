package co.edu.unicauca.teachlog.data.local.entity

import androidx.room.Entity
import androidx.room.Index

@Entity(
    tableName = "activity_definitions",
    primaryKeys = ["teacherId", "teachingContextId", "id"],
    indices = [
        Index(value = ["teacherId", "teachingContextId", "isActive", "name"]),
        Index(value = ["teacherId", "teachingContextId", "lastUsedAtEpochMillis"]),
    ],
)
data class ActivityDefinitionEntity(
    val teacherId: String,
    val teachingContextId: String,
    val id: String,
    val code: String,
    val name: String,
    val description: String?,
    val isActive: Boolean,
    val updatedAt: String,
    val cachedAtEpochMillis: Long,
    val lastUsedAtEpochMillis: Long?,
    val modelId: String?,
    val modelCode: String?,
    val modelName: String?,
    val categoryId: String?,
    val categoryCode: String?,
    val categoryName: String?,
    val categorySortOrder: Int?,
)
