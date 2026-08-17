package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class OnboardingDto(
    val teacher_id: String,
    val status: String,
    val completed_at: String?,
    val created_at: String,
    val updated_at: String,
)

@Serializable
data class UpdateOnboardingRequestDto(
    val status: String,
)
