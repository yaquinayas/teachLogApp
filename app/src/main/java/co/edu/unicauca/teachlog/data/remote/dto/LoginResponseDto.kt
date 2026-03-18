package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable


@Serializable
data class LoginResponseDto (
    val token: String
)
