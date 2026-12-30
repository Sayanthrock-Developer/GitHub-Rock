package com.sayanthrock.githubrock.data.auth

import com.sayanthrock.githubrock.BuildConfig
import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.model.DeviceTokenResponse
import com.sayanthrock.githubrock.core.security.StoredAccount
import com.sayanthrock.githubrock.core.security.StoredTokens
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.core.network.GitHubAuthApi
import com.sayanthrock.githubrock.data.backend.BackendGateway
import java.io.IOException
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class DeviceFlowException(message: String) : IllegalStateException(message)
/**
 * Classic OAuth App scopes requested at sign-in. At the owner's explicit
 * request (2026-12-30) this is the full classic scope list shown on
 * GitHub's permission screen: repo, workflow, notifications, user,
 * admin:org, gist, project, write:packages, delete:packages,
 * delete_repo, admin:org_hook, admin:public_key,
 * admin:ssh_signing_key, admin:gpg_key, admin:repo_hook, codespace,
 * read:audit_log and copilot, plus the narrower read:org,
 * read:discussion, read:project and read:packages scopes existing
 * features already used, plus write:discussion for Discussion poll
 * votes and accepted answers (includes read:discussion). This
 * includes dangerous scopes
 * (delete_repo, delete:packages and admin:*): a token granted these
 * can delete repositories/packages and administer organizations,
 * keys and hooks, so the user must approve them on GitHub's own
 * permission screen and can revoke them there at any time. The
 * Sayanth Rock Mobile GitHub App path cannot request classic OAuth
 * scopes (GitHub supports only offline_access for GitHub Apps); its
 * access comes from the app's fine-grained permissions plus the
 * repositories/organizations where the user installs it.
 */
internal const val GITHUB_OAUTH_SCOPES =
    "repo workflow notifications user admin:org gist project write:packages delete:packages delete_repo admin:org_hook admin:public_key admin:ssh_signing_key admin:gpg_key admin:repo_hook codespace read:audit_log copilot read:org read:discussion read:project read:packages write:discussion"
private enum class DeviceFlowTransport { Backend, DirectGitHub }

@Singleton
class DeviceFlowAuthRepository @Inject constructor(private val api: GitHubAuthApi, private val tokenStore: TokenStore, private val backendGateway: BackendGateway, private val personalAccessTokenValidator: GitHubPersonalAccessTokenValidator) {
    val isConfigured: Boolean get() = backendGateway.isConfigured || BuildConfig.GITHUB_CLIENT_ID.isNotBlank() || FirebaseGitHubAuthConfig.isConfigured
    val isWebOAuthConfigured: Boolean get() = backendGateway.isConfigured
    val configuredBackendEndpoint: String? get() = backendGateway.configuredEndpoint
    val hasSession: Boolean get() = tokenStore.read() != null
    val accounts: List<StoredAccount> get() = tokenStore.accounts()
    val activeAccountId: String? get() = tokenStore.activeAccountId()
    val activeOrganization: String? get() = tokenStore.activeOrganization()
    val guestMode: Boolean get() = tokenStore.guestMode()
    fun setGuestMode(guest: Boolean) = tokenStore.setGuestMode(guest)
    private val pollMutex = Mutex()
    private val refreshMutex = Mutex()
    private var lastTokenRequestAtMillis = 0L
    private var requiredIntervalSeconds = MINIMUM_POLL_INTERVAL_SECONDS
    @Volatile private var activeTransport = DeviceFlowTransport.DirectGitHub
    /**
     * Reduced-grant note from the most recent token response, when GitHub
     * granted fewer classic OAuth scopes than requested. Null for GitHub
     * App tokens (no OAuth scopes) and full grants. UI reads this after
     * sign-in so reduced functionality is explained, not silent.
     */
    @Volatile var lastReducedGrantNote: String? = null
        private set

