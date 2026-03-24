package co.edu.unicauca.teachlog.domain.usecase

import co.edu.unicauca.teachlog.domain.repository.FormsRepository

class GetTodayFormUseCase(
    private val repository: FormsRepository
) {
    suspend operator fun invoke() = repository.getTodayForm()
}