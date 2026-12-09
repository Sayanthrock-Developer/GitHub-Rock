package com.sayanthrock.githubrock.data.auth

import java.net.URLDecoder
import java.security.MessageDigest
import java.util.Base64

enum class OAuthProvider { GitHub, GitLab }

/**
 * Shared, pure security helpers for browser OAuth callbacks.
 *
 * The authorization code and state are never logged. Duplicate detection
 * stores only a SHA-256 fingerprint of provider + state + code/error, so a
 * replayed deep link can be ignored without retaining the code itself.
 */
object OAuthCallbackSecurity {
    const val SHARED_CALLBACK_URI = "githubrock://oauth/callback"
    const val CALLBACK_TTL_MS = 10 * 60 * 1000L

    /**
     * Strictly parses an OAuth callback query.
     *
     * Returns null for malformed percent-encoding, duplicate parameters, a
     * fragment (OAuth authorization codes must not arrive in a fragment), or
     * parameters without a key. Callers must reject a null result instead of
     * guessing which duplicate value the provider intended.
     */
    fun parseQuery(uri: String): Map<String, String>? {
        val fragment = uri.substringAfter('#', missingDelimiterValue = "")
        if (fragment.isNotBlank()) return null
        val query = uri.substringAfter('?', missingDelimiterValue = "")
            .substringBefore('#')
        if (query.isBlank()) return emptyMap()

        val values = linkedMapOf<String, String>()
        for (pair in query.split('&')) {
            if (pair.isBlank()) return null
            val rawKey = pair.substringBefore('=')
            if (rawKey.isBlank() || !pair.contains('=')) return null
            val key = decode(rawKey) ?: return null
            val value = decode(pair.substringAfter('=')) ?: return null
            if (key.isBlank() || values.put(key, value) != null) return null
        }
        return values
    }

    fun constantTimeEquals(expected: String?, actual: String?): Boolean {
        if (expected.isNullOrBlank() || actual.isNullOrBlank()) return false
        return MessageDigest.isEqual(
            expected.toByteArray(Charsets.UTF_8),
            actual.toByteArray(Charsets.UTF_8)
        )
    }

    fun isPendingFresh(createdAtMillis: Long, nowMillis: Long): Boolean =
        createdAtMillis > 0L &&
            createdAtMillis <= nowMillis &&
            nowMillis - createdAtMillis <= CALLBACK_TTL_MS

    /**
     * Routes the shared `githubrock://oauth/callback` URI by matching the
     * returned state against the independently stored pending states. The
     * state is the CSRF token, so an unmatched callback is not routed to
     * either provider.
     */
    fun providerForSharedCallback(
        state: String?,
        pendingGitHubState: String?,
        pendingGitLabState: String?
    ): OAuthProvider? = when {
        constantTimeEquals(pendingGitLabState, state) -> OAuthProvider.GitLab
        constantTimeEquals(pendingGitHubState, state) -> OAuthProvider.GitHub
        else -> null
    }

    fun fingerprint(
        provider: OAuthProvider,
        state: String?,
        code: String?,
        error: String?
    ): String {
        val material = listOf(provider.name, state.orEmpty(), code.orEmpty(), error.orEmpty())
            .joinToString(separator = "\u0000")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(material.toByteArray(Charsets.UTF_8))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun gitHubCallbackError(error: String?, errorDescription: String?): String = when (error) {
        "access_denied" -> "GitHub login was cancelled."
        "bad_verification_code", "expired_token", "incorrect_client_credentials" ->
            "This GitHub authorization code has expired or is no longer valid. Start sign-in again."
        null -> "GitHub authorization did not return a code."
        else -> errorDescription?.takeIf(String::isNotBlank)
            ?: "GitHub authorization failed ($error)."
    }

    fun gitLabCallbackError(error: String?, errorDescription: String?): String = when (error) {
        "access_denied" -> "GitLab login was cancelled."
        "invalid_grant" ->
            "This GitLab authorization code has expired or is no longer valid. Start GitLab login again."
        null -> "GitLab authorization did not return a code."
        else -> errorDescription?.takeIf(String::isNotBlank)
            ?: "GitLab authorization failed ($error)."
    }

    private fun decode(value: String): String? =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrNull()
}

/**
 * One-time callback gate. [tryAcquire] returns true only for the first
 * delivery of a fingerprint inside the TTL; replays return false and must be
 * ignored without disturbing a successful or in-progress sign-in.
 */
class OAuthCallbackGate(
    private val ttlMillis: Long = OAuthCallbackSecurity.CALLBACK_TTL_MS
) {
    private val processed = linkedMapOf<String, Long>()

    @Synchronized
    fun tryAcquire(fingerprint: String, nowMillis: Long): Boolean {
        prune(nowMillis)
        if (processed.containsKey(fingerprint)) return false
        processed[fingerprint] = nowMillis
        return true
    }

    @Synchronized
    fun isProcessed(fingerprint: String, nowMillis: Long): Boolean {
        prune(nowMillis)
        return processed.containsKey(fingerprint)
    }

    @Synchronized
    fun snapshot(nowMillis: Long): List<String> {
        prune(nowMillis)
        return processed.entries.map { (fingerprint, processedAt) -> "$fingerprint:$processedAt" }
    }

    @Synchronized
    fun restore(entries: List<String>, nowMillis: Long) {
        processed.clear()
        entries.forEach { entry ->
            val fingerprint = entry.substringBeforeLast(':', missingDelimiterValue = "")
            val processedAt = entry.substringAfterLast(':', missingDelimiterValue = "")
                .toLongOrNull()
            if (fingerprint.isNotBlank() && processedAt != null) {
                processed[fingerprint] = processedAt
            }
        }
        prune(nowMillis)
    }

    private fun prune(nowMillis: Long) {
        processed.entries.removeAll { (_, processedAt) ->
            processedAt <= 0L || processedAt > nowMillis || nowMillis - processedAt > ttlMillis
        }
    }
}
