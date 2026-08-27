package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class ActivitySessionSummaryDto(
    val id: String,
    val teaching_context_id: String,
    val state: String,
    val capture_mode: String,
    val started_at: String,
    val ended_at: String?,
    val total_duration_seconds: Long,
    val segment_count: Int,
)

@Serializable
data class ActivitySessionDetailDto(
    val id: String,
    val teacher_id: String,
    val teaching_context_id: String,
    val period: AcademicPeriodDto? = null,
    val course: CourseDto? = null,
    val group: AcademicGroupDto? = null,
    val state: String,
    val capture_mode: String,
    val started_at: String,
    val ended_at: String?,
    val version: Long,
    val segments: List<ActivitySegmentDto> = emptyList(),
    val events: List<StoredActivityEventDto> = emptyList(),
)

@Serializable
data class ActivitySegmentDto(
    val id: String,
    val activity_definition_id: String,
    val activity_name: String?,
    val started_at: String,
    val ended_at: String?,
)

@Serializable
data class StoredActivityEventDto(
    val id: String,
    val device_id: String,
    val sequence_number: Long,
    val event_type: String,
    val occurred_at: String,
    val payload: JsonObject = JsonObject(emptyMap()),
)
