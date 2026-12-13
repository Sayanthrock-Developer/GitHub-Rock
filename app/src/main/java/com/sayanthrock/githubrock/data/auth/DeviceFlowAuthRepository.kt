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
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

class DeviceFlowException(message: String) : IllegalStateException(message)
enum class SessionRefreshResult { Valid, Refreshed, TransientFailure, Expired }
private sealed interface RefreshAttempt {
    data class Success(val response: DeviceTokenResponse) : RefreshAttempt
    data object Transient : RefreshAttempt
    data object Rejected : RefreshAttempt
}
internal const val GITHUB_OAUTH_SCOPES = "repo workflow read:user user:email read:org notifications user:follow"
private enum class DeviceFlowTransport { Backend, DirectGitHub }

@Singleton
class DeviceFlowAuthRepository @Inject constructor(private val api: GitHubAuthApi, private val tokenStore: TokenStore, private val backendGateway: BackendGateway, private val personalAccessTokenValidator: GitHubPersonalAccessTokenValidator) {
    val isConfigured: Boolean get() = backendGateway.isConfigured || BuildConfig.GITHUB_CLIENT_ID.isNotBlank()
    val isWebOAuthConfigured: Boolean get() = backendGateway.isConfigured
    val hasSession: Boolean get() = tokenStore.read() != null
    val accounts: List<StoredAccount> get() = tokenStore.accounts()
    val activeAccountId: String? get() = tokenStore.activeAccountId()
    val activeOrganization: String? get() = tokenStore.activeOrganization()
    val guestMode: Boolean get() = tokenStore.guestMode()
    fun setGuestMode(guest: Boolean) = tokenStore.setGuestMode(guest)
    private val pollMutex = Mutex()
    private val wakePollChannel = Channel<Unit>(Channel.CONFLATED)
    private var lastTokenRequestAtMillis = 0L
    private var requiredIntervalSeconds = MINIMUM_POLL_INTERVAL_SECONDS
    @Volatile private var activeTransport = DeviceFlowTransport.DirectGitHub

