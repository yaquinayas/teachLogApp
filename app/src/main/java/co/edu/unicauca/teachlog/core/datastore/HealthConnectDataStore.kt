package co.edu.unicauca.teachlog.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.healthConnectDataStore by preferencesDataStore(name = "health_connect")

class HealthConnectDataStore(private val context: Context) {
    suspend fun isEnabled(teacherId: String): Boolean =
        context.healthConnectDataStore.data.map { it[enabledKey(teacherId)] ?: false }.first()

    suspend fun setEnabled(teacherId: String, enabled: Boolean) {
        context.healthConnectDataStore.edit { it[enabledKey(teacherId)] = enabled }
    }

    private fun enabledKey(teacherId: String) =
        booleanPreferencesKey("enabled_${teacherId.replace(Regex("[^A-Za-z0-9_.-]"), "_")}")
}
