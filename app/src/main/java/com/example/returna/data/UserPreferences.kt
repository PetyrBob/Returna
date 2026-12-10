package com.example.returna.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.returna.data.remote.Session
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "returna_prefs")

/**
 * Small values saved on the phone with Jetpack DataStore:
 * the Supabase login session (so you stay signed in) and app settings.
 */
class UserPreferences(private val context: Context) {

    private object Keys {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val EXPIRES_AT = longPreferencesKey("expires_at")
        val USER_ID = stringPreferencesKey("user_id")
        val EMAIL = stringPreferencesKey("email")
    }

    val onboarded: Flow<Boolean> = context.dataStore.data.map { it[Keys.ONBOARDED] ?: false }
    val darkMode: Flow<Boolean> = context.dataStore.data.map { it[Keys.DARK_MODE] ?: false }
    val session: Flow<Session?> = context.dataStore.data.map { it.toSession() }

    suspend fun setOnboarded(value: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDED] = value }
    }

    suspend fun setDarkMode(value: Boolean) {
        context.dataStore.edit { it[Keys.DARK_MODE] = value }
    }

    suspend fun saveSession(session: Session?) {
        context.dataStore.edit { prefs ->
            if (session == null) {
                prefs.remove(Keys.ACCESS_TOKEN)
                prefs.remove(Keys.REFRESH_TOKEN)
                prefs.remove(Keys.EXPIRES_AT)
                prefs.remove(Keys.USER_ID)
                prefs.remove(Keys.EMAIL)
            } else {
                prefs[Keys.ACCESS_TOKEN] = session.accessToken
                prefs[Keys.REFRESH_TOKEN] = session.refreshToken
                prefs[Keys.EXPIRES_AT] = session.expiresAtMillis
                prefs[Keys.USER_ID] = session.userId
                prefs[Keys.EMAIL] = session.email
            }
        }
    }

    private fun Preferences.toSession(): Session? {
        val access = this[Keys.ACCESS_TOKEN] ?: return null
        val refresh = this[Keys.REFRESH_TOKEN] ?: return null
        val userId = this[Keys.USER_ID] ?: return null
        return Session(
            accessToken = access,
            refreshToken = refresh,
            expiresAtMillis = this[Keys.EXPIRES_AT] ?: 0L,
            userId = userId,
            email = this[Keys.EMAIL].orEmpty()
        )
    }
}
