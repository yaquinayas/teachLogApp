package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ActivityDefinitionDto(
    val id: String,
    val code: String,
    val name: String,
    val description: String?,
    val active: Boolean,
    val updated_at: String,
)
