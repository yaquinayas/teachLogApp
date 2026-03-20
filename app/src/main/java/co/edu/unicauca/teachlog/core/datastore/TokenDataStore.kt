package co.edu.unicauca.teachlog.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.edit

import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name ="auth")
class TokenDataStore (private val context: Context){
    companion object {
        private val TOKEN_KEY = stringPreferencesKey("token")
    }

    suspend fun saveToken(token: String){
        context.dataStore.edit { prefs ->
            prefs[TOKEN_KEY] = token
        }
    }

    val tokenFlow = context.dataStore.data.map { prefs ->
        prefs[TOKEN_KEY]
    }
}