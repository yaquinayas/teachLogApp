package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class SubmitResponseDto(
    val form_id: String,
    val version: Int,
    val data: Map<String,String>,
    val metadata: MetadataDto
)

@Serializable
data class MetadataDto(
    val session_id: String,
    val device: String
)