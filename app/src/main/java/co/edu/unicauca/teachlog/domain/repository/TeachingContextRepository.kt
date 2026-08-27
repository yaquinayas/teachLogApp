package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.TeachingContext

interface TeachingContextRepository {
    suspend fun getSelectableContexts(teacherId: String): List<TeachingContext>
}
