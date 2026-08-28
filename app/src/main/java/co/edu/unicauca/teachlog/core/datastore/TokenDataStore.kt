package co.edu.unicauca.teachlog.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit

import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name ="auth")

data class AuthCredentials(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String,
    val expiresIn: Long,
)

interface AuthTokenStore {
    suspend fun saveTokens(
        accessToken: String,
        refreshToken: String,
        tokenType: String,
        expiresIn: Long,
    )
    suspend fun getCredentialsOnce(): AuthCredentials?
    suspend fun clearToken()
}

class TokenDataStore(private val context: Context) : AuthTokenStore {

    val tokenFlow = context.dataStore.data.map { prefs ->
        prefs[ACCESS_TOKEN_KEY]
    }
    companion object {
        private val ACCESS_TOKEN_KEY = stringPreferencesKey("access_token")
        private val REFRESH_TOKEN_KEY = stringPreferencesKey("refresh_token")
        private val TOKEN_TYPE_KEY = stringPreferencesKey("token_type")
        private val EXPIRES_IN_KEY = longPreferencesKey("expires_in")
    }

    override suspend fun saveTokens(
        accessToken: String,
        refreshToken: String,
        tokenType: String,
        expiresIn: Long,
    ){
        context.dataStore.edit { prefs ->
            prefs[ACCESS_TOKEN_KEY] = accessToken
            prefs[REFRESH_TOKEN_KEY] = refreshToken
            prefs[TOKEN_TYPE_KEY] = tokenType
            prefs[EXPIRES_IN_KEY] = expiresIn
        }
    }
    fun getToken():Flow<String?>{
        return context.dataStore.data.map { prefs ->
            prefs[ACCESS_TOKEN_KEY]
        }
    }

    suspend fun getTokenOnce(): String?{
        return context.dataStore.data.map { prefs ->
            prefs[ACCESS_TOKEN_KEY]
        }.first()
    }

    suspend fun getRefreshTokenOnce(): String?{
        return context.dataStore.data.map { prefs ->
            prefs[REFRESH_TOKEN_KEY]
        }.first()
    }

    override suspend fun getCredentialsOnce(): AuthCredentials? {
        val preferences = context.dataStore.data.first()
        val accessToken = preferences[ACCESS_TOKEN_KEY] ?: return null
        val refreshToken = preferences[REFRESH_TOKEN_KEY] ?: return null

        return AuthCredentials(
            accessToken = accessToken,
            refreshToken = refreshToken,
            tokenType = preferences[TOKEN_TYPE_KEY] ?: "Bearer",
            expiresIn = preferences[EXPIRES_IN_KEY] ?: 0L,
        )
    }

    override suspend fun clearToken(){
        context.dataStore.edit { prefs ->
            prefs.remove(ACCESS_TOKEN_KEY)
            prefs.remove(REFRESH_TOKEN_KEY)
            prefs.remove(TOKEN_TYPE_KEY)
            prefs.remove(EXPIRES_IN_KEY)
        }
    }




}
