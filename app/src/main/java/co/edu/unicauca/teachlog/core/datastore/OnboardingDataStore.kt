package co.edu.unicauca.teachlog.core.datastore

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

private val Context.onboardingDataStore by preferencesDataStore(name = "onboarding")

class OnboardingDataStore(private val context: Context) {
    suspend fun isCompleted(teacherId: String): Boolean =
        context.onboardingDataStore.data.first()[completedKey(teacherId)] == true

    suspend fun setCompleted(teacherId: String) {
        context.onboardingDataStore.edit { preferences ->
            preferences[completedKey(teacherId)] = true
            preferences.remove(formSubmittedKey(teacherId))
        }
    }

    suspend fun isFormSubmitted(teacherId: String): Boolean =
        context.onboardingDataStore.data.first()[formSubmittedKey(teacherId)] == true

    suspend fun setFormSubmitted(teacherId: String) {
        context.onboardingDataStore.edit { preferences ->
            preferences[formSubmittedKey(teacherId)] = true
        }
    }

    private fun completedKey(teacherId: String) =
        booleanPreferencesKey("completed_$teacherId")

    private fun formSubmittedKey(teacherId: String) =
        booleanPreferencesKey("form_submitted_$teacherId")
}
