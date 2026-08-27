package co.edu.unicauca.teachlog.data.mapper

import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationDto
import co.edu.unicauca.teachlog.data.remote.dto.HealthOperationResultDto
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HealthBatchResponseValidatorTest {
    private val operation = HealthOperationDto(
        operation = "UPSERT",
        dataType = "STEPS",
        record = buildJsonObject { put("health_connect_record_id", "record-1") },
    )

    @Test
    fun `accepts exact confirmed response`() {
        assertTrue(
            HealthBatchResponseValidator.isValid(
                listOf(operation),
                listOf(HealthOperationResultDto(0, "STEPS", "record-1", "ACCEPTED")),
            )
        )
    }

    @Test
    fun `rejects mismatched record or status`() {
        assertFalse(
            HealthBatchResponseValidator.isValid(
                listOf(operation),
                listOf(HealthOperationResultDto(0, "STEPS", "other", "ACCEPTED")),
            )
        )
        assertFalse(
            HealthBatchResponseValidator.isValid(
                listOf(operation),
                listOf(HealthOperationResultDto(0, "STEPS", "record-1", "ERROR")),
            )
        )
    }

    @Test
    fun `rejects missing result`() {
        assertFalse(HealthBatchResponseValidator.isValid(listOf(operation), emptyList()))
    }
}
