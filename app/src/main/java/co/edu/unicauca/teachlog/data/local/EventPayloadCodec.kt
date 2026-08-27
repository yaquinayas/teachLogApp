package co.edu.unicauca.teachlog.data.local

import co.edu.unicauca.teachlog.domain.model.ActivityEvent
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class EventPayloadCodec {
    fun eventType(event: ActivityEvent): String = when (event) {
        is ActivityEvent.SessionStarted -> "SessionStarted"
        is ActivityEvent.ActivityStarted -> "ActivityStarted"
        ActivityEvent.SessionPaused -> "SessionPaused"
        is ActivityEvent.SessionResumed -> "SessionResumed"
        ActivityEvent.SessionCompleted -> "SessionCompleted"
        is ActivityEvent.ActivityEdited -> "ActivityEdited"
        is ActivityEvent.ActivityDeleted -> "ActivityDeleted"
        is ActivityEvent.SessionEdited -> "SessionEdited"
        is ActivityEvent.SessionCancelled -> "SessionCancelled"
    }

    fun encode(event: ActivityEvent): String = payload(event).toString()

    private fun payload(event: ActivityEvent): JsonObject = buildJsonObject {
        when (event) {
            is ActivityEvent.SessionStarted -> {
                put("capture_mode", event.captureMode.name)
                event.teachingContextId?.let {
                    put("teaching_context_id", it.toString())
                }
            }
            is ActivityEvent.ActivityStarted -> {
                put("segment_id", event.segmentId.toString())
                put("activity_definition_id", event.activityDefinitionId.toString())
            }
            ActivityEvent.SessionPaused,
            ActivityEvent.SessionCompleted -> Unit
            is ActivityEvent.SessionResumed -> {
                put("segment_id", event.segmentId.toString())
                event.activityDefinitionId?.let {
                    put("activity_definition_id", it.toString())
                }
            }
            is ActivityEvent.ActivityEdited -> {
                put("segment_id", event.segmentId.toString())
                put("activity_definition_id", event.activityDefinitionId.toString())
                put("started_at", event.startedAt.toString())
                put("ended_at", event.endedAt.toString())
            }
            is ActivityEvent.ActivityDeleted -> {
                put("segment_id", event.segmentId.toString())
            }
            is ActivityEvent.SessionEdited -> {
                put("started_at", event.startedAt.toString())
                put("ended_at", event.endedAt.toString())
            }
            is ActivityEvent.SessionCancelled -> {
                event.reason?.let { put("reason", it) }
            }
        }
    }
}
