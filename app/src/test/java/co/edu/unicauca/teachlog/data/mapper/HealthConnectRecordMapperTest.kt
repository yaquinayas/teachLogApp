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
}
