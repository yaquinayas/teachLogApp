package co.edu.unicauca.teachlog.presentation.health

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.core.datastore.HealthConnectDataStore
import co.edu.unicauca.teachlog.domain.model.HealthConnectAvailability
import co.edu.unicauca.teachlog.domain.repository.HealthConnectRepository
import co.edu.unicauca.teachlog.domain.repository.HealthSyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HealthConnectViewModel(
    private val teacherIdProvider: suspend () -> String?,
    private val repository: HealthConnectRepository,
    private val dataStore: HealthConnectDataStore,
    private val syncScheduler: HealthSyncScheduler,
) : ViewModel() {
    private val _state = MutableStateFlow(HealthConnectState())
    val state: StateFlow<HealthConnectState> = _state
    private var teacherId: String? = null
    private var schedulerInitialized = false

    init { refresh() }

    fun refresh() {
        viewModelScope.launch {
            val teacher = teacherId ?: teacherIdProvider()?.also { teacherId = it }
            if (teacher == null) {
                _state.update { it.copy(isLoading = false, message = "No existe una sesión autenticada.") }
                return@launch
            }
            val enabled = dataStore.isEnabled(teacher)
            runCatching { repository.getAccess() }
                .onSuccess { access ->
                    if (enabled && !schedulerInitialized) {
                        syncScheduler.schedule(teacher)
                        schedulerInitialized = true
                    }
                    _state.value = HealthConnectState(
                        isLoading = false,
                        isEnabled = enabled,
                        access = access,
                    )
                }
                .onFailure {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            isEnabled = enabled,
                            message = "No fue posible consultar Health Connect.",
                        )
                    }
                }
        }
    }

    fun setEnabled(enabled: Boolean, requestPermissions: (Set<String>) -> Unit) {
        if (enabled && _state.value.access.availability != HealthConnectAvailability.AVAILABLE) {
            _state.update { it.copy(message = "Health Connect no está disponible en este dispositivo.") }
            return
        }
        viewModelScope.launch {
            val teacher = teacherId ?: return@launch
            dataStore.setEnabled(teacher, enabled)
            if (enabled) {
                syncScheduler.schedule(teacher)
                schedulerInitialized = true
            } else {
                syncScheduler.cancel(teacher)
                schedulerInitialized = false
            }
            _state.update { it.copy(isEnabled = enabled, message = null) }
            if (enabled) {
                val access = _state.value.access
                if (!access.heartRateGranted || !access.stepsGranted ||
                    (access.backgroundReadAvailable && !access.backgroundReadGranted)
                ) {
                    requestPermissions(repository.requiredPermissions(access.backgroundReadAvailable))
                }
            }
        }
    }

    fun onPermissionsResult() = refresh()

    fun settingsAction(): String = repository.settingsAction()
}
