package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.ActivityDefinition
import java.time.Instant

interface ActivityDefinitionRepository {
    suspend fun loadPage(
        teacherId: String,
        search: String = "",
        offset: Int = 0,
    ): List<ActivityDefinition>

    suspend fun getRecent(teacherId: String): List<ActivityDefinition>

    suspend fun markUsed(
        teacherId: String,
        definitionId: String,
        usedAt: Instant,
    )
}
