package com.example.utils

import com.example.data.remote.SupabaseClient
import java.util.concurrent.ConcurrentHashMap

object AvatarHelper {
    const val AVATAR_BUCKET = "zivi-avatars"
    const val DEFAULT_EXPIRES_IN_SECONDS = 3600

    private data class CachedSignedUrl(
        val url: String,
        val expiresAtMillis: Long
    )

    private val cache = ConcurrentHashMap<String, CachedSignedUrl>()

    fun normalizeObjectPath(avatarKey: String?): String? {
        val raw = avatarKey?.trim().orEmpty()
        if (raw.isBlank() || raw.startsWith("preset:")) return null
        if (raw.startsWith("http://") || raw.startsWith("https://")) return raw
        return raw.trimStart('/').removePrefix("$AVATAR_BUCKET/")
    }

    suspend fun getSignedAvatarUrl(
        client: SupabaseClient,
        avatarKey: String?,
        expiresInSeconds: Int = DEFAULT_EXPIRES_IN_SECONDS,
        forceRefresh: Boolean = false
    ): String? {
        val normalized = normalizeObjectPath(avatarKey) ?: return null
        if (normalized.startsWith("http://") || normalized.startsWith("https://")) {
            return normalized
        }

        val now = System.currentTimeMillis()
        if (!forceRefresh) {
            val cached = cache[normalized]
            if (cached != null && cached.expiresAtMillis - 60_000L > now) {
                return cached.url
            }
        }

        return try {
            val signedUrl = client.createSignedAvatarUrl(normalized, expiresInSeconds)
            if (!signedUrl.isNullOrBlank()) {
                cache[normalized] = CachedSignedUrl(
                    url = signedUrl,
                    expiresAtMillis = now + (expiresInSeconds * 1000L)
                )
            }
            signedUrl
        } catch (_: Exception) {
            null
        }
    }

    fun invalidate(avatarKey: String? = null) {
        if (avatarKey == null) {
            cache.clear()
        } else {
            normalizeObjectPath(avatarKey)?.let { cache.remove(it) }
        }
    }
}
