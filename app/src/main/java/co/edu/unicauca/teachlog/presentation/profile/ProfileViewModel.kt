package co.edu.unicauca.teachlog.presentation.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.core.auth.JwtClaimsReader
import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import co.edu.unicauca.teachlog.domain.repository.EventSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.EventSyncRepository
import co.edu.unicauca.teachlog.domain.repository.HealthSyncScheduler
import co.edu.unicauca.teachlog.domain.repository.HealthSyncStatusRepository
import co.edu.unicauca.teachlog.core.datastore.ReminderDataStore
import co.edu.unicauca.teachlog.domain.repository.DailyReminderScheduler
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
    private val reminderDataStore: ReminderDataStore,
    private val reminderScheduler: DailyReminderScheduler,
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
            teacherId?.let(::observeReminderSettings)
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

    private fun observeReminderSettings(teacherId: String) {
        viewModelScope.launch {
            reminderDataStore.observe(teacherId).collect { settings ->
                _state.update {
                    it.copy(
                        reminderEnabled = settings.enabled,
                        reminderHour = settings.hour,
                        reminderMinute = settings.minute,
                    )
                }
                if (settings.enabled) {
                    reminderScheduler.schedule(teacherId, settings.hour, settings.minute)
                }
            }
        }
    }

    fun setReminderEnabled(enabled: Boolean) {
        val teacher = teacherId ?: return
        viewModelScope.launch {
            reminderDataStore.setEnabled(teacher, enabled)
            if (enabled) {
                val state = _state.value
                reminderScheduler.schedule(teacher, state.reminderHour, state.reminderMinute)
            } else {
                reminderScheduler.cancel(teacher)
            }
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        val teacher = teacherId ?: return
        viewModelScope.launch {
            reminderDataStore.setTime(teacher, hour, minute)
            if (_state.value.reminderEnabled) reminderScheduler.schedule(teacher, hour, minute)
        }
    }

    fun showNotificationPermissionDenied() {
        _state.update { it.copy(message = "Activa las notificaciones de TeachLog para usar el recordatorio.") }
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
                reminderScheduler.cancel(teacher)
            }
            clearCredentials()
            _state.update { it.copy(isLoggingOut = false) }
            onLoggedOut()
        }
    }

}
