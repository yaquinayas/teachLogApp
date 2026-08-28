package co.edu.unicauca.teachlog.core.network

import androidx.test.ext.junit.runners.AndroidJUnit4
import co.edu.unicauca.teachlog.core.datastore.AuthCredentials
import co.edu.unicauca.teachlog.core.datastore.AuthTokenStore
import co.edu.unicauca.teachlog.data.remote.api.AuthApi
import co.edu.unicauca.teachlog.data.remote.dto.LoginRequestDto
import co.edu.unicauca.teachlog.data.remote.dto.LoginResponseDto
import co.edu.unicauca.teachlog.data.remote.dto.RefreshTokenRequestDto
import kotlinx.coroutines.runBlocking
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TokenAuthenticatorTest {
    private lateinit var tokenStore: FakeAuthTokenStore
    private lateinit var authApi: FakeAuthApi

    @Before
    fun setUp() = runBlocking {
        tokenStore = FakeAuthTokenStore()
        tokenStore.saveTokens("old-access", "old-refresh", "Bearer", 100L)
        authApi = FakeAuthApi()
    }

    @Test
    fun refreshesOnceStoresCredentialsAndStopsAfterRetried401() = runBlocking {
        val authenticator = TokenAuthenticator(tokenStore) { authApi }
        val firstResponse = unauthorized(request("old-access"))

        val retried = authenticator.authenticate(null, firstResponse)

        assertEquals("Bearer new-access", retried?.header("Authorization"))
        assertEquals(1, authApi.refreshCalls)
        assertEquals("old-refresh", authApi.receivedRefreshToken)
        val stored = tokenStore.getCredentialsOnce()
        assertEquals("new-access", stored?.accessToken)
        assertEquals("new-refresh", stored?.refreshToken)

        val secondResponse = unauthorized(requireNotNull(retried)).newBuilder()
            .priorResponse(firstResponse)
            .build()
        assertNull(authenticator.authenticate(null, secondResponse))
        assertEquals(1, authApi.refreshCalls)
    }

    @Test
    fun refreshFailureClearsCredentials() = runBlocking {
        authApi.failure = true
        val authenticator = TokenAuthenticator(tokenStore) { authApi }

        assertNull(authenticator.authenticate(null, unauthorized(request("old-access"))))

        assertTrue(tokenStore.getCredentialsOnce() == null)
        assertEquals(1, authApi.refreshCalls)
    }

    private fun request(accessToken: String) = Request.Builder()
        .url("http://localhost/health-data/batch")
        .header("Authorization", "Bearer $accessToken")
        .build()

    private fun unauthorized(request: Request) = Response.Builder()
        .request(request)
        .protocol(Protocol.HTTP_1_1)
        .code(401)
        .message("Unauthorized")
        .build()

    private class FakeAuthApi : AuthApi {
        var refreshCalls = 0
        var receivedRefreshToken: String? = null
        var failure = false

        override suspend fun login(request: LoginRequestDto): LoginResponseDto =
            error("Not used")

        override suspend fun refresh(request: RefreshTokenRequestDto): LoginResponseDto {
            refreshCalls++
            receivedRefreshToken = request.refresh_token
            if (failure) throw java.io.IOException("offline")
            return LoginResponseDto("new-access", "new-refresh", "Bearer", 200L)
        }
    }

    private class FakeAuthTokenStore : AuthTokenStore {
        private var credentials: AuthCredentials? = null

        override suspend fun saveTokens(
            accessToken: String,
            refreshToken: String,
            tokenType: String,
            expiresIn: Long,
        ) {
            credentials = AuthCredentials(accessToken, refreshToken, tokenType, expiresIn)
        }

        override suspend fun getCredentialsOnce(): AuthCredentials? = credentials

        override suspend fun clearToken() {
            credentials = null
        }
    }
}
