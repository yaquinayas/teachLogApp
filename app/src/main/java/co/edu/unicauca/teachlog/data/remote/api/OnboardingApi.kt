package co.edu.unicauca.teachlog.data.remote.api

import co.edu.unicauca.teachlog.data.remote.dto.OnboardingDto
import co.edu.unicauca.teachlog.data.remote.dto.UpdateOnboardingRequestDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH

interface OnboardingApi {
    @GET("users/me/onboarding")
    suspend fun getOnboarding(): OnboardingDto

    @PATCH("users/me/onboarding")
    suspend fun updateOnboarding(
        @Body request: UpdateOnboardingRequestDto,
    ): OnboardingDto
}
