package co.edu.unicauca.teachlog.domain.usecase

import co.edu.unicauca.teachlog.domain.repository.AuthRepository

class LoginUseCase (
    private val repository: AuthRepository
){
    suspend operator fun invoke(email: String, password: String): String {
        return repository.login(email, password)
    }
}