package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import java.time.Instant

interface ActivityDefinitionRepository {
    suspend fun getCachedPage(
        teacherId: String,
        search: String = "",
        offset: Int = 0,
        teachingContextId: String? = null,
    ): List<ActivityDefinition>

    suspend fun getCacheLastUpdatedAt(
        teacherId: String,
        teachingContextId: String? = null,
    ): Long?

    suspend fun loadPage(
        teacherId: String,
        search: String = "",
        offset: Int = 0,
        teachingContextId: String? = null,
    ): List<ActivityDefinition>

    suspend fun getRecent(
        teacherId: String,
        teachingContextId: String? = null,
    ): List<ActivityDefinition>

    suspend fun markUsed(
        teacherId: String,
        definitionId: String,
        usedAt: Instant,
        teachingContextId: String? = null,
    )
}
