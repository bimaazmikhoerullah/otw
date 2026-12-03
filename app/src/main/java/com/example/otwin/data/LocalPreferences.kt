package com.example.otwin.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.otwDataStore: DataStore<Preferences> by preferencesDataStore(name = "otw_local_prefs")

data class DraftRegistrationInfo(
    val fullName: String = "",
    val username: String = "",
    val email: String = ""
)

class LocalPreferences(private val context: Context) {

    private object Keys {
        val HAS_SEEN_ONBOARDING = booleanPreferencesKey("has_seen_onboarding")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val DRAFT_FULL_NAME = stringPreferencesKey("draft_full_name")
        val DRAFT_USERNAME = stringPreferencesKey("draft_username")
        val DRAFT_EMAIL = stringPreferencesKey("draft_email")
    }

    val hasSeenOnboarding: Flow<Boolean> = context.otwDataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEN_ONBOARDING] ?: false
    }

    val rememberMe: Flow<Boolean> = context.otwDataStore.data.map { prefs ->
        prefs[Keys.REMEMBER_ME] ?: true
    }

    suspend fun setOnboardingSeen(seen: Boolean = true) {
        context.otwDataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_ONBOARDING] = seen
        }
    }

    suspend fun setRememberMe(remember: Boolean) {
        context.otwDataStore.edit { prefs ->
            prefs[Keys.REMEMBER_ME] = remember
        }
    }

    suspend fun saveDraftRegistration(fullName: String, username: String, email: String) {
        context.otwDataStore.edit { prefs ->
            if (fullName.isNotBlank()) prefs[Keys.DRAFT_FULL_NAME] = fullName.trim()
            if (username.isNotBlank()) prefs[Keys.DRAFT_USERNAME] = username.trim()
            if (email.isNotBlank()) prefs[Keys.DRAFT_EMAIL] = email.trim()
        }
    }

    suspend fun readDraftRegistration(): DraftRegistrationInfo {
        val prefs = context.otwDataStore.data.first()
        return DraftRegistrationInfo(
            fullName = prefs[Keys.DRAFT_FULL_NAME].orEmpty(),
            username = prefs[Keys.DRAFT_USERNAME].orEmpty(),
            email = prefs[Keys.DRAFT_EMAIL].orEmpty()
        )
    }

    suspend fun clearDraftRegistration() {
        context.otwDataStore.edit { prefs ->
            prefs.remove(Keys.DRAFT_FULL_NAME)
            prefs.remove(Keys.DRAFT_USERNAME)
            prefs.remove(Keys.DRAFT_EMAIL)
        }
    }
}
