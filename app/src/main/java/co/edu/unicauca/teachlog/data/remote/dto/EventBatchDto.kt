package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class EventBatchRequestDto(
    val events: List<JsonObject>,
)

@Serializable
data class EventBatchResponseDto(
    val accepted: List<String> = emptyList(),
    val ignored: List<String> = emptyList(),
    val rejected: List<RejectedEventDto> = emptyList(),
)

@Serializable
data class RejectedEventDto(
    val event_id: String,
    val reason: String,
)
