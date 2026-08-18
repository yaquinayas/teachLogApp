package co.edu.unicauca.teachlog.domain.repository

interface ActiveSessionRecoveryRepository {
    suspend fun canStartNewSession(teacherId: String): Boolean
}
