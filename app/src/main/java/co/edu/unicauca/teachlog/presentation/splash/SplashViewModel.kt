package co.edu.unicauca.teachlog.presentation.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.domain.model.OnboardingStatus
import co.edu.unicauca.teachlog.domain.usecase.GetOnboardingStatusUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class SplashViewModel(
    private val tokenStore: TokenDataStore,
    private val getOnboardingStatus: GetOnboardingStatusUseCase,
): ViewModel() {
    private val _state = MutableStateFlow<SplashState>(SplashState.Loading)
    val state: StateFlow<SplashState> = _state

    fun checkSession(){
        viewModelScope.launch {
            _state.value = SplashState.Loading
            if (tokenStore.getTokenOnce() == null) {
                _state.value = SplashState.GoToLogin
                return@launch
            }

            _state.value = try {
                when (getOnboardingStatus()) {
                    OnboardingStatus.PENDING -> SplashState.GoToOnboarding
                    OnboardingStatus.COMPLETED -> SplashState.GoToHome
                }
            } catch (_: Exception) {
                if (tokenStore.getTokenOnce() == null) {
                    SplashState.GoToLogin
                } else {
                    SplashState.Error
                }
            }
        }
    }
}

sealed interface SplashState {
    data object Loading : SplashState
    data object GoToLogin : SplashState
    data object GoToOnboarding : SplashState
    data object GoToHome : SplashState
    data object Error : SplashState
}
