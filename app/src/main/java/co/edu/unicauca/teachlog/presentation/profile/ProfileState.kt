package co.edu.unicauca.teachlog.presentation.profile

import co.edu.unicauca.teachlog.domain.model.OnboardingStatus

data class ProfileState(
    val email: String? = null,
    val onboardingStatus: OnboardingStatus? = null,
    val isLoading: Boolean = true,
    val isLoggingOut: Boolean = false,
    val eventPendingCount: Int = 0,
    val eventErrorCount: Int = 0,
    val eventLastSuccessfulSyncEpochMillis: Long? = null,
    val healthPendingCount: Int = 0,
    val healthBlockedCount: Int = 0,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 18,
    val reminderMinute: Int = 0,
    val message: String? = null,
) {
    val hasSyncAttention: Boolean
        get() = eventPendingCount > 0 || eventErrorCount > 0 ||
            healthPendingCount > 0 || healthBlockedCount > 0

    val hasSyncError: Boolean
        get() = eventErrorCount > 0 || healthBlockedCount > 0
}