    suspend fun begin(): DeviceCodeResponse {
        check(isConfigured) { "Connect GitHub Rock Backend or add GITHUB_CLIENT_ID before using GitHub login." }
        val device = if (GitHubAppConfig.isGitHubAppClientId(BuildConfig.GITHUB_CLIENT_ID)) {
            // Sayanth Rock Mobile is a GitHub App: use its public client ID
            // directly for quick Device Flow login. If Device Flow is not yet
            // enabled in the GitHub App settings, fall back to the existing
            // backend path instead of blocking login.
            try { requestDirectDeviceCode().also { activeTransport = DeviceFlowTransport.DirectGitHub } }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (appFailure: Exception) {
                if (!backendGateway.isConfigured) throw DeviceFlowException("Sayanth Rock Mobile Device Flow could not start. Enable Device Flow in the Sayanth Rock Mobile GitHub App settings, then try again.")
                try { backendGateway.startDeviceFlow().also { activeTransport = DeviceFlowTransport.Backend } }
                catch (cancelled: CancellationException) { throw cancelled }
                catch (backendFailure: Exception) {
                    throw DeviceFlowException(
                        "GitHub login could not start. Enable Device Flow in the Sayanth Rock Mobile GitHub App settings " +
                            "(Identifying and authorizing users), or connect a working GitHub Rock Backend, then try again. " +
                            "Backend error: ${backendFailure.message ?: "connection failed"}"
                    )
                }
            }
        } else if (backendGateway.isConfigured) try { backendGateway.startDeviceFlow().also { activeTransport = DeviceFlowTransport.Backend } } catch (cancelled: CancellationException) { throw cancelled } catch (backendFailure: Exception) { if (BuildConfig.GITHUB_CLIENT_ID.isBlank()) throw DeviceFlowException("GitHub Rock Backend could not start login: ${backendFailure.message ?: "connection failed"}"); requestDirectDeviceCode().also { activeTransport = DeviceFlowTransport.DirectGitHub } } else requestDirectDeviceCode().also { activeTransport = DeviceFlowTransport.DirectGitHub }
        return device.also { pollMutex.withLock { requiredIntervalSeconds = it.interval.coerceAtLeast(MINIMUM_POLL_INTERVAL_SECONDS); lastTokenRequestAtMillis = elapsedRealtimeMillis() } }
    }

    suspend fun startWebAuthorization(state: String, codeChallenge: String): String { require(backendGateway.isConfigured) { "Connect GitHub Rock Backend to use browser-based GitHub sign-in." }; return backendGateway.startWebOAuth(state, codeChallenge) }
    /**
     * Validates a pasted personal access token against GitHub, then saves it
     * in encrypted storage as the active account.
     */
    suspend fun loginWithPersonalAccessToken(rawToken: String): PersonalAccessTokenValidation =
        validateAndSaveToken(rawToken, invalidMessage = "Enter a complete GitHub personal access token.")

    /**
     * Validates an OAuth access token obtained via Firebase GitHub sign-in
     * against GitHub, then saves it in encrypted storage as the active account.
     */
    suspend fun loginWithGitHubAccessToken(accessToken: String): PersonalAccessTokenValidation =
        validateAndSaveToken(accessToken, invalidMessage = "GitHub did not return a valid access token.")

