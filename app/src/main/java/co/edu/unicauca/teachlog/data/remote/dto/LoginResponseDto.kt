package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class LoginResponseDto (
    val access_token: String,
    val refresh_token: String,
    val token_type: String,
    val expires_in: Long,
)
