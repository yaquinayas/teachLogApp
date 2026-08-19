package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class RefreshTokenRequestDtoTest {
    @Test
    fun serializesBackendContractFieldName() {
        val encoded = Json.encodeToString(RefreshTokenRequestDto("refresh-value"))

        assertEquals("{\"refresh_token\":\"refresh-value\"}", encoded)
    }
}
