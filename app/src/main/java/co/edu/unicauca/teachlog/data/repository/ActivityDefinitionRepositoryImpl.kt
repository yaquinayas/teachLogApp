package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.ActivityDefinitionEntity
import co.edu.unicauca.teachlog.data.remote.api.ActivityDefinitionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivityDefinitionDto
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.repository.ActivityDefinitionRepository
import java.time.Clock
import java.time.Instant
import java.util.UUID

class ActivityDefinitionRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: ActivityDefinitionsApi,
    private val clock: Clock = Clock.systemUTC(),
) : ActivityDefinitionRepository {
    override suspend fun loadPage(
        teacherId: String,
        search: String,
        offset: Int,
    ): List<ActivityDefinition> {
        require(offset >= 0) { "Offset cannot be negative" }
        val normalizedSearch = search.trim()
        val remoteSearch = normalizedSearch.takeIf { it.length >= MIN_SEARCH_LENGTH }

        return runCatching {
            api.getDefinitions(search = remoteSearch, limit = PAGE_SIZE, offset = offset)
                .also { definitions ->
                    val previousUsage = if (definitions.isEmpty()) {
                        emptyMap()
                    } else {
                        database.activityDefinitionDao()
                            .getByIds(teacherId, definitions.map { it.id })
                            .associate { it.id to it.lastUsedAtEpochMillis }
                    }
                    database.activityDefinitionDao().upsertAll(
                        definitions.map {
                            it.toEntity(
                                teacherId = teacherId,
                                cachedAtEpochMillis = clock.millis(),
                                lastUsedAtEpochMillis = previousUsage[it.id],
                            )
                        }
                    )
                }
                .map { it.toDomain() }
        }.getOrElse {
            database.activityDefinitionDao().getActivePage(
                teacherId = teacherId,
                search = normalizedSearch.takeIf { it.length >= MIN_SEARCH_LENGTH }.orEmpty(),
                limit = PAGE_SIZE,
                offset = offset,
            ).map { it.toDomain() }
        }
    }

    override suspend fun getRecent(teacherId: String): List<ActivityDefinition> =
        database.activityDefinitionDao().getRecent(teacherId, RECENT_LIMIT)
            .map { it.toDomain() }

    override suspend fun markUsed(teacherId: String, definitionId: String, usedAt: Instant) {
        database.activityDefinitionDao().markUsed(teacherId, definitionId, usedAt.toEpochMilli())
    }

    private fun ActivityDefinitionDto.toEntity(
        teacherId: String,
        cachedAtEpochMillis: Long,
        lastUsedAtEpochMillis: Long?,
    ) = ActivityDefinitionEntity(
        teacherId = teacherId,
        id = id,
        code = code,
        name = name,
        description = description,
        isActive = active,
        updatedAt = updated_at,
        cachedAtEpochMillis = cachedAtEpochMillis,
        lastUsedAtEpochMillis = lastUsedAtEpochMillis,
    )

    private fun ActivityDefinitionDto.toDomain() = ActivityDefinition(
        id = UUID.fromString(id),
        code = code,
        name = name,
        description = description,
        isActive = active,
    )

    private fun ActivityDefinitionEntity.toDomain() = ActivityDefinition(
        id = UUID.fromString(id),
        code = code,
        name = name,
        description = description,
        isActive = isActive,
    )

    private companion object {
        const val PAGE_SIZE = 20
        const val RECENT_LIMIT = 5
        const val MIN_SEARCH_LENGTH = 2
    }
}
