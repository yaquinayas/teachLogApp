package co.edu.unicauca.teachlog.presentation.auth.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
            } catch (e: Exception){
                _state.value = LoginState.Error(e.message ?: "Error")
            }
        }
    }
}