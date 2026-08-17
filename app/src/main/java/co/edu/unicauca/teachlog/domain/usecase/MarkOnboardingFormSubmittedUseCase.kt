package co.edu.unicauca.teachlog.domain.usecase

import co.edu.unicauca.teachlog.domain.repository.OnboardingRepository

class MarkOnboardingFormSubmittedUseCase(
    private val repository: OnboardingRepository,
) {
    suspend operator fun invoke() = repository.markFormSubmitted()
}
