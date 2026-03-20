package co.edu.unicauca.teachlog.domain.repository

interface AuthRepository {
    suspend fun login(email: String, password: String): String
}