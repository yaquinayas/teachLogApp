package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.data.remote.api.FormsApi
import co.edu.unicauca.teachlog.data.remote.dto.FormDto
import co.edu.unicauca.teachlog.data.remote.dto.SubmitResponseDto
import co.edu.unicauca.teachlog.domain.repository.FormsRepository

class FormsRepositoryImpl(
    private val api: FormsApi
) : FormsRepository {
    override suspend fun getTodayForm() : FormDto {
        return api.getTodayForm()
    }

    override suspend fun submitResponse(request: SubmitResponseDto) {
        api.submitResponse(request)
    }
}