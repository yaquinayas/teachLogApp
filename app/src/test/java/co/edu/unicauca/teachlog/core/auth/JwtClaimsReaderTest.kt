package co.edu.unicauca.teachlog.core.auth

import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class JwtClaimsReaderTest {
    private val reader = JwtClaimsReader()

    @Test
    fun `reads subject from jwt payload`() {
        val payload = Base64.getUrlEncoder().withoutPadding()
            .encodeToString("{\"sub\":\"teacher-123\",\"email\":\"teacher@example.com\"}".toByteArray())

        assertEquals("teacher-123", reader.subject("header.$payload.signature"))
        assertEquals("teacher@example.com", reader.email("header.$payload.signature"))
    }

    @Test
    fun `returns null for invalid jwt`() {
        assertNull(reader.subject("invalid-token"))
    }
}
