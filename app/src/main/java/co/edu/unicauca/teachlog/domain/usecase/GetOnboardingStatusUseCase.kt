package co.edu.unicauca.teachlog.domain.usecase

import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import co.edu.unicauca.teachlog.domain.repository.OnboardingRepository

class GetOnboardingStatusUseCase(
    private val repository: OnboardingRepository,
) {
    suspend operator fun invoke(): OnboardingStatus = repository.getStatus()
}
