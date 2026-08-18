package co.edu.unicauca.teachlog.presentation.profile

import co.edu.unicauca.teachlog.domain.model.OnboardingStatus

data class ProfileState(
    val email: String? = null,
    val onboardingStatus: OnboardingStatus? = null,
    val isLoading: Boolean = true,
    val isLoggingOut: Boolean = false,
    val message: String? = null,
)
