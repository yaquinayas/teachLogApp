package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class LoginRequestDto(
   public final val email: String,
   public final val password: String
)