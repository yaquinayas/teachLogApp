package co.edu.unicauca.teachlog.data.mapper

import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import java.time.Instant
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

class PendingEventNetworkMapper(
    private val json: Json = Json,
) {
    fun map(event: PendingEventEntity): JsonObject {
        val payload = json.parseToJsonElement(event.payloadJson).jsonObject
        return buildJsonObject {
            payload.forEach { (key, value) -> put(key, value) }
            put("event_id", event.id)
            put("session_id", event.sessionId)
            put("device_id", event.deviceId)
            put("sequence_number", event.sequenceNumber)
            put("occurred_at", Instant.ofEpochMilli(event.occurredAtEpochMillis).toString())
            put("event_type", event.eventType)
        }
    }
}
