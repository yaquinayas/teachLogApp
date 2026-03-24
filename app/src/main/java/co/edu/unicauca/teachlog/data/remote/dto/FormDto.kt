package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class FormDto (
    val id: String,
    val form_id: String,
    val version: Int,
    val structure: FormStructure
)

@Serializable
data class FormStructure(
    val components: List<ComponentDto>
)
@Serializable
data class ComponentDto(
    val key: String,
    val label: String,
    val type: String,
    val input: Boolean? = null,
    val data: ComponentData? = null
)
@Serializable
data class ComponentData(
    val values: List<OptionDto>? = null
)
@Serializable
data class OptionDto(
    val label: String,
    val value: String
)