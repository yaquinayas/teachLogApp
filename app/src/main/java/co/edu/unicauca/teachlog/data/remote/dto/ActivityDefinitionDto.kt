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
    val model: ActivityTaxonomyDto? = null,
    val category: ActivityTaxonomyDto? = null,
)

@Serializable
data class ActivityTaxonomyDto(
    val id: String,
    val code: String,
    val name: String,
    val sort_order: Int? = null,
)

@Serializable
data class ContextualActivityDefinitionsPageDto(
    val items: List<ActivityDefinitionDto>,
    val limit: Int,
    val offset: Int,
)
