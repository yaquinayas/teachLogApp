package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.local.TeachLogDatabase
import co.edu.unicauca.teachlog.data.local.entity.ActivityDefinitionEntity
import co.edu.unicauca.teachlog.data.remote.api.ActivityDefinitionsApi
import co.edu.unicauca.teachlog.data.remote.dto.ActivityDefinitionDto
import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import co.edu.unicauca.teachlog.domain.model.ActivityTaxonomyReference
import co.edu.unicauca.teachlog.domain.repository.ActivityDefinitionRepository
import java.time.Clock
import java.time.Instant
import java.util.UUID

class ActivityDefinitionRepositoryImpl(
    private val database: TeachLogDatabase,
    private val api: ActivityDefinitionsApi,
    private val clock: Clock = Clock.systemUTC(),
) : ActivityDefinitionRepository {
    override suspend fun getCachedPage(
        teacherId: String,
        search: String,
        offset: Int,
        teachingContextId: String?,
    ): List<ActivityDefinition> {
        require(offset >= 0) { "Offset cannot be negative" }
        val normalizedSearch = search.trim()
        return database.activityDefinitionDao().getActivePage(
            teacherId = teacherId,
            teachingContextId = teachingContextId.orEmpty(),
            search = normalizedSearch.takeIf { it.length >= MIN_SEARCH_LENGTH }.orEmpty(),
            limit = PAGE_SIZE,
            offset = offset,
        ).map { it.toDomain() }
    }

    override suspend fun getCacheLastUpdatedAt(
        teacherId: String,
        teachingContextId: String?,
    ): Long? = database.activityDefinitionDao().getLastCachedAt(
        teacherId,
        teachingContextId.orEmpty(),
    )

    override suspend fun loadPage(
        teacherId: String,
        search: String,
        offset: Int,
        teachingContextId: String?,
    ): List<ActivityDefinition> {
        require(offset >= 0) { "Offset cannot be negative" }
        val normalizedSearch = search.trim()
        val remoteSearch = normalizedSearch.takeIf { it.length >= MIN_SEARCH_LENGTH }

        return runCatching {
            val definitions = if (teachingContextId == null) {
                api.getDefinitions(search = remoteSearch, limit = PAGE_SIZE, offset = offset)
            } else {
                api.getContextualDefinitions(
                    teachingContextId = teachingContextId,
                    search = remoteSearch,
                    limit = PAGE_SIZE,
                    offset = offset,
                ).items
            }
            definitions
                .also { definitions ->
                    val previousUsage = if (definitions.isEmpty()) {
                        emptyMap()
                    } else {
                        database.activityDefinitionDao()
                            .getByIds(
                                teacherId,
                                teachingContextId.orEmpty(),
                                definitions.map { it.id },
                            )
                            .associate { it.id to it.lastUsedAtEpochMillis }
                    }
                    database.activityDefinitionDao().upsertAll(
                        definitions.map {
                            it.toEntity(
                                teacherId = teacherId,
                                teachingContextId = teachingContextId.orEmpty(),
                                cachedAtEpochMillis = clock.millis(),
                                lastUsedAtEpochMillis = previousUsage[it.id],
                            )
                        }
                    )
                }
                .map { definition ->
                    definition.toDomain().copy(
                        teachingContextId = teachingContextId?.let(UUID::fromString)
                    )
                }
        }.getOrElse { getCachedPage(teacherId, normalizedSearch, offset, teachingContextId) }
    }

    override suspend fun getRecent(
        teacherId: String,
        teachingContextId: String?,
    ): List<ActivityDefinition> =
        database.activityDefinitionDao().getRecent(
            teacherId,
            teachingContextId.orEmpty(),
            RECENT_LIMIT,
        )
            .map { it.toDomain() }

    override suspend fun markUsed(
        teacherId: String,
        definitionId: String,
        usedAt: Instant,
        teachingContextId: String?,
    ) {
        database.activityDefinitionDao().markUsed(
            teacherId,
            teachingContextId.orEmpty(),
            definitionId,
            usedAt.toEpochMilli(),
        )
    }

    private fun ActivityDefinitionDto.toEntity(
        teacherId: String,
        teachingContextId: String,
        cachedAtEpochMillis: Long,
        lastUsedAtEpochMillis: Long?,
    ) = ActivityDefinitionEntity(
        teacherId = teacherId,
        teachingContextId = teachingContextId,
        id = id,
        code = code,
        name = name,
        description = description,
        isActive = active,
        updatedAt = updated_at,
        cachedAtEpochMillis = cachedAtEpochMillis,
        lastUsedAtEpochMillis = lastUsedAtEpochMillis,
        modelId = model?.id,
        modelCode = model?.code,
        modelName = model?.name,
        categoryId = category?.id,
        categoryCode = category?.code,
        categoryName = category?.name,
        categorySortOrder = category?.sort_order,
    )

    private fun ActivityDefinitionDto.toDomain() = ActivityDefinition(
        id = UUID.fromString(id),
        code = code,
        name = name,
        description = description,
        isActive = active,
        model = model?.let {
            ActivityTaxonomyReference(UUID.fromString(it.id), it.code, it.name, it.sort_order)
        },
        category = category?.let {
            ActivityTaxonomyReference(UUID.fromString(it.id), it.code, it.name, it.sort_order)
        },
    )

    private fun ActivityDefinitionEntity.toDomain() = ActivityDefinition(
        id = UUID.fromString(id),
        code = code,
        name = name,
        description = description,
        isActive = isActive,
        teachingContextId = teachingContextId.takeIf(String::isNotEmpty)?.let(UUID::fromString),
        model = taxonomy(modelId, modelCode, modelName, null),
        category = taxonomy(categoryId, categoryCode, categoryName, categorySortOrder),
    )

    private fun taxonomy(
        id: String?,
        code: String?,
        name: String?,
        sortOrder: Int?,
    ): ActivityTaxonomyReference? =
        if (id != null && code != null && name != null) {
            ActivityTaxonomyReference(UUID.fromString(id), code, name, sortOrder)
        } else null

    private companion object {
        const val PAGE_SIZE = 20
        const val RECENT_LIMIT = 5
        const val MIN_SEARCH_LENGTH = 2
    }
}
