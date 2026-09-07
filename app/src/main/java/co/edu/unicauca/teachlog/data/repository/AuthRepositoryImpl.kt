package co.edu.unicauca.teachlog.data.repository

import co.edu.unicauca.teachlog.core.datastore.TokenDataStore
import co.edu.unicauca.teachlog.data.remote.api.AuthApi
import co.edu.unicauca.teachlog.data.remote.dto.LoginRequestDto
import co.edu.unicauca.teachlog.domain.repository.AuthException
import co.edu.unicauca.teachlog.domain.repository.AuthFailureReason
import co.edu.unicauca.teachlog.domain.repository.AuthRepository
import java.io.IOException
import java.net.ConnectException
import java.net.NoRouteToHostException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import retrofit2.HttpException

class AuthRepositoryImpl(
    private val api: AuthApi,
    private val tokenStore: TokenDataStore
) : AuthRepository {

    override suspend fun login(email: String, password: String): String {
        val response = try {
            api.login(LoginRequestDto(email, password))
        } catch (error: HttpException) {
            val reason = if (error.code() == 401 || error.code() == 403) {
                AuthFailureReason.INVALID_CREDENTIALS
            } else {
                AuthFailureReason.SERVICE_UNAVAILABLE
            }
            throw AuthException(reason, error)
        } catch (error: UnknownHostException) {
            throw AuthException(AuthFailureReason.NO_CONNECTION, error)
        } catch (error: NoRouteToHostException) {
            throw AuthException(AuthFailureReason.NO_CONNECTION, error)
        } catch (error: ConnectException) {
            throw AuthException(AuthFailureReason.SERVICE_UNAVAILABLE, error)
        } catch (error: SocketTimeoutException) {
            throw AuthException(AuthFailureReason.SERVICE_UNAVAILABLE, error)
        } catch (error: IOException) {
            throw AuthException(AuthFailureReason.NO_CONNECTION, error)
        }

        tokenStore.saveTokens(
            accessToken = response.access_token,
            refreshToken = response.refresh_token,
            tokenType = response.token_type,
            expiresIn = response.expires_in,
        )

        return response.access_token
    }

}
