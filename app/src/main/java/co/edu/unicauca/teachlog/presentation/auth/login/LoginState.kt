package co.edu.unicauca.teachlog.presentation.auth.login

sealed class LoginState {
    object Idle: LoginState()
    object Loading: LoginState()
    data class Success(val token: String) : LoginState()
    data class Error(val message: String) : LoginState()
}