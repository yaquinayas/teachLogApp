package co.edu.unicauca.teachlog.domain.repository

interface AuthRepository {
    suspend fun login(email: String, password: String): String
}

enum class AuthFailureReason {
    INVALID_CREDENTIALS,
    NO_CONNECTION,
    SERVICE_UNAVAILABLE,
}

class AuthException(
    val reason: AuthFailureReason,
    cause: Throwable? = null,
) : Exception(reason.name, cause)
