package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ActivitySuggestionRequestDto(
    val teaching_context_id: String,
    val category_id: String,
    val proposed_name: String,
    val proposed_description: String?,
)

@Serializable
data class ActivitySuggestionUpdateRequestDto(
    val proposed_name: String,
    val proposed_description: String?,
)

@Serializable
data class ActivitySuggestionDto(
    val id: String,
    val teacher_id: String,
    val teaching_context_id: String,
    val category: ActivityTaxonomyDto,
    val model: ActivityTaxonomyDto,
    val proposed_name: String,
    val proposed_description: String?,
    val status: String,
    val review_comment: String?,
    val reviewed_at: String?,
    val reviewed_by: String?,
    val created_activity_definition_id: String?,
    val created_at: String,
    val updated_at: String,
)
