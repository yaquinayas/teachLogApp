package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.TeachingContext

interface TeachingContextRepository {
    suspend fun getCachedSelectableContexts(teacherId: String): List<TeachingContext>
    suspend fun getCacheLastUpdatedAt(teacherId: String): Long?
    suspend fun getSelectableContexts(teacherId: String): List<TeachingContext>
}
