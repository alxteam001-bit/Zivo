package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AuthSession
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private val Context.zivoDataStore: DataStore<Preferences> by preferencesDataStore(name = "zivo_secure_prefs")

class SessionPreferences(private val context: Context) {

    private object Keys {
        val ENCRYPTED_ACCESS_TOKEN = stringPreferencesKey("enc_access_token")
        val ENCRYPTED_REFRESH_TOKEN = stringPreferencesKey("enc_refresh_token")
        val USER_ID = stringPreferencesKey("user_id")
        val USER_EMAIL = stringPreferencesKey("user_email")
        val SESSION_ID = stringPreferencesKey("session_id")
        val REMEMBER_ME = booleanPreferencesKey("remember_me")
        val SAVED_EMAIL = stringPreferencesKey("saved_email")
        val PENDING_DEPOSIT_ID = stringPreferencesKey("pending_deposit_id")
        val NOTIFIED_EVENT_IDS = stringSetPreferencesKey("notified_event_ids")
    }

    private val keyAlias = "zivo_keystore_aes_key"

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encryptWithKeystore(plainText: String): String {
        if (plainText.isEmpty()) return ""
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(iv.size + encrypted.size)
        System.arraycopy(iv, 0, combined, 0, iv.size)
        System.arraycopy(encrypted, 0, combined, iv.size, encrypted.size)
        return Base64.encodeToString(combined, Base64.NO_WRAP)
    }

    private fun decryptWithKeystore(cipherTextBase64: String): String? {
        if (cipherTextBase64.isEmpty()) return ""
        return try {
            val combined = Base64.decode(cipherTextBase64, Base64.NO_WRAP)
            if (combined.size <= 12) return null
            val iv = combined.copyOfRange(0, 12)
            val encrypted = combined.copyOfRange(12, combined.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveSession(session: AuthSession, rememberMe: Boolean) {
        val encAccess = if (rememberMe) encryptWithKeystore(session.accessToken) else ""
        val encRefresh = if (rememberMe) encryptWithKeystore(session.refreshToken) else ""

        context.zivoDataStore.edit { prefs ->
            prefs[Keys.REMEMBER_ME] = rememberMe
            if (rememberMe) {
                // Only email is remembered, never password
                prefs[Keys.SAVED_EMAIL] = session.email
                prefs[Keys.ENCRYPTED_ACCESS_TOKEN] = encAccess
                prefs[Keys.ENCRYPTED_REFRESH_TOKEN] = encRefresh
                prefs[Keys.USER_ID] = session.userId
                prefs[Keys.USER_EMAIL] = session.email
                if (session.sessionId != null) {
                    prefs[Keys.SESSION_ID] = session.sessionId
                } else {
                    prefs.remove(Keys.SESSION_ID)
                }
            } else {
                prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
                prefs.remove(Keys.ENCRYPTED_REFRESH_TOKEN)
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
            val encAccess = prefs[Keys.ENCRYPTED_ACCESS_TOKEN] ?: return@map null
            val encRefresh = prefs[Keys.ENCRYPTED_REFRESH_TOKEN] ?: ""
            val access = decryptWithKeystore(encAccess) ?: return@map null
            val refresh = decryptWithKeystore(encRefresh) ?: ""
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
            prefs.remove(Keys.ENCRYPTED_ACCESS_TOKEN)
            prefs.remove(Keys.ENCRYPTED_REFRESH_TOKEN)
            prefs.remove(Keys.USER_ID)
            prefs.remove(Keys.USER_EMAIL)
            prefs.remove(Keys.SESSION_ID)
            prefs.remove(Keys.PENDING_DEPOSIT_ID)
            prefs.remove(Keys.NOTIFIED_EVENT_IDS)
        }
    }

    suspend fun savePendingDepositId(depositId: String?) {
        context.zivoDataStore.edit { prefs ->
            if (depositId.isNullOrBlank()) prefs.remove(Keys.PENDING_DEPOSIT_ID)
            else prefs[Keys.PENDING_DEPOSIT_ID] = depositId
        }
    }

    suspend fun getPendingDepositId(): String? {
        return context.zivoDataStore.data.map { it[Keys.PENDING_DEPOSIT_ID] }.first()
    }

    suspend fun getNotifiedEventIds(): Set<String> {
        return context.zivoDataStore.data.map { it[Keys.NOTIFIED_EVENT_IDS] ?: emptySet() }.first()
    }

    suspend fun addNotifiedEventIds(ids: Set<String>) {
        if (ids.isEmpty()) return
        context.zivoDataStore.edit { prefs ->
            val current = prefs[Keys.NOTIFIED_EVENT_IDS] ?: emptySet()
            prefs[Keys.NOTIFIED_EVENT_IDS] = (current + ids).toList().takeLast(200).toSet()
        }
    }
}
