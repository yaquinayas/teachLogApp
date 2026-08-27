package co.edu.unicauca.teachlog.data.mapper

import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Device
import androidx.health.connect.client.records.metadata.Metadata
import java.time.Instant
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class HealthConnectRecordMapperTest {
    private val start = Instant.parse("2026-08-26T14:00:00Z")
    private val end = Instant.parse("2026-08-26T14:05:00Z")
    private val metadata = Metadata.autoRecorded(
        device = Device(
            manufacturer = "Amazfit",
            model = "GTR",
            type = Device.TYPE_WATCH,
        )
    )

    @Test
    fun `heart rate keeps one record with ordered samples`() {
        val record = HeartRateRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.ofHours(-5),
            endTime = end,
            endZoneOffset = ZoneOffset.ofHours(-5),
            samples = listOf(
                HeartRateRecord.Sample(start.plusSeconds(30), 78),
                HeartRateRecord.Sample(start.plusSeconds(60), 80),
            ),
            metadata = metadata,
        )

        val operation = HealthConnectRecordMapper.heartRate(record)

        assertEquals("UPSERT", operation.operation)
        assertEquals("HEART_RATE", operation.dataType)
        val samples = requireNotNull(operation.record)["samples"]!!.jsonArray
        assertEquals(2, samples.size)
        assertEquals(78L, samples[0].jsonObject["beats_per_minute"]!!.jsonPrimitive.content.toLong())
        assertEquals(80L, samples[1].jsonObject["beats_per_minute"]!!.jsonPrimitive.content.toLong())
    }

    @Test
    fun `steps keeps raw interval count`() {
        val record = StepsRecord(
            startTime = start,
            startZoneOffset = ZoneOffset.UTC,
            endTime = end,
            endZoneOffset = ZoneOffset.UTC,
            count = 842,
            metadata = metadata,
        )

        val operation = HealthConnectRecordMapper.steps(record)

        assertEquals("STEPS", operation.dataType)
        assertEquals("842", operation.record?.get("count").toString())
    }

    @Test
    fun `deletion contains no record payload`() {
        val operation = HealthConnectRecordMapper.deletion("HEART_RATE", "record-1")

        assertEquals("DELETE", operation.operation)
        assertEquals("record-1", operation.healthConnectRecordId)
        assertNull(operation.record)
    }

    @Test
    fun `recording methods use stable contract names`() {
        val cases = listOf(
            Metadata.activelyRecorded(device = Device(Device.TYPE_UNKNOWN)) to "ACTIVELY_RECORDED",
            Metadata.autoRecorded(device = Device(Device.TYPE_UNKNOWN)) to "AUTOMATICALLY_RECORDED",
            Metadata.manualEntry() to "MANUAL_ENTRY",
            Metadata.unknownRecordingMethod() to "UNKNOWN",
        )

        cases.forEach { (caseMetadata, expected) ->
            val operation = HealthConnectRecordMapper.steps(steps(caseMetadata))
            assertEquals(expected, operation.record?.get("recording_method")?.jsonPrimitive?.content)
        }
    }

    @Test
    fun `null device and offsets remain explicit nulls`() {
        val operation = HealthConnectRecordMapper.steps(
            StepsRecord(start, null, end, null, 1, Metadata.manualEntry())
        )

        assertEquals("null", operation.record?.get("device").toString())
        assertEquals("null", operation.record?.get("start_zone_offset_seconds").toString())
        assertEquals("null", operation.record?.get("end_zone_offset_seconds").toString())
    }

    @Test
    fun `device type uses stable nominal representation`() {
        val cases = listOf(
            Device.TYPE_WATCH to "WATCH",
            Device.TYPE_PHONE to "PHONE",
            Device.TYPE_FITNESS_BAND to "FITNESS_BAND",
            Device.TYPE_CHEST_STRAP to "CHEST_STRAP",
            Device.TYPE_UNKNOWN to "UNKNOWN",
        )

        cases.forEach { (type, expected) ->
            assertEquals(expected, HealthConnectRecordMapper.deviceType(type))
        }
    }

    private fun steps(caseMetadata: Metadata) = StepsRecord(
        startTime = start,
        startZoneOffset = ZoneOffset.UTC,
        endTime = end,
        endZoneOffset = ZoneOffset.UTC,
        count = 1,
        metadata = caseMetadata,
    )
}
