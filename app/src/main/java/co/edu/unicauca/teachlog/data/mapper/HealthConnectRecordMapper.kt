package co.edu.unicauca.teachlog.data.mapper

import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.Metadata
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationDto
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

object HealthConnectRecordMapper {
    fun heartRate(record: HeartRateRecord): HealthOperationDto = HealthOperationDto(
        operation = "UPSERT",
        dataType = "HEART_RATE",
        record = commonRecord(
            metadata = record.metadata,
            startTime = record.startTime,
            endTime = record.endTime,
            startZoneOffset = record.startZoneOffset,
            endZoneOffset = record.endZoneOffset,
        ).withEntries(
            "samples" to buildJsonArray {
                record.samples.forEach { sample ->
                    add(buildJsonObject {
                        put("occurred_at", sample.time.toString())
                        put("beats_per_minute", sample.beatsPerMinute)
                    })
                }
            }
        ),
    )

    fun steps(record: StepsRecord): HealthOperationDto = HealthOperationDto(
        operation = "UPSERT",
        dataType = "STEPS",
        record = commonRecord(
            metadata = record.metadata,
            startTime = record.startTime,
            endTime = record.endTime,
            startZoneOffset = record.startZoneOffset,
            endZoneOffset = record.endZoneOffset,
        ).withEntries(
            "count" to JsonPrimitive(record.count)
        ),
    )

    fun deletion(dataType: String, recordId: String): HealthOperationDto = HealthOperationDto(
        operation = "DELETE",
        dataType = dataType,
        healthConnectRecordId = recordId,
    )

    private fun commonRecord(
        metadata: Metadata,
        startTime: java.time.Instant,
        endTime: java.time.Instant,
        startZoneOffset: java.time.ZoneOffset?,
        endZoneOffset: java.time.ZoneOffset?,
    ): JsonObject =
        buildJsonObject {
            put("health_connect_record_id", metadata.id)
            put("last_modified_at", metadata.lastModifiedTime.toString())
            putNullable("client_record_id", metadata.clientRecordId)
            metadata.clientRecordVersion?.let { put("client_record_version", it) }
                ?: put("client_record_version", JsonNull)
            put("start_at", startTime.toString())
            put("end_at", endTime.toString())
            startZoneOffset?.let { put("start_zone_offset_seconds", it.totalSeconds) }
                ?: put("start_zone_offset_seconds", JsonNull)
            endZoneOffset?.let { put("end_zone_offset_seconds", it.totalSeconds) }
                ?: put("end_zone_offset_seconds", JsonNull)
            put("data_origin", metadata.dataOrigin.packageName)
            put("recording_method", recordingMethod(metadata.recordingMethod))
            metadata.device?.let { device ->
                put("device", buildJsonObject {
                    putNullable("manufacturer", device.manufacturer)
                    putNullable("model", device.model)
                    put("type", device.type.toString())
                })
            } ?: put("device", JsonNull)
            put("additional_metadata", buildJsonObject {})
        }

    private fun recordingMethod(value: Int): String = when (value) {
        Metadata.RECORDING_METHOD_ACTIVELY_RECORDED -> "ACTIVELY_RECORDED"
        Metadata.RECORDING_METHOD_AUTOMATICALLY_RECORDED -> "AUTOMATICALLY_RECORDED"
        Metadata.RECORDING_METHOD_MANUAL_ENTRY -> "MANUAL_ENTRY"
        else -> "UNKNOWN"
    }

    private fun kotlinx.serialization.json.JsonObjectBuilder.putNullable(key: String, value: String?) {
        if (value == null) put(key, JsonNull) else put(key, value)
    }

    private fun JsonObject.withEntries(vararg entries: Pair<String, kotlinx.serialization.json.JsonElement>): JsonObject =
        JsonObject(this + entries)
}
