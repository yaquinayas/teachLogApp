package co.edu.unicauca.teachlog.presentation.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.edu.unicauca.teachlog.domain.repository.AuthException
import co.edu.unicauca.teachlog.domain.repository.AuthFailureReason
import co.edu.unicauca.teachlog.domain.usecase.LoginUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class LoginViewModel(
    private val loginUseCase: LoginUseCase
) : ViewModel() {
    private val _state = MutableStateFlow<LoginState>(LoginState.Idle)
    val state: StateFlow<LoginState> = _state

    fun login(email: String, password: String){
        viewModelScope.launch {
            _state.value = LoginState.Loading

            try{
                val token = loginUseCase(email, password)
                _state.value = LoginState.Success(token)
            } catch (error: AuthException) {
                _state.value = LoginState.Error(
                    when (error.reason) {
                        AuthFailureReason.INVALID_CREDENTIALS -> LoginErrorType.INVALID_CREDENTIALS
                        AuthFailureReason.NO_CONNECTION -> LoginErrorType.NO_CONNECTION
                        AuthFailureReason.SERVICE_UNAVAILABLE -> LoginErrorType.SERVICE_UNAVAILABLE
                    }
                )
            } catch (_: Exception) {
                _state.value = LoginState.Error(LoginErrorType.SERVICE_UNAVAILABLE)
            }
        }
    }

    fun consumeLoginSuccess() {
        if (_state.value is LoginState.Success) {
            _state.value = LoginState.Idle
        }
    }

    fun consumeError() {
        if (_state.value is LoginState.Error) {
            _state.value = LoginState.Idle
        }
    }
}
