package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AuthSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.zivoDataStore: DataStore<Preferences> by preferencesDataStore(name = "zivo_prefs")

class SessionPreferences(private val context: Context) {
    private object Keys {
        val ACCESS_TOKEN = stringPreferencesKey("access_token")
        val REFRESH_TOKEN = stringPreferencesKey("refresh_token")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val SESSION_ID = stringPreferencesKey("session_id")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val SAVED_EMAIL = stringPreferencesKey("saved_email")
        val LAST_SEEN_EVENT_TS = stringPreferencesKey("last_seen_event_ts")
    }

    suspend fun saveSession(session: AuthSession, rememberMe: Boolean) {
        context.zivoDataStore.edit { prefs ->
            prefs[Keys.REMEMBER_ME] = rememberMe
            if (rememberMe) {
                prefs[Keys.SAVED_EMAIL] = session.email
                prefs[Keys.ACCESS_TOKEN] = session.accessToken
                prefs[Keys.REFRESH_TOKEN] = session.refreshToken
                prefs[Keys.USER_ID] = session.userId
                prefs[Keys.USER_EMAIL] = session.email
                if (session.sessionId != null) {
                    prefs[Keys.SESSION_ID] = session.sessionId
                }
            } else {
                prefs.remove(Keys.ACCESS_TOKEN)
                prefs.remove(Keys.REFRESH_TOKEN)
                prefs.remove(Keys.USER_ID)
                prefs.remove(Keys.USER_EMAIL)
                prefs.remove(Keys.SESSION_ID)
            }
        }
    }

    suspend fun loadSession(): AuthSession? {
        return context.zivoDataStore.data.map { prefs ->
            val remember = prefs[Keys.REMEMBER_ME] ?: true
            if (!remember) return@map null
            val access = prefs[Keys.ACCESS_TOKEN] ?: return@map null
            val refresh = prefs[Keys.REFRESH_TOKEN] ?: ""
            val uid = prefs[Keys.USER_ID] ?: return@map null
            val email = prefs[Keys.USER_EMAIL] ?: ""
            val sid = prefs[Keys.SESSION_ID]
            AuthSession(access, refresh, uid, email, sid)
        }.first()
    }

    suspend fun getSavedEmail(): String {
        return context.zivoDataStore.data.map { it[Keys.SAVED_EMAIL] ?: "" }.first()
    }

    suspend fun getRememberMe(): Boolean {
        return context.zivoDataStore.data.map { it[Keys.REMEMBER_ME] ?: true }.first()
    }

    suspend fun clearSession() {
        context.zivoDataStore.edit { prefs ->
            prefs.remove(Keys.ACCESS_TOKEN)
            prefs.remove(Keys.REFRESH_TOKEN)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.SESSION_ID)
        }
    }

    suspend fun getLastSeenEventTimestamp(): String {
        return context.zivoDataStore.data.map { it[Keys.LAST_SEEN_EVENT_TS] ?: "" }.first()
    }

    suspend fun setLastSeenEventTimestamp(ts: String) {
        context.zivoDataStore.edit { prefs ->
            prefs[Keys.LAST_SEEN_EVENT_TS] = ts
        }
    }
}
