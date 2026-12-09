package com.sayanthrock.githubrock.data.auth

import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull

class GitLabAuthException(message: String) : IllegalStateException(message)

data class GitLabUser(
    val id: Long,
    val username: String,
    val name: String?,
    val avatarUrl: String?
)

data class GitLabTokenResponse(
    val accessToken: String,
    val refreshToken: String?,
    val expiresInSeconds: Long?,
    val createdAtEpochSeconds: Long?,
    val scope: String?,
    val tokenType: String?
)

data class GitLabOAuthCallback(
    val code: String?,
    val state: String?,
    val error: String?,
    val errorDescription: String?
)

/**
 * Pure GitLab OAuth 2.0 authorization-code + PKCE (S256) helpers.
 *
 * GitLab is a public client here: no client secret is embedded in the app.
 * The registered GitLab application must use [REDIRECT_URI] exactly.
 */
object GitLabOAuth {
    const val REDIRECT_URI = "githubrock://oauth/gitlab/callback"
    const val SCOPES = "read_user read_api"
    const val AUTHORIZE_URL = "https://gitlab.com/oauth/authorize"
    const val TOKEN_URL = "https://gitlab.com/oauth/token"
    const val REVOKE_URL = "https://gitlab.com/oauth/revoke"
    const val CURRENT_USER_URL = "https://gitlab.com/api/v4/user"

    const val NOT_CONFIGURED_MESSAGE =
        "GitLab login is not configured in this build. Set GITLAB_CLIENT_ID from a registered GitLab OAuth application (redirect URI: $REDIRECT_URI) and rebuild."

    fun generateCodeVerifier(random: SecureRandom = SecureRandom()): String =
        base64Url(ByteArray(32).also(random::nextBytes))

    fun generateState(random: SecureRandom = SecureRandom()): String =
        base64Url(ByteArray(32).also(random::nextBytes))

    fun codeChallenge(codeVerifier: String): String =
        base64Url(MessageDigest.getInstance("SHA-256").digest(codeVerifier.toByteArray(Charsets.UTF_8)))

    fun authorizeUrl(clientId: String, state: String, codeChallenge: String): String {
        require(clientId.isNotBlank()) { NOT_CONFIGURED_MESSAGE }
        require(state.isNotBlank()) { "GitLab sign-in state is missing." }
        require(codeChallenge.isNotBlank()) { "GitLab sign-in PKCE challenge is missing." }
        val params = linkedMapOf(
            "client_id" to clientId.trim(),
            "redirect_uri" to REDIRECT_URI,
            "response_type" to "code",
            "state" to state,
            "scope" to SCOPES,
            "code_challenge" to codeChallenge,
            "code_challenge_method" to "S256"
        )
        return AUTHORIZE_URL + "?" + params.entries.joinToString("&") { (key, value) ->
            "${encode(key)}=${encode(value)}"
        }
    }

    /** Parses a `githubrock://oauth/gitlab/callback?...` redirect. */
    fun parseCallback(uri: String): GitLabOAuthCallback {
        val query = uri.substringAfter('?', missingDelimiterValue = "")
            .substringBefore('#')
        val values = query.split('&')
            .filter(String::isNotBlank)
            .mapNotNull { pair ->
                val key = pair.substringBefore('=')
                if (key.isBlank()) null else decode(key) to decode(pair.substringAfter('=', missingDelimiterValue = ""))
            }
            .toMap()
        return GitLabOAuthCallback(
            code = values["code"]?.takeIf(String::isNotBlank),
            state = values["state"]?.takeIf(String::isNotBlank),
            error = values["error"]?.takeIf(String::isNotBlank),
            errorDescription = values["error_description"]?.takeIf(String::isNotBlank)
        )
    }

    fun parseTokenResponse(body: String, json: Json = Json { ignoreUnknownKeys = true }): GitLabTokenResponse {
        val root = parseObject(body, json, "GitLab token response")
        val accessToken = root.string("access_token")
            ?: throw GitLabAuthException(
                root.string("error_description") ?: root.string("error")
                    ?: "GitLab authorization did not return an access token."
            )
        return GitLabTokenResponse(
            accessToken = accessToken,
            refreshToken = root.string("refresh_token"),
            expiresInSeconds = root.long("expires_in"),
            createdAtEpochSeconds = root.long("created_at"),
            scope = root.string("scope"),
            tokenType = root.string("token_type")
        )
    }

    fun parseCurrentUser(body: String, json: Json = Json { ignoreUnknownKeys = true }): GitLabUser {
        val root = parseObject(body, json, "GitLab user response")
        val username = root.string("username")
            ?: throw GitLabAuthException("GitLab did not return a username for this account.")
        return GitLabUser(
            id = root.long("id") ?: 0L,
            username = username,
            name = root.string("name"),
            avatarUrl = root.string("avatar_url")
        )
    }

    fun errorMessage(body: String, httpCode: Int, json: Json = Json { ignoreUnknownKeys = true }): String {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrNull()
        val detail = root?.string("error_description") ?: root?.string("error") ?: root?.string("message")
        return when {
            !detail.isNullOrBlank() -> "GitLab login failed: $detail"
            httpCode == 401 -> "GitLab rejected this authorization. Start GitLab login again."
            httpCode == 429 -> "GitLab is receiving too many requests. Wait briefly and retry."
            httpCode in 500..599 -> "GitLab is temporarily unavailable. Please retry."
            else -> "GitLab login failed (HTTP $httpCode)."
        }
    }

    private fun parseObject(body: String, json: Json, label: String): JsonObject =
        runCatching { json.parseToJsonElement(body).jsonObject }
            .getOrElse { throw GitLabAuthException("$label could not be read. Start GitLab login again.") }

    private fun JsonObject.string(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.takeIf(String::isNotBlank)

    private fun JsonObject.long(key: String): Long? =
        this[key]?.jsonPrimitive?.longOrNull

    private fun base64Url(bytes: ByteArray): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

    private fun encode(value: String): String = URLEncoder.encode(value, Charsets.UTF_8.name())
    private fun decode(value: String): String =
        runCatching { URLDecoder.decode(value, Charsets.UTF_8.name()) }.getOrDefault(value)
}
