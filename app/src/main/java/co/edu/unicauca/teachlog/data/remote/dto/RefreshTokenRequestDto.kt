package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class RefreshTokenRequestDto(
    val refresh_token: String,
)