    private suspend fun validateAndSaveToken(
        rawToken: String,
        invalidMessage: String
    ): PersonalAccessTokenValidation {
        val token = PersonalAccessTokens.normalize(rawToken)
            ?: throw DeviceFlowException(invalidMessage)
        val validation = personalAccessTokenValidator.validate(token)
        tokenStore.addAccount(
            StoredTokens(token, null, null, null),
            login = validation.login,
            name = validation.name,
            avatarUrl = validation.avatarUrl
        )
        return validation
    }
    suspend fun exchangeWebAuthorizationCode(code: String, codeVerifier: String, save: Boolean = true): StoredTokens {
        val response = backendGateway.exchangeWebOAuth(code, codeVerifier)
        val token = response.accessToken?.takeUnless { it.isBlank() }
            ?: throw DeviceFlowException(
                OAuthCallbackSecurity.gitHubCallbackError(response.error, response.errorDescription)
            )
        return response.toStoredTokens(token).also { if (save) tokenStore.save(it) }
    }
    suspend fun poll(device: DeviceCodeResponse, save: Boolean = true, onStatus: (String?) -> Unit = {}): StoredTokens { val deadline = Instant.now().epochSecond + device.expiresIn; var transientPollFailures = 0; while (Instant.now().epochSecond < deadline) { val response = try { requestTokenAtAllowedInterval(device) } catch (cancelled: CancellationException) { throw cancelled } catch (_: IOException) { onStatus("GitHub connection interrupted. Retrying…"); delay(1_000L); continue }
            catch (http: retrofit2.HttpException) {
                if (!isTransientPollHttpError(http.code())) throw http
                onStatus("GitHub is temporarily unavailable. Retrying…")
                if (++transientPollFailures >= MAX_TRANSIENT_POLL_RETRIES)
                    throw DeviceFlowException("GitHub is temporarily unavailable (HTTP ${http.code()}). Please try again in a moment.")
                delay(2_000L); continue
            }; transientPollFailures = 0; response.accessToken?.let { token -> return response.toStoredTokens(token).also { if (save) tokenStore.save(it) } }; when (response.error) { "authorization_pending" -> onStatus("Waiting for approval on GitHub…"); "slow_down" -> onStatus("GitHub requested slower polling. Still waiting…"); "expired_token" -> throw DeviceFlowException("The device code expired. Start login again."); "access_denied" -> throw DeviceFlowException("GitHub login was denied."); "device_flow_disabled" -> throw DeviceFlowException("Device Flow is disabled for Sayanth Rock Mobile. Enable Device Flow in the GitHub App settings (Identifying and authorizing users), then try again."); "incorrect_client_credentials" -> throw DeviceFlowException("This build or backend has an invalid GitHub OAuth client configuration."); "incorrect_device_code" -> throw DeviceFlowException("The device code is not valid. Start login again."); "unsupported_grant_type" -> throw DeviceFlowException("GitHub rejected the login request type. Update the app and try again."); else -> throw DeviceFlowException(response.errorDescription ?: "GitHub authentication failed.") } }; throw DeviceFlowException("The device code expired. Start login again.") }
    fun addAccount(tokens: StoredTokens, login: String? = null, name: String? = null, avatarUrl: String? = null): String = tokenStore.addAccount(tokens, login, name, avatarUrl)
    fun updateActiveAccount(login: String, name: String?, avatarUrl: String?) = tokenStore.updateActiveAccount(login, name, avatarUrl)
    fun switchAccount(accountId: String): Boolean = tokenStore.switchAccount(accountId).also { switched -> if (switched) tokenStore.setGuestMode(false) }
    fun removeAccount(accountId: String): Boolean = tokenStore.removeAccount(accountId)
    fun setOrganization(login: String?) { tokenStore.setActiveOrganization(login); if (hasSession) tokenStore.setGuestMode(false) }
    /**
     * Refresh the active account's expiring user token if needed.
     *
     * Refresh tokens are single-use and rotate: concurrent callers must
     * share one refresh (mutex + re-read inside the lock), and the rotated
     * pair is saved back to the same account it came from, even if the
     * user switches accounts while the request is in flight.
     *
     * Returns false only for a definitive dead session (no usable refresh
     * token, or GitHub answered bad_refresh_token). Transient failures
     * throw, so callers keep the saved session instead of signing out.
     */
    suspend fun refreshIfNeeded(): Boolean = refreshMutex.withLock {
        val accountId = tokenStore.activeAccountId() ?: return@withLock false
        val stored = tokenStore.accounts().firstOrNull { it.id == accountId }?.tokens
            ?: return@withLock false
        val now = Instant.now().epochSecond
        if (stored.accessExpiresAtEpochSeconds == null ||
            stored.accessExpiresAtEpochSeconds > now + SESSION_EXPIRY_SKEW_SECONDS
        ) return@withLock true
        if (!isRefreshTokenUsable(stored.refreshToken, stored.refreshExpiresAtEpochSeconds, now)) {
            return@withLock false
        }
        val response = refreshThroughBackendOrGitHub(requireNotNull(stored.refreshToken))
        val token = response.accessToken?.takeUnless { it.isBlank() }
        if (token == null) {
            if (response.error == "bad_refresh_token") return@withLock false
            throw IOException(
                "GitHub token refresh failed (${response.error ?: "no token returned"}). " +
                    "Your saved session was kept; try again."
            )
        }
        // If the account was removed during refresh, do not resurrect it.
        tokenStore.saveForAccount(accountId, response.toStoredTokens(token, stored))
        true
    }
    fun logout(): Boolean = activeAccountId?.let(tokenStore::removeAccount) ?: false
    /**
     * GitHub stopped accepting the active session: keep that account
     * saved for sign-in again instead of deleting it, and switch to
     * another saved account with a usable session when one exists.
     * Returns true when a usable session remains active.
     */
    fun markSessionExpired(): Boolean {
        tokenStore.markActiveAccountNeedsReauthentication()
        if (hasSession) return true
        val next = accounts.firstOrNull { !it.needsReauthentication } ?: return false
        return switchAccount(next.id) && hasSession
    }
    private suspend fun requestDirectDeviceCode(): DeviceCodeResponse { check(BuildConfig.GITHUB_CLIENT_ID.isNotBlank()) { "Add GITHUB_CLIENT_ID to local.properties before using direct GitHub login." }; return api.requestDeviceCode(BuildConfig.GITHUB_CLIENT_ID, GitHubAppConfig.deviceFlowScope(BuildConfig.GITHUB_CLIENT_ID, GITHUB_OAUTH_SCOPES)) }
    private suspend fun refreshThroughBackendOrGitHub(refreshToken: String): DeviceTokenResponse {
        // A refresh token is single-use. Once a request may have reached
        // GitHub, never present the same refresh token to a second path:
        // the first call may already have rotated it. Backend fallback is
        // only for a definitive error response, not a lost connection.
        if (GitHubAppConfig.isGitHubAppClientId(BuildConfig.GITHUB_CLIENT_ID) &&
            BuildConfig.GITHUB_CLIENT_ID.isNotBlank()
        ) {
            val direct = api.refreshToken(BuildConfig.GITHUB_CLIENT_ID, refreshToken = refreshToken)
            if (!direct.accessToken.isNullOrBlank() || direct.error == "bad_refresh_token") return direct
            if (!backendGateway.isConfigured) return direct
        }
        if (backendGateway.isConfigured) {
            return backendGateway.refreshToken(refreshToken)
        }
        if (BuildConfig.GITHUB_CLIENT_ID.isBlank()) {
            return DeviceTokenResponse(error = "refresh_unavailable")
        }
        return api.refreshToken(BuildConfig.GITHUB_CLIENT_ID, refreshToken = refreshToken)
    }
    private suspend fun requestTokenAtAllowedInterval(device: DeviceCodeResponse): DeviceTokenResponse = pollMutex.withLock { val now = elapsedRealtimeMillis(); val remaining = remainingPollDelayMillis(lastTokenRequestAtMillis, now, requiredIntervalSeconds); if (remaining > 0L) delay(remaining); lastTokenRequestAtMillis = elapsedRealtimeMillis(); val response = when (activeTransport) { DeviceFlowTransport.Backend -> backendGateway.pollDeviceFlow(device.deviceCode); DeviceFlowTransport.DirectGitHub -> api.requestToken(BuildConfig.GITHUB_CLIENT_ID, device.deviceCode) }; requiredIntervalSeconds = nextPollIntervalSeconds(requiredIntervalSeconds, response.error, SLOW_DOWN_INCREMENT_SECONDS, response.interval); response }
    private fun DeviceTokenResponse.toStoredTokens(token: String, previous: StoredTokens? = null): StoredTokens { val now = Instant.now().epochSecond; lastReducedGrantNote = OAuthScopes.reducedGrantNote(OAuthScopes.parseGrantedScopes(scope), GITHUB_OAUTH_SCOPES.split(' ')); return StoredTokens(token, refreshToken ?: previous?.refreshToken, expiresIn?.let { now + it }, refreshTokenExpiresIn?.let { now + it } ?: if (refreshToken == null) previous?.refreshExpiresAtEpochSeconds else null) }
    private companion object { const val MINIMUM_POLL_INTERVAL_SECONDS = 5; const val SLOW_DOWN_INCREMENT_SECONDS = 5; const val SESSION_EXPIRY_SKEW_SECONDS = 60L; const val MAX_TRANSIENT_POLL_RETRIES = 10 }
}
internal fun remainingPollDelayMillis(lastRequestAtMillis: Long, nowMillis: Long, intervalSeconds: Int): Long { val intervalMillis = intervalSeconds.coerceAtLeast(0) * 1_000L; if (lastRequestAtMillis <= 0L) return intervalMillis; return (intervalMillis - (nowMillis - lastRequestAtMillis)).coerceAtLeast(0L) }
private fun elapsedRealtimeMillis(): Long = System.nanoTime() / 1_000_000L
internal fun isTransientPollHttpError(code: Int): Boolean = code == 429 || code in 500..599
internal fun nextPollIntervalSeconds(currentIntervalSeconds: Int, error: String?, slowDownIncrementSeconds: Int = 5, serverIntervalSeconds: Int? = null): Int = if (error == "slow_down") maxOf(currentIntervalSeconds + slowDownIncrementSeconds, serverIntervalSeconds ?: 0) else currentIntervalSeconds
internal fun isRefreshTokenUsable(refreshToken: String?, refreshExpiresAtEpochSeconds: Long?, nowEpochSeconds: Long): Boolean = !refreshToken.isNullOrBlank() && (refreshExpiresAtEpochSeconds == null || refreshExpiresAtEpochSeconds > nowEpochSeconds + 60L)
