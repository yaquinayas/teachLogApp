package co.edu.unicauca.teachlog.data.mapper

import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationResultDto

object HealthBatchResponseValidator {
    private val acceptedStatuses = setOf("ACCEPTED", "UPDATED", "IGNORED", "DELETED")

    fun isValid(
        operations: List<HealthOperationDto>,
        results: List<HealthOperationResultDto>,
    ): Boolean {
        if (operations.size != results.size) return false
        return operations.indices.all { index ->
            val operation = operations[index]
            val result = results[index]
            result.operationIndex == index &&
                result.dataType == operation.dataType &&
                result.healthConnectRecordId == operation.recordId() &&
                result.status in acceptedStatuses
        }
    }

    private fun HealthOperationDto.recordId(): String? = healthConnectRecordId
        ?: record?.get("health_connect_record_id")?.toString()?.trim('"')
}
