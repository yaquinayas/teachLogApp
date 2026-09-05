package co.edu.unicauca.teachlog.data.repository

import androidx.room.withTransaction
import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.TeachingContextEntity
import co.edu.unicauca.teachlog.data.remote.api.TeachingContextsApi
import co.edu.unicauca.teachlog.data.remote.dto.TeachingContextDto
import co.edu.unicauca.teachlog.domain.model.AcademicGroup
import co.edu.unicauca.teachlog.domain.model.AcademicPeriod
import co.edu.unicauca.teachlog.domain.model.Course
import co.edu.unicauca.teachlog.domain.model.TeachingContext
import co.edu.unicauca.teachlog.domain.repository.TeachingContextRepository
import java.time.Clock
import java.time.LocalDate
import java.util.UUID

class TeachingContextRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: TeachingContextsApi,
    private val clock: Clock = Clock.systemUTC(),
) : TeachingContextRepository {
    override suspend fun getCachedSelectableContexts(teacherId: String): List<TeachingContext> =
        database.teachingContextDao().getByTeacher(teacherId).map { it.toDomain() }

    override suspend fun getCacheLastUpdatedAt(teacherId: String): Long? =
        database.teachingContextDao().getLastCachedAt(teacherId)

    override suspend fun getSelectableContexts(teacherId: String): List<TeachingContext> =
        runCatching {
            val contexts = api.getTeachingContexts().contexts
            database.withTransaction {
                database.teachingContextDao().deleteByTeacher(teacherId)
                database.teachingContextDao().upsertAll(
                    contexts.map { it.toEntity(teacherId, clock.millis()) }
                )
            }
            contexts.map { it.toDomain() }
        }.getOrElse { getCachedSelectableContexts(teacherId) }

    private fun TeachingContextDto.toEntity(
        teacherId: String,
        cachedAtEpochMillis: Long,
    ) = TeachingContextEntity(
        teacherId = teacherId,
        id = id,
        periodId = period.id,
        periodCode = period.code,
        periodLabel = period.label,
        periodStartDate = period.start_date,
        periodEndDate = period.end_date,
        courseId = course.id,
        courseCode = course.code,
        courseName = course.name,
        groupId = group.id,
        groupCode = group.code,
        groupName = group.name,
        cachedAtEpochMillis = cachedAtEpochMillis,
    )

    private fun TeachingContextDto.toDomain() = TeachingContext(
        id = UUID.fromString(id),
        period = AcademicPeriod(
            id = UUID.fromString(period.id),
            code = period.code,
            label = period.label,
            startDate = LocalDate.parse(period.start_date),
            endDate = LocalDate.parse(period.end_date),
        ),
        course = Course(UUID.fromString(course.id), course.code, course.name),
        group = AcademicGroup(UUID.fromString(group.id), group.code, group.name),
    )

    private fun TeachingContextEntity.toDomain() = TeachingContext(
        id = UUID.fromString(id),
        period = AcademicPeriod(
            id = UUID.fromString(periodId),
            code = periodCode,
            label = periodLabel,
            startDate = LocalDate.parse(periodStartDate),
            endDate = LocalDate.parse(periodEndDate),
        ),
        course = Course(UUID.fromString(courseId), courseCode, courseName),
        group = AcademicGroup(UUID.fromString(groupId), groupCode, groupName),
    )
}
