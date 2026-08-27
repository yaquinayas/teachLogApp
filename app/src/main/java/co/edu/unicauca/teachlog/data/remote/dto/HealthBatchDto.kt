package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class HealthBatchRequestDto(val operations: List<HealthOperationDto>)

@Serializable
data class HealthOperationDto(
    val operation: String,
    @SerialName("data_type") val dataType: String,
    val record: JsonObject? = null,
    @SerialName("health_connect_record_id") val healthConnectRecordId: String? = null,
)

@Serializable
data class HealthBatchResponseDto(val results: List<HealthOperationResultDto>)

@Serializable
data class HealthOperationResultDto(
    @SerialName("operation_index") val operationIndex: Int,
    @SerialName("data_type") val dataType: String,
    @SerialName("health_connect_record_id") val healthConnectRecordId: String,
    val status: String,
)

@Serializable
data class HealthBatchErrorDto(
    val code: String,
    val error: String,
    @SerialName("operation_index") val operationIndex: Int? = null,
    @SerialName("data_type") val dataType: String? = null,
    @SerialName("health_connect_record_id") val healthConnectRecordId: String? = null,
)
