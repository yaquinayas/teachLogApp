package co.edu.unicauca.teachlog.domain.model

import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.util.UUID

data class AcademicPeriod(
    val id: UUID,
    val code: String,
    val label: String,
    val startDate: LocalDate,
    val endDate: LocalDate,
)

data class Course(
    val id: UUID,
    val code: String,
    val name: String,
)

data class AcademicGroup(
    val id: UUID,
    val code: String,
    val name: String,
)

data class TeachingContext(
    val id: UUID,
    val period: AcademicPeriod,
    val course: Course,
    val group: AcademicGroup,
) {
    fun contains(instant: Instant, zoneId: ZoneId): Boolean {
        val date = instant.atZone(zoneId).toLocalDate()
        return date >= period.startDate && date <= period.endDate
    }
}
