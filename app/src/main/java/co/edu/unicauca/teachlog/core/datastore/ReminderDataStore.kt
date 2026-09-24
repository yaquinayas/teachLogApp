package co.edu.unicauca.teachlog.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import co.edu.unicauca.teachlog.domain.model.DailyReminderSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.reminderDataStore by preferencesDataStore(name = "daily_reminders")

class ReminderDataStore(private val context: Context) {
    fun observe(teacherId: String): Flow<DailyReminderSettings> =
        context.reminderDataStore.data.map { preferences ->
            DailyReminderSettings(
                enabled = preferences[enabledKey(teacherId)] ?: false,
                hour = preferences[hourKey(teacherId)] ?: 18,
                minute = preferences[minuteKey(teacherId)] ?: 0,
            )
        }

    suspend fun get(teacherId: String): DailyReminderSettings = observe(teacherId).first()

    suspend fun setEnabled(teacherId: String, enabled: Boolean) {
        context.reminderDataStore.edit { it[enabledKey(teacherId)] = enabled }
    }

    suspend fun setTime(teacherId: String, hour: Int, minute: Int) {
        require(hour in 0..23 && minute in 0..59)
        context.reminderDataStore.edit {
            it[hourKey(teacherId)] = hour
            it[minuteKey(teacherId)] = minute
        }
    }

    private fun suffix(teacherId: String) = teacherId.replace(Regex("[^A-Za-z0-9_.-]"), "_")
    private fun enabledKey(teacherId: String) = booleanPreferencesKey("enabled_${suffix(teacherId)}")
    private fun hourKey(teacherId: String) = intPreferencesKey("hour_${suffix(teacherId)}")
    private fun minuteKey(teacherId: String) = intPreferencesKey("minute_${suffix(teacherId)}")
}
