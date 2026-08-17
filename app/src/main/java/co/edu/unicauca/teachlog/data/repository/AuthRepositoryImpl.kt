package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.data.remote.api.AuthApi
import co.edu.unicauca.teachlog.data.remote.dto.LoginRequestDto
import co.edu.unicauca.teachlog.domain.repository.AuthRepository

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val tokenStore: TokenDataStore
) : AuthRepository {

    override suspend fun login(email: String, password: String): String {
        val response = api.login(
            LoginRequestDto(email, password)
        )

        tokenStore.saveTokens(
            accessToken = response.access_token,
            refreshToken = response.refresh_token,
            tokenType = response.token_type,
            expiresIn = response.expires_in,
        )

        return response.access_token
    }

}
