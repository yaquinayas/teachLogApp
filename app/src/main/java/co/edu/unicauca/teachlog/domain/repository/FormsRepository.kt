package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.data.remote.dto.FormDto

interface FormsRepository {
    suspend fun getTodayForm(): FormDto
}