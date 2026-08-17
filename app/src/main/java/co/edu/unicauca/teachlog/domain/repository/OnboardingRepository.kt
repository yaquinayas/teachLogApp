package co.edu.unicauca.teachlog.domain.repository

import co.edu.unicauca.teachlog.domain.model.OnboardingStatus

interface OnboardingRepository {
    suspend fun getStatus(): OnboardingStatus
    suspend fun markFormSubmitted()
    suspend fun complete(): OnboardingStatus
}
