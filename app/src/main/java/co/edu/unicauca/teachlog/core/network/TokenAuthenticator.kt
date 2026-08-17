package co.edu.unicauca.teachlog.core.network

import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.data.remote.api.AuthApi
import co.edu.unicauca.teachlog.data.remote.dto.LoginResponseDto
import co.edu.unicauca.teachlog.data.remote.dto.RefreshTokenRequestDto
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route

class TokenAuthenticator(
    private val tokenStore: TokenDataStore,
    private val authApiProvider: () -> AuthApi,
) : Authenticator {
    private val refreshLock = Any()

    override fun authenticate(route: Route?, response: Response): Request? {
        if (response.responseCount() >= MAX_AUTH_ATTEMPTS) return null

        val failedAccessToken = response.request.header("Authorization")
            ?.substringAfter(' ')

        return synchronized(refreshLock) {
            val currentCredentials = runBlocking { tokenStore.getCredentialsOnce() }
                ?: return@synchronized null

            if (failedAccessToken != currentCredentials.accessToken) {
                return@synchronized response.request.withAuthorization(
                    currentCredentials.tokenType,
                    currentCredentials.accessToken,
                )
            }

            val refreshed = refresh(currentCredentials.refreshToken)
                ?: return@synchronized null

            response.request.withAuthorization(
                refreshed.token_type,
                refreshed.access_token,
            )
        }
    }

    private fun refresh(refreshToken: String): LoginResponseDto? = runBlocking {
        try {
            authApiProvider().refresh(RefreshTokenRequestDto(refreshToken)).also { response ->
                tokenStore.saveTokens(
                    accessToken = response.access_token,
                    refreshToken = response.refresh_token,
                    tokenType = response.token_type,
                    expiresIn = response.expires_in,
                )
            }
        } catch (_: Exception) {
            tokenStore.clearToken()
            null
        }
    }

    private fun Response.responseCount(): Int {
        var count = 1
        var current = priorResponse
        while (current != null) {
            count++
            current = current.priorResponse
        }
        return count
    }

    private fun Request.withAuthorization(tokenType: String, accessToken: String): Request =
        newBuilder()
            .header("Authorization", "$tokenType $accessToken")
            .build()

    private companion object {
        const val MAX_AUTH_ATTEMPTS = 2
    }
}
