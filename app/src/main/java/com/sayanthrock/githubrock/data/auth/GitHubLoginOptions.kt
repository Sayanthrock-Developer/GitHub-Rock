package com.sayanthrock.githubrock.data.auth

import com.sayanthrock.githubrock.BuildConfig
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * Komi Store-style GitHub sign-in paths, implemented independently for
 * GitHub Rock: web OAuth with PKCE (primary), device flow (fallback) and a
 * personal access token paste (last resort). No third-party backend or
 * handoff service is used; web OAuth goes through the GitHub Rock backend
 * that already terminates the OAuth App callback.
 */
object GitHubPkce {
    fun generateCodeVerifier(): String = randomUrlSafe(32)

    fun generateState(): String = randomUrlSafe(32)

    fun codeChallenge(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.UTF_8))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    private fun randomUrlSafe(byteCount: Int): String =
        Base64.getUrlEncoder().withoutPadding()
            .encodeToString(ByteArray(byteCount).also { SecureRandom().nextBytes(it) })
}

data class GitHubOAuthCallback(
    val code: String?,
    val state: String?,
    val error: String?,
    val errorDescription: String?,
    val isWellFormed: Boolean = true
)

object GitHubOAuthCallbackParser {
    fun parse(uri: String): GitHubOAuthCallback {
        val params = OAuthCallbackSecurity.parseQuery(uri)
            ?: return GitHubOAuthCallback(
                code = null,
                state = null,
                error = "invalid_request",
                errorDescription = "GitHub sign-in callback was malformed.",
                isWellFormed = false
            )
        return GitHubOAuthCallback(
            code = params["code"]?.takeIf { it.isNotBlank() },
            state = params["state"]?.takeIf { it.isNotBlank() },
            error = params["error"]?.takeIf { it.isNotBlank() },
            errorDescription = params["error_description"]?.takeIf { it.isNotBlank() }
        )
    }
}

data class PersonalAccessTokenValidation(
    val login: String,
    val name: String?,
    val avatarUrl: String?,
    val scopes: List<String>
)

/**
 * Pre-filled classic personal access token creation link. GitHub opens its
 * own token page with every classic scope GitHub-Rock uses pre-selected;
 * the user reviews, can uncheck dangerous scopes, creates the token
 * themselves and pastes it back into the app. The app never creates,
 * receives or transmits the token anywhere else.
 */
object ClassicTokenCreation {
    fun url(scopes: String = GITHUB_OAUTH_SCOPES): String {
        val encodedScopes = scopes.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(",") { it.replace(":", "%3A") }
        return "https://github.com/settings/tokens/new" +
            "?scopes=$encodedScopes&description=GitHub-Rock"
    }
}

object PersonalAccessTokens {
    /** Returns the trimmed token, or null when it cannot be a GitHub token. */
    fun normalize(raw: String): String? {
        val token = raw.trim().removePrefix("Bearer ").removePrefix("bearer ").trim()
        if (token.length < 20 || token.any { it.isWhitespace() }) return null
        return token
    }

    fun parseValidation(userJson: String, scopesHeader: String?): PersonalAccessTokenValidation? {
        val root = runCatching { Json.parseToJsonElement(userJson).jsonObject }.getOrNull()
            ?: return null
        val login = root["login"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            ?: return null
        return PersonalAccessTokenValidation(
            login = login,
            name = root["name"]?.jsonPrimitive?.contentOrNull,
            avatarUrl = root["avatar_url"]?.jsonPrimitive?.contentOrNull,
            scopes = parseScopes(scopesHeader)
        )
    }

    fun parseScopes(scopesHeader: String?): List<String> =
        OAuthScopes.parseGrantedScopes(scopesHeader)
}

/**
 * Validates a pasted personal access token directly against GitHub's
 * `/user` endpoint. Uses the plain auth client so a previously stored
 * session token can never replace the token being checked. The token is
 * only ever entered in the app UI and stored in encrypted storage.
 */
@Singleton
class GitHubPersonalAccessTokenValidator @Inject constructor(
    @Named("authClient") private val client: OkHttpClient
) {
    suspend fun validate(token: String): PersonalAccessTokenValidation =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("https://api.github.com/user")
                .header("Accept", "application/vnd.github+json")
                .header("Authorization", "Bearer $token")
                .header("X-GitHub-API-Version", BuildConfig.GITHUB_API_VERSION)
                .build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw DeviceFlowException(
                        when (response.code) {
                            401 -> "GitHub rejected this token. Check that it is complete and has not expired or been revoked."
                            403 -> "GitHub denied this token or the API rate limit was reached. Please retry later."
                            else -> "GitHub could not validate this token (HTTP ${response.code})."
                        }
                    )
                }
                PersonalAccessTokens.parseValidation(body, response.header("X-OAuth-Scopes"))
                    ?: throw DeviceFlowException("GitHub did not return an account for this token.")
            }
        }
}

