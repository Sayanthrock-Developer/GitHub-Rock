package com.sayanthrock.githubrock.data.auth

import com.sayanthrock.githubrock.BuildConfig
import com.sayanthrock.githubrock.core.security.GitLabAccountStore
import com.sayanthrock.githubrock.core.security.GitLabStoredAccount
import com.sayanthrock.githubrock.core.security.StoredTokens
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request

/**
 * GitLab OAuth 2.0 authorization-code + PKCE login.
 *
 * The browser step happens in the UI layer; this repository builds the
 * authorize URL, exchanges the returned code (with the PKCE verifier, no
 * client secret), loads `/api/v4/user`, and stores the connected account in
 * the encrypted [GitLabAccountStore].
 */
@Singleton
class GitLabAuthRepository @Inject constructor(
    @Named("authClient") private val client: OkHttpClient,
    private val json: Json,
    private val accountStore: GitLabAccountStore
) {
    val isConfigured: Boolean get() = BuildConfig.GITLAB_CLIENT_ID.isNotBlank()

    /**
     * Redirect URI registered for this build's GitLab application. Defaults
     * to the bundled legacy callback; the shared callback is used only when
     * explicitly configured for a registration that accepts it.
     */
    val redirectUri: String
        get() = GitLabOAuth.supportedRedirectUri(BuildConfig.GITLAB_REDIRECT_URI)
    val accounts: List<GitLabStoredAccount> get() = accountStore.accounts()
    val activeAccountId: String? get() = accountStore.activeAccountId()
    val activeAccount: GitLabStoredAccount? get() = accountStore.activeAccount()

    fun authorizationUrl(state: String, codeChallenge: String): String {
        if (!isConfigured) throw GitLabAuthException(GitLabOAuth.NOT_CONFIGURED_MESSAGE)
        return GitLabOAuth.authorizeUrl(BuildConfig.GITLAB_CLIENT_ID, state, codeChallenge, redirectUri)
    }

    suspend fun completeLogin(
        code: String,
        codeVerifier: String,
        redirectUri: String = this.redirectUri
    ): GitLabStoredAccount {
        if (!isConfigured) throw GitLabAuthException(GitLabOAuth.NOT_CONFIGURED_MESSAGE)
        require(redirectUri in GitLabOAuth.SUPPORTED_REDIRECT_URIS) {
            "Unsupported GitLab redirect URI."
        }
        val token = exchange(
            FormBody.Builder()
                .add("client_id", BuildConfig.GITLAB_CLIENT_ID.trim())
                .add("code", code)
                .add("grant_type", "authorization_code")
                .add("redirect_uri", redirectUri)
                .add("code_verifier", codeVerifier)
                .build()
        )
        val user = currentUser(token.accessToken)
        return accountStore.addAccount(user, token.toStoredTokens())
    }

    /** Refreshes the active GitLab session when its access token is expiring. */
    suspend fun refreshActiveAccountIfNeeded(): Boolean {
        val account = accountStore.activeAccount() ?: return false
        val now = Instant.now().epochSecond
        val expiry = account.tokens.accessExpiresAtEpochSeconds
        if (expiry == null || expiry > now + EXPIRY_SKEW_SECONDS) return true
        val refreshToken = account.tokens.refreshToken?.takeIf(String::isNotBlank) ?: return false
        if (!isConfigured) return false
        return try {
            val token = exchange(
                FormBody.Builder()
                    .add("client_id", BuildConfig.GITLAB_CLIENT_ID.trim())
                    .add("refresh_token", refreshToken)
                    .add("grant_type", "refresh_token")
                    .add("redirect_uri", redirectUri)
                    .build()
            )
            accountStore.updateTokens(account.id, token.toStoredTokens(previousRefreshToken = refreshToken))
            true
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    fun switchAccount(accountId: String): Boolean = accountStore.switchAccount(accountId)

    /** Revokes the token on GitLab when possible, then removes the local session. */
    suspend fun removeAccount(accountId: String): Boolean {
        val account = accountStore.accounts().firstOrNull { it.id == accountId } ?: return false
        if (isConfigured) {
            try {
                postForm(
                    GitLabOAuth.REVOKE_URL,
                    FormBody.Builder()
                        .add("client_id", BuildConfig.GITLAB_CLIENT_ID.trim())
                        .add("token", account.tokens.accessToken)
                        .build()
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Local removal must still succeed if GitLab is unreachable.
            }
        }
        return accountStore.removeAccount(accountId)
    }

    private suspend fun exchange(form: FormBody): GitLabTokenResponse =
        GitLabOAuth.parseTokenResponse(postForm(GitLabOAuth.TOKEN_URL, form), json)

    private suspend fun currentUser(accessToken: String): GitLabUser {
        val body = execute(
            Request.Builder()
                .url(GitLabOAuth.CURRENT_USER_URL)
                .header("Authorization", "Bearer $accessToken")
                .header("Accept", "application/json")
                .get()
                .build()
        )
        return GitLabOAuth.parseCurrentUser(body, json)
    }

    private suspend fun postForm(url: String, form: FormBody): String = execute(
        Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .post(form)
            .build()
    )

    private suspend fun execute(request: Request): String = withContext(Dispatchers.IO) {
        try {
            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw GitLabAuthException(GitLabOAuth.errorMessage(body, response.code, json))
                }
                body
            }
        } catch (error: IOException) {
            throw GitLabAuthException("Network unavailable. Check your connection and retry GitLab login.")
        }
    }

    private fun GitLabTokenResponse.toStoredTokens(previousRefreshToken: String? = null): StoredTokens {
        val issuedAt = createdAtEpochSeconds ?: Instant.now().epochSecond
        return StoredTokens(
            accessToken = accessToken,
            refreshToken = refreshToken ?: previousRefreshToken,
            accessExpiresAtEpochSeconds = expiresInSeconds?.let { issuedAt + it },
            // GitLab does not return a refresh-token expiry in this response.
            refreshExpiresAtEpochSeconds = null
        )
    }

    private companion object {
        const val EXPIRY_SKEW_SECONDS = 60L
    }
}
