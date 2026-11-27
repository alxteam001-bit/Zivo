package com.example.data.remote

import android.util.Base64
import com.example.data.model.AuthSession
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener
import java.util.concurrent.TimeUnit

class SupabaseException(message: String, val code: Int = 0) : Exception(message)

class SupabaseClient(
    val baseUrl: String,
    private val anonKey: String
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val refreshMutex = Mutex()

    @Volatile
    var currentSession: AuthSession? = null

    var onSessionUpdated: (suspend (AuthSession?) -> Unit)? = null

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .addInterceptor(HttpLoggingInterceptor().apply {
            level = HttpLoggingInterceptor.Level.BASIC
        })
        .build()

    // region Auth API

    suspend fun signUp(
        email: String,
        password: String,
        fullName: String,
        phoneLocal: String,
        referralCode: String?
    ): AuthSession? = withContext(Dispatchers.IO) {
        val meta = JSONObject().apply {
            put("full_name", fullName)
            put("phone_local", phoneLocal)
            if (!referralCode.isNullOrBlank()) {
                put("ref_code", referralCode.trim())
                put("referral_code", referralCode.trim())
            }
        }
        val body = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
            put("data", meta)
        }
        val raw = executeRaw(
            method = "POST",
            path = "/auth/v1/signup",
            bodyJson = body.toString(),
            useAuth = false
        )
        val json = JSONObject(raw)
        if (json.has("access_token") && json.optString("access_token").isNotEmpty()) {
            parseSession(json, email.trim())
        } else {
            null
        }
    }

    suspend fun verifySignupOtp(email: String, otp: String): AuthSession = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("email", email.trim())
            put("token", otp.trim())
            put("type", "signup")
        }
        val raw = executeRaw(
            method = "POST",
            path = "/auth/v1/verify",
            bodyJson = body.toString(),
            useAuth = false
        )
        parseSession(JSONObject(raw), email.trim())
    }

    suspend fun resendSignupOtp(email: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("type", "signup")
            put("email", email.trim())
        }
        executeRaw(
            method = "POST",
            path = "/auth/v1/resend",
            bodyJson = body.toString(),
            useAuth = false
        )
    }

    suspend fun signInWithPassword(email: String, password: String): AuthSession = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("email", email.trim())
            put("password", password)
        }
        val raw = executeRaw(
            method = "POST",
            path = "/auth/v1/token?grant_type=password",
            bodyJson = body.toString(),
            useAuth = false
        )
        parseSession(JSONObject(raw), email.trim())
    }

    suspend fun updatePassword(newPassword: String) = withContext(Dispatchers.IO) {
        val body = JSONObject().apply { put("password", newPassword) }
        executeRaw(
            method = "PUT",
            path = "/auth/v1/user",
            bodyJson = body.toString(),
            useAuth = true
        )
    }

    suspend fun getMfaFactors(): JSONArray = withContext(Dispatchers.IO) {
        val raw = executeRaw("GET", "/auth/v1/user", null, useAuth = true)
        val userObj = JSONObject(raw)
        userObj.optJSONArray("factors") ?: JSONArray()
    }

    suspend fun enrollTotp(): JSONObject = withContext(Dispatchers.IO) {
        val body = JSONObject().apply {
            put("factor_type", "totp")
            put("friendly_name", "zivo Authenticator")
        }
        val raw = executeRaw("POST", "/auth/v1/factors", body.toString(), useAuth = true)
        JSONObject(raw)
    }

    suspend fun verifyTotpFactor(factorId: String, code: String) = withContext(Dispatchers.IO) {
        val challengeRaw = executeRaw("POST", "/auth/v1/factors/$factorId/challenge", "{}", useAuth = true)
        val challengeId = JSONObject(challengeRaw).optString("id")
        val verifyBody = JSONObject().apply {
            put("challenge_id", challengeId)
            put("code", code.trim())
        }
        executeRaw("POST", "/auth/v1/factors/$factorId/verify", verifyBody.toString(), useAuth = true)
    }

    suspend fun unenrollFactor(factorId: String) = withContext(Dispatchers.IO) {
        executeRaw("DELETE", "/auth/v1/factors/$factorId", null, useAuth = true)
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        try {
            if (currentSession != null) {
                executeRaw("POST", "/auth/v1/logout", null, useAuth = true)
            }
        } catch (_: Exception) {
        } finally {
            currentSession = null
        }
    }

    private suspend fun refreshSessionIfPossible(): Boolean = refreshMutex.withLock {
        val session = currentSession ?: return@withLock false
        if (session.refreshToken.isBlank()) return@withLock false
        return@withLock try {
            val body = JSONObject().apply { put("refresh_token", session.refreshToken) }
            val raw = executeRaw(
                method = "POST",
                path = "/auth/v1/token?grant_type=refresh_token",
                bodyJson = body.toString(),
                useAuth = false,
                allowRefreshRetry = false
            )
            val refreshed = parseSession(JSONObject(raw), session.email)
            currentSession = refreshed
            onSessionUpdated?.invoke(refreshed)
            true
        } catch (_: Exception) {
            false
        }
    }

    // endregion

    // region PostgREST Tables & RPCs

    suspend fun rpc(functionName: String, params: JSONObject = JSONObject()): Any? =
        withContext(Dispatchers.IO) {
            val raw = executeRaw(
                method = "POST",
                path = "/rest/v1/rpc/$functionName",
                bodyJson = params.toString(),
                useAuth = true
            )
            if (raw.isBlank()) return@withContext null
            JSONTokener(raw).nextValue()
        }

    suspend fun select(table: String, queryParams: String = "select=*"): JSONArray =
        withContext(Dispatchers.IO) {
            val raw = executeRaw(
                method = "GET",
                path = "/rest/v1/$table?$queryParams",
                bodyJson = null,
                useAuth = true
            )
            if (raw.isBlank()) return@withContext JSONArray()
            val parsed = JSONTokener(raw).nextValue()
            when (parsed) {
                is JSONArray -> parsed
                is JSONObject -> JSONArray().put(parsed)
                else -> JSONArray()
            }
        }

    suspend fun insert(table: String, payload: JSONObject): JSONArray = withContext(Dispatchers.IO) {
        val raw = executeRaw(
            method = "POST",
            path = "/rest/v1/$table",
            bodyJson = payload.toString(),
            useAuth = true,
            extraHeaders = mapOf("Prefer" to "return=representation")
        )
        if (raw.isBlank()) JSONArray() else JSONArray(raw)
    }

    suspend fun upsert(table: String, payload: JSONObject, onConflict: String? = null): JSONArray =
        withContext(Dispatchers.IO) {
            val q = if (onConflict != null) "?on_conflict=$onConflict" else ""
            val raw = executeRaw(
                method = "POST",
                path = "/rest/v1/$table$q",
                bodyJson = payload.toString(),
                useAuth = true,
                extraHeaders = mapOf("Prefer" to "resolution=merge-duplicates,return=representation")
            )
            if (raw.isBlank()) JSONArray() else JSONArray(raw)
        }

    suspend fun update(table: String, filterQuery: String, payload: JSONObject): JSONArray =
        withContext(Dispatchers.IO) {
            val raw = executeRaw(
                method = "PATCH",
                path = "/rest/v1/$table?$filterQuery",
                bodyJson = payload.toString(),
                useAuth = true,
                extraHeaders = mapOf("Prefer" to "return=representation")
            )
            if (raw.isBlank()) JSONArray() else JSONArray(raw)
        }

    // endregion

    // region Storage (zivi-avatars)

    suspend fun uploadAvatar(objectPath: String, bytes: ByteArray, mimeType: String = "image/jpeg"): String =
        withContext(Dispatchers.IO) {
            val token = currentSession?.accessToken ?: throw SupabaseException("Not authenticated", 401)
            val cleanPath = objectPath.trimStart('/')
            val request = Request.Builder()
                .url("$baseUrl/storage/v1/object/zivi-avatars/$cleanPath")
                .post(bytes.toRequestBody(mimeType.toMediaType()))
                .header("apikey", anonKey)
                .header("Authorization", "Bearer $token")
                .header("x-upsert", "true")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw SupabaseException(extractErrorMessage(bodyStr, response.code), response.code)
                }
                cleanPath
            }
        }

    suspend fun createSignedAvatarUrl(objectPath: String, expiresInSeconds: Int = 3600): String? =
        withContext(Dispatchers.IO) {
            val cleanPath = objectPath.trimStart('/').removePrefix("zivi-avatars/")
            val body = JSONObject().apply { put("expiresIn", expiresInSeconds) }
            val raw = executeRaw(
                method = "POST",
                path = "/storage/v1/object/sign/zivi-avatars/$cleanPath",
                bodyJson = body.toString(),
                useAuth = true
            )
            val json = JSONObject(raw)
            val signed = json.optString("signedURL")
                .ifBlank { json.optString("signedUrl") }
                .ifBlank { json.optJSONObject("data")?.optString("signedUrl").orEmpty() }
                .ifBlank { json.optJSONObject("data")?.optString("signedURL").orEmpty() }
            if (signed.isBlank()) return@withContext null
            if (signed.startsWith("http")) signed else "$baseUrl/storage/v1/${signed.trimStart('/')}"
        }

    // endregion

    // region Core HTTP Execution

    private suspend fun executeRaw(
        method: String,
        path: String,
        bodyJson: String?,
        useAuth: Boolean,
        extraHeaders: Map<String, String> = emptyMap(),
        allowRefreshRetry: Boolean = true
    ): String {
        val token = if (useAuth) currentSession?.accessToken ?: anonKey else anonKey
        val builder = Request.Builder()
            .url("$baseUrl$path")
            .header("apikey", anonKey)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")

        extraHeaders.forEach { (k, v) -> builder.header(k, v) }

        val reqBody = bodyJson?.toRequestBody(jsonMedia)
        when (method.uppercase()) {
            "GET" -> builder.get()
            "POST" -> builder.post(reqBody ?: "{}".toRequestBody(jsonMedia))
            "PUT" -> builder.put(reqBody ?: "{}".toRequestBody(jsonMedia))
            "PATCH" -> builder.patch(reqBody ?: "{}".toRequestBody(jsonMedia))
            "DELETE" -> if (reqBody != null) builder.delete(reqBody) else builder.delete()
        }

        val (code, respBody) = httpClient.newCall(builder.build()).execute().use { response ->
            response.code to (response.body?.string().orEmpty())
        }

        if (code == 401 && useAuth && allowRefreshRetry && refreshSessionIfPossible()) {
            return executeRaw(
                method = method,
                path = path,
                bodyJson = bodyJson,
                useAuth = useAuth,
                extraHeaders = extraHeaders,
                allowRefreshRetry = false
            )
        }

        if (code !in 200..299) {
            throw SupabaseException(extractErrorMessage(respBody, code), code)
        }
        return respBody
    }

    private fun parseSession(json: JSONObject, fallbackEmail: String): AuthSession {
        val access = json.optString("access_token")
        val refresh = json.optString("refresh_token")
        val user = json.optJSONObject("user")
        val userId = user?.optString("id").orEmpty()
        val email = user?.optString("email")?.ifBlank { fallbackEmail } ?: fallbackEmail
        val sessionId = extractSessionIdFromJwt(access)
        if (access.isBlank() || userId.isBlank()) {
            throw SupabaseException("Invalid authentication response from server.")
        }
        return AuthSession(
            accessToken = access,
            refreshToken = refresh,
            userId = userId,
            email = email,
            sessionId = sessionId
        )
    }

    private fun extractSessionIdFromJwt(jwt: String): String? {
        return try {
            val parts = jwt.split(".")
            if (parts.size < 2) return null
            val decoded = Base64.decode(parts[1], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val payload = JSONObject(String(decoded, Charsets.UTF_8))
            payload.optString("session_id").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }

    private fun extractErrorMessage(body: String, code: Int): String {
        if (body.isBlank()) return "Request failed (HTTP $code)"
        return try {
            val obj = JSONObject(body)
            obj.optString("msg")
                .ifBlank { obj.optString("message") }
                .ifBlank { obj.optString("error_description") }
                .ifBlank { obj.optString("error") }
                .ifBlank { obj.optString("hint") }
                .ifBlank { "Request failed (HTTP $code)" }
        } catch (_: Exception) {
            "Request failed (HTTP $code)"
        }
    }

    // endregion
}
