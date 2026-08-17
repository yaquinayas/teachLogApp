package co.edu.unicauca.teachlog.core.auth

import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

class JwtClaimsReader(
    private val json: Json = Json,
) {
    fun subject(token: String): String? = runCatching {
        val payload = token.split('.').getOrNull(1) ?: return null
        val decoded = String(Base64.getUrlDecoder().decode(payload), Charsets.UTF_8)
        json.parseToJsonElement(decoded).jsonObject[SUBJECT_CLAIM]?.jsonPrimitive?.content
    }.getOrNull()

    private companion object {
        const val SUBJECT_CLAIM = "sub"
    }
}
