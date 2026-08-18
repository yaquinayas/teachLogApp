package co.edu.unicauca.teachlog.data.mapper

import co.edu.unicauca.teachlog.data.local.entity.PendingEventEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PendingEventNetworkMapperTest {
    @Test
    fun mapAddsContractFieldsWithoutTeacherId() {
        val event = PendingEventEntity(
            id = "event-1",
            teacherId = "teacher-1",
            sessionId = "session-1",
            deviceId = "device-1",
            sequenceNumber = 7,
            occurredAtEpochMillis = 1_787_491_800_000,
            eventType = "ActivityStarted",
            payloadJson = """{"segment_id":"segment-1","activity_definition_id":"activity-1"}""",
            batchId = null,
            syncState = "PENDING",
            attemptCount = 0,
            lastAttemptAtEpochMillis = null,
            lastError = null,
        )

        val json = PendingEventNetworkMapper().map(event)

        assertEquals("event-1", json["event_id"]?.toString()?.trim('"'))
        assertEquals("session-1", json["session_id"]?.toString()?.trim('"'))
        assertEquals("device-1", json["device_id"]?.toString()?.trim('"'))
        assertEquals("7", json["sequence_number"]?.toString())
        assertEquals("ActivityStarted", json["event_type"]?.toString()?.trim('"'))
        assertEquals("segment-1", json["segment_id"]?.toString()?.trim('"'))
        assertFalse(json.containsKey("teacher_id"))
    }
}
