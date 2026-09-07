package co.edu.unicauca.teachlog.presentation.auth.login

enum class LoginErrorType {
    INVALID_CREDENTIALS,
    NO_CONNECTION,
    SERVICE_UNAVAILABLE,
}

sealed class LoginState {
    object Idle: LoginState()
    object Loading: LoginState()
    data class Success(val token: String) : LoginState()
    data class Error(val type: LoginErrorType) : LoginState()
}