/**
 * OAuth scope helpers following GitHub's "Scopes for OAuth apps" docs.
 * Granted scopes can be less than requested; [missingScopes] lets callers
 * explain reduced functionality and offer to re-request. Normalized
 * scopes are understood: a broader granted scope satisfies narrower ones
 * (for example `user` includes `user:email` and `user:follow`, and
 * `repo` includes `public_repo` and `security_events`).
 */
object OAuthScopes {
    /** Scopes that can delete or administer account resources. */
    fun isDangerous(scope: String): Boolean =
        scope == "delete_repo" || scope == "delete:packages" ||
            scope.startsWith("admin:")

    /** Dangerous scopes already present on a granted/pasted token. */
    fun dangerousScopes(granted: Collection<String>): List<String> =
        granted.map { it.trim() }.filter { isDangerous(it) }.distinct()

    private val impliedBy: Map<String, Set<String>> = mapOf(
        "user" to setOf("read:user", "user:email", "user:follow"),
        "repo" to setOf("public_repo", "repo:status", "repo_deployment", "repo:invite", "security_events"),
        "public_repo" to setOf("repo:status", "repo_deployment"),
        "write:org" to setOf("read:org"),
        "write:discussion" to setOf("read:discussion"),
        "admin:org" to setOf("write:org", "read:org"),
        "project" to setOf("read:project"),
        "write:packages" to setOf("read:packages"),
        "admin:public_key" to setOf("write:public_key", "read:public_key"),
        "write:public_key" to setOf("read:public_key"),
        "admin:repo_hook" to setOf("write:repo_hook", "read:repo_hook"),
        "write:repo_hook" to setOf("read:repo_hook"),
        "admin:org_hook" to setOf("write:org_hook", "read:org_hook"),
        "write:org_hook" to setOf("read:org_hook")
    )

    fun expand(granted: Collection<String>): Set<String> {
        val result = granted.map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        var changed = true
        while (changed) {
            changed = false
            for (scope in result.toList()) {
                impliedBy[scope]?.forEach { if (result.add(it)) changed = true }
            }
        }
        return result
    }

    fun satisfies(granted: Collection<String>, required: String): Boolean =
        required in expand(granted)

    fun missingScopes(granted: Collection<String>, requested: Collection<String>): List<String> {
        val expanded = expand(granted)
        return requested.filter { it !in expanded }
    }

    /**
     * Parse granted scopes from a token response `scope` field or an
     * `X-OAuth-Scopes` header. Token responses are space-separated;
     * the header is comma-separated. Both forms are accepted.
     */
    fun parseGrantedScopes(raw: String?): List<String> =
        raw.orEmpty().split(',', ' ', '\t')
            .map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    /**
     * Honest note when GitHub granted fewer classic OAuth scopes than
     * requested (users can reduce scopes during authorization, and scopes
     * can be revoked later). Returns null when nothing is missing, and
     * also when no classic scopes were reported at all — GitHub App and
     * fine-grained tokens report no OAuth scopes, so an empty or
     * `offline_access`-only grant must not be reported as reduced.
     */
    fun reducedGrantNote(
        granted: Collection<String>,
        requested: Collection<String>
    ): String? {
        val classic = granted.filter { it != "offline_access" }
        if (classic.isEmpty()) return null
        // GitHub Rock intentionally requests its full permission list and
        // GitHub shows that list for approval during sign-in, so warning
        // again about those same scopes only covers the home screen with a
        // long alarm the user already accepted. Warn only about dangerous
        // scopes beyond the requested list (for example a pasted token
        // broader than the app asked for).
        val unexpectedDangerous = dangerousScopes(classic)
            .filter { it !in requested }
        if (unexpectedDangerous.isNotEmpty()) {
            return "Warning: this sign-in has extra dangerous permissions " +
                "(${unexpectedDangerous.joinToString(", ")}), which can delete " +
                "repositories/packages and administer organizations, keys " +
                "and hooks. Only keep them if you approved them on GitHub; " +
                "otherwise revoke that app/token on GitHub and sign in again."
        }
        val missing = missingScopes(classic, requested)
        if (missing.isEmpty()) return null
        return "GitHub granted fewer permissions than requested " +
            "(missing: ${missing.joinToString(", ")}). Some features may be " +
            "unavailable until you sign in again and approve the full access."
    }
}
