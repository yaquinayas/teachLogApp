package co.edu.unicauca.teachlog.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class TeachingContextsResponseDto(
    val contexts: List<TeachingContextDto>,
)

@Serializable
data class TeachingContextDto(
    val id: String,
    val period: AcademicPeriodDto,
    val course: CourseDto,
    val group: AcademicGroupDto,
)

@Serializable
data class AcademicPeriodDto(
    val id: String,
    val code: String,
    val label: String,
    val start_date: String,
    val end_date: String,
)

@Serializable
data class CourseDto(
    val id: String,
    val code: String,
    val name: String,
)

@Serializable
data class AcademicGroupDto(
    val id: String,
    val code: String,
    val name: String,
)