    /** Wakes an active Device Flow poll sleep immediately (e.g. when returning from browser). */
    fun wakePoll() {
        wakePollChannel.trySend(Unit)
    }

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
        return device.also {
            wakePollChannel.tryReceive()
            pollMutex.withLock {
                requiredIntervalSeconds = it.interval.coerceAtLeast(MINIMUM_POLL_INTERVAL_SECONDS)
                lastTokenRequestAtMillis = elapsedRealtimeMillis()
            }
        }
    }

    suspend fun startWebAuthorization(state: String, codeChallenge: String): String { require(backendGateway.isConfigured) { "Connect GitHub Rock Backend to use browser-based GitHub sign-in." }; return backendGateway.startWebOAuth(state, codeChallenge) }
    /**
     * Last-resort sign-in: validate a pasted personal access token against
     * GitHub, then save it in encrypted storage as the active account.
     */
    suspend fun loginWithPersonalAccessToken(rawToken: String): PersonalAccessTokenValidation {
        val token = PersonalAccessTokens.normalize(rawToken)
            ?: throw DeviceFlowException("Enter a complete GitHub personal access token.")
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
            }; transientPollFailures = 0; response.accessToken?.let { token -> return response.toStoredTokens(token).also { if (save) tokenStore.save(it) } }; when (response.error) { "authorization_pending" -> onStatus("Waiting for approval on GitHub…"); "slow_down" -> onStatus("GitHub requested slower polling. Still waiting…"); "expired_token" -> throw DeviceFlowException("The device code expired. Start login again."); "access_denied" -> throw DeviceFlowException("GitHub login was denied."); "device_flow_disabled" -> throw DeviceFlowException("Device Flow is disabled for Sayanth Rock Mobile. Enable Device Flow in the GitHub App settings (Identifying and authorizing users), then try again."); "incorrect_client_credentials" -> throw DeviceFlowException("This build or backend has an invalid GitHub OAuth client configuration."); else -> throw DeviceFlowException(response.errorDescription ?: "GitHub authentication failed.") } }; throw DeviceFlowException("The device code expired. Start login again.") }
    fun addAccount(tokens: StoredTokens, login: String? = null, name: String? = null, avatarUrl: String? = null): String = tokenStore.addAccount(tokens, login, name, avatarUrl)
    fun updateActiveAccount(login: String, name: String?, avatarUrl: String?) = tokenStore.updateActiveAccount(login, name, avatarUrl)
    fun switchAccount(accountId: String): Boolean = tokenStore.switchAccount(accountId)
    fun removeAccount(accountId: String): Boolean = tokenStore.removeAccount(accountId)
    fun setOrganization(login: String?) { tokenStore.setActiveOrganization(login); if (hasSession) tokenStore.setGuestMode(false) }
    suspend fun refreshIfNeeded(): Boolean {
        val result = ensureValidSession()
        return result == SessionRefreshResult.Valid || result == SessionRefreshResult.Refreshed
    }

    suspend fun ensureValidSession(): SessionRefreshResult {
        val stored = tokenStore.read() ?: return SessionRefreshResult.Expired
        val now = Instant.now().epochSecond
        if (stored.accessExpiresAtEpochSeconds == null || stored.accessExpiresAtEpochSeconds > now + SESSION_EXPIRY_SKEW_SECONDS) {
            return SessionRefreshResult.Valid
        }
        if (!isRefreshTokenUsable(stored.refreshToken, stored.refreshExpiresAtEpochSeconds, now)) {
            return SessionRefreshResult.Expired
        }
        return attemptRefresh(requireNotNull(stored.refreshToken), stored)
    }

    fun logout(): Boolean = activeAccountId?.let(tokenStore::removeAccount) ?: false
    private suspend fun requestDirectDeviceCode(): DeviceCodeResponse { check(BuildConfig.GITHUB_CLIENT_ID.isNotBlank()) { "Add GITHUB_CLIENT_ID to local.properties before using direct GitHub login." }; return api.requestDeviceCode(BuildConfig.GITHUB_CLIENT_ID, GitHubAppConfig.deviceFlowScope(BuildConfig.GITHUB_CLIENT_ID, GITHUB_OAUTH_SCOPES)) }

    private suspend fun attemptRefresh(refreshToken: String, previous: StoredTokens): SessionRefreshResult {
        var sawTransient = false
        suspend fun tryStep(call: suspend () -> DeviceTokenResponse): SessionRefreshResult? {
            return when (val attempt = runRefreshCall(call)) {
                is RefreshAttempt.Success -> {
                    val token = requireNotNull(attempt.response.accessToken)
                    tokenStore.save(attempt.response.toStoredTokens(token, previous))
                    SessionRefreshResult.Refreshed
                }
                RefreshAttempt.Transient -> {
                    sawTransient = true
                    null
                }
                RefreshAttempt.Rejected -> null
            }
        }
        if (GitHubAppConfig.isGitHubAppClientId(BuildConfig.GITHUB_CLIENT_ID) && BuildConfig.GITHUB_CLIENT_ID.isNotBlank()) {
            tryStep { api.refreshToken(BuildConfig.GITHUB_CLIENT_ID, refreshToken = refreshToken) }?.let { return it }
        }
        if (backendGateway.isConfigured) {
            tryStep { backendGateway.refreshToken(refreshToken) }?.let { return it }
        }
        if (!GitHubAppConfig.isGitHubAppClientId(BuildConfig.GITHUB_CLIENT_ID) && BuildConfig.GITHUB_CLIENT_ID.isNotBlank()) {
            tryStep { api.refreshToken(BuildConfig.GITHUB_CLIENT_ID, refreshToken = refreshToken) }?.let { return it }
        }
        return if (sawTransient) SessionRefreshResult.TransientFailure else SessionRefreshResult.Expired
    }

    private suspend fun runRefreshCall(call: suspend () -> DeviceTokenResponse): RefreshAttempt = try {
        val response = call()
        when {
            !response.accessToken.isNullOrBlank() -> RefreshAttempt.Success(response)
            response.error in setOf("temporarily_unavailable", "slow_down") -> RefreshAttempt.Transient
            else -> RefreshAttempt.Rejected
        }
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (_: IOException) {
        RefreshAttempt.Transient
    } catch (http: retrofit2.HttpException) {
        if (isTransientPollHttpError(http.code())) RefreshAttempt.Transient else RefreshAttempt.Rejected
    } catch (_: Exception) {
        RefreshAttempt.Rejected
    }

    private suspend fun requestTokenAtAllowedInterval(device: DeviceCodeResponse): DeviceTokenResponse = pollMutex.withLock {
        while (true) {
            val remaining = remainingPollDelayMillis(lastTokenRequestAtMillis, elapsedRealtimeMillis(), requiredIntervalSeconds)
            if (remaining <= 0L) break
            withTimeoutOrNull(remaining) { wakePollChannel.receive() }
        }
        lastTokenRequestAtMillis = elapsedRealtimeMillis()
        val response = when (activeTransport) {
            DeviceFlowTransport.Backend -> backendGateway.pollDeviceFlow(device.deviceCode)
            DeviceFlowTransport.DirectGitHub -> api.requestToken(BuildConfig.GITHUB_CLIENT_ID, device.deviceCode)
        }
        requiredIntervalSeconds = nextPollIntervalSeconds(requiredIntervalSeconds, response.error, SLOW_DOWN_INCREMENT_SECONDS)
        response
    }
    private fun DeviceTokenResponse.toStoredTokens(token: String, previous: StoredTokens? = null): StoredTokens { val now = Instant.now().epochSecond; return StoredTokens(token, refreshToken ?: previous?.refreshToken, expiresIn?.let { now + it }, refreshTokenExpiresIn?.let { now + it } ?: previous?.refreshExpiresAtEpochSeconds) }
    private companion object { const val MINIMUM_POLL_INTERVAL_SECONDS = 5; const val SLOW_DOWN_INCREMENT_SECONDS = 5; const val SESSION_EXPIRY_SKEW_SECONDS = 60L; const val MAX_TRANSIENT_POLL_RETRIES = 10 }
}
internal fun remainingPollDelayMillis(lastRequestAtMillis: Long, nowMillis: Long, intervalSeconds: Int): Long { val intervalMillis = intervalSeconds.coerceAtLeast(0) * 1_000L; if (lastRequestAtMillis <= 0L) return intervalMillis; return (intervalMillis - (nowMillis - lastRequestAtMillis)).coerceAtLeast(0L) }
private fun elapsedRealtimeMillis(): Long = System.nanoTime() / 1_000_000L
internal fun isTransientPollHttpError(code: Int): Boolean = code == 429 || code in 500..599
internal fun nextPollIntervalSeconds(currentIntervalSeconds: Int, error: String?, slowDownIncrementSeconds: Int = 5): Int = if (error == "slow_down") currentIntervalSeconds + slowDownIncrementSeconds else currentIntervalSeconds
internal fun isRefreshTokenUsable(refreshToken: String?, refreshExpiresAtEpochSeconds: Long?, nowEpochSeconds: Long): Boolean = !refreshToken.isNullOrBlank() && (refreshExpiresAtEpochSeconds == null || refreshExpiresAtEpochSeconds > nowEpochSeconds + 60L)
