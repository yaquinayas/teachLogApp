package co.edu.unicauca.teachlog.domain.usecase

import co.edu.unicauca.teachlog.data.remote.dto.SubmitResponseDto
import co.edu.unicauca.teachlog.domain.repository.FormsRepository

class SubmitResponseUseCase (
    private val repository: FormsRepository
){
    suspend operator fun invoke (request: SubmitResponseDto){
        repository.submitResponse(request)
    }
}