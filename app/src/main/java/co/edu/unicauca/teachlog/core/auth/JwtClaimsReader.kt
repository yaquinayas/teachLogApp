package co.edu.unicauca.teachlog.core.auth

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwtClaimsReader(
    private val json: Json = Json,
) {
    fun subject(token: String): String? = runCatching {
        claim(token, SUBJECT_CLAIM)
    }.getOrNull()

    fun email(token: String): String? = runCatching {
        claim(token, EMAIL_CLAIM)
    }.getOrNull()

    private fun claim(token: String, name: String): String? {
        val payload = token.split('.').getOrNull(1) ?: return null
        val decoded = String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8)
        return json.parseToJsonElement(decoded).jsonObject[name]?.jsonPrimitive?.content
    }

    private companion object {
        const val SUBJECT_CLAIM = "sub"
        const val EMAIL_CLAIM = "email"
    }
}
