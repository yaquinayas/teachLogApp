package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.data.remote.dto.FormDto
import co.edu.unicauca.teachlog.data.remote.dto.SubmitResponseDto

interface FormsRepository {
    suspend fun getTodayForm(): FormDto
    suspend fun submitResponse(
        formId: String,
        versionId: String,
        request: SubmitResponseDto,
    )
}
