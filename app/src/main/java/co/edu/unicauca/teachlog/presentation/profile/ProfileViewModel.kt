package co.edu.unicauca.teachlog.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.core.auth.JwtClaimsReader
import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.EventSyncRepository
import co.edu.unicauca.teachlog.domain.repository.HealthSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.HealthSyncStatusRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val tokenProvider: suspend () -> String?,
    private val clearCredentials: suspend () -> Unit,
    private val onboardingStatusProvider: suspend () -> OnboardingStatus,
    private val eventSyncRepository: EventSyncRepository,
    private val healthSyncStatusRepository: HealthSyncStatusRepository,
    private val eventSyncScheduler: EventSyncScheduler,
    private val healthSyncScheduler: HealthSyncScheduler,
    private val claimsReader: JwtClaimsReader = JwtClaimsReader(),
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileState())
    val state: StateFlow<ProfileState> = _state
    private var teacherId: String? = null

    init {
        viewModelScope.launch {
            val token = tokenProvider()
            teacherId = token?.let(claimsReader::subject)
            teacherId?.let(::observeSyncStatus)
            val onboarding = runCatching { onboardingStatusProvider() }.getOrNull()
            _state.update {
                it.copy(
                    email = token?.let(claimsReader::email),
                    onboardingStatus = onboarding,
                    isLoading = false,
                )
            }
        }
    }

    private fun observeSyncStatus(teacherId: String) {
        viewModelScope.launch {
            eventSyncRepository.observeLocalStatus(teacherId).collect { status ->
                _state.update {
                    it.copy(
                        eventPendingCount = status.pendingCount,
                        eventErrorCount = status.errorCount,
                        eventLastSuccessfulSyncEpochMillis = status.lastSuccessfulSyncEpochMillis,
                    )
                }
            }
        }
        viewModelScope.launch {
            healthSyncStatusRepository.observe(teacherId).collect { status ->
                _state.update {
                    it.copy(
                        healthPendingCount = status.pendingCount,
                        healthBlockedCount = status.blockedCount,
                    )
                }
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        if (_state.value.isLoggingOut) return
        viewModelScope.launch {
            _state.update { it.copy(isLoggingOut = true, message = null) }
            val teacher = teacherId
            if (teacher != null) {
                eventSyncScheduler.cancelSync(teacher)
                healthSyncScheduler.cancel(teacher)
            }
            clearCredentials()
            _state.update { it.copy(isLoggingOut = false) }
            onLoggedOut()
        }
    }

}
