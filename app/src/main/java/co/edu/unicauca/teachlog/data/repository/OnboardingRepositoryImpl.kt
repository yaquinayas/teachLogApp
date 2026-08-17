package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.core.auth.JwtClaimsReader
import co.edu.unicauca.teachlog.core.datastore.OnboardingDataStore
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.data.remote.api.OnboardingApi
import co.edu.unicauca.teachlog.data.remote.dto.OnboardingDto
import co.edu.unicauca.teachlog.data.remote.dto.UpdateOnboardingRequestDto
import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import co.edu.unicauca.teachlog.domain.repository.OnboardingRepository

class OnboardingRepositoryImpl(
    private val api: OnboardingApi,
    private val tokenStore: TokenDataStore,
    private val onboardingStore: OnboardingDataStore,
    private val claimsReader: JwtClaimsReader,
) : OnboardingRepository {
    override suspend fun getStatus(): OnboardingStatus {
        val teacherId = tokenStore.getTokenOnce()?.let(claimsReader::subject)
        if (teacherId != null && onboardingStore.isCompleted(teacherId)) {
            return OnboardingStatus.COMPLETED
        }
        if (teacherId != null && onboardingStore.isFormSubmitted(teacherId)) {
            return complete()
        }

        return api.getOnboarding().toDomainAndCache()
    }

    override suspend fun markFormSubmitted() {
        val teacherId = requireNotNull(
            tokenStore.getTokenOnce()?.let(claimsReader::subject)
        ) { "Authenticated teacher id is required" }
        onboardingStore.setFormSubmitted(teacherId)
    }

    override suspend fun complete(): OnboardingStatus =
        api.updateOnboarding(UpdateOnboardingRequestDto(status = "Completed"))
            .toDomainAndCache()

    private suspend fun OnboardingDto.toDomainAndCache(): OnboardingStatus {
        val status = when (status) {
            "Pending" -> OnboardingStatus.PENDING
            "Completed" -> OnboardingStatus.COMPLETED
            else -> error("Unknown onboarding status: $status")
        }
        if (status == OnboardingStatus.COMPLETED) {
            onboardingStore.setCompleted(teacher_id)
        }
        return status
    }
}
