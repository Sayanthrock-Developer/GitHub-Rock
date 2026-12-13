package com.sayanthrock.githubrock.ui

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.build.WorkflowMonitorScheduler
import com.sayanthrock.githubrock.core.model.*
import com.sayanthrock.githubrock.core.security.StoredAccount
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.core.navigation.normalizedGitHubLogin
import com.sayanthrock.githubrock.data.auth.DeviceFlowAuthRepository
import com.sayanthrock.githubrock.data.auth.GitHubOAuthCallbackParser
import com.sayanthrock.githubrock.data.auth.GitHubPkce
import com.sayanthrock.githubrock.data.auth.GitLabAuthRepository
import com.sayanthrock.githubrock.data.auth.GitLabOAuth
import com.sayanthrock.githubrock.data.auth.OAuthCallbackGate
import com.sayanthrock.githubrock.data.auth.OAuthCallbackSecurity
import com.sayanthrock.githubrock.data.auth.OAuthProvider
import com.sayanthrock.githubrock.data.auth.SessionRefreshResult
import com.sayanthrock.githubrock.data.local.DashboardCacheStore
import com.sayanthrock.githubrock.data.repository.GitHubNotificationsRepository
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.notifications.NotificationSyncScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val OAUTH_STATE_EXPIRY_MS = 10 * 60 * 1000L
private const val OAUTH_STATE_KEY = "pending_web_oauth_state"
private const val OAUTH_VERIFIER_KEY = "pending_web_oauth_verifier"
private const val OAUTH_CREATED_AT_KEY = "pending_web_oauth_created_at"
private const val GITLAB_OAUTH_STATE_KEY = "pending_gitlab_oauth_state"
private const val GITLAB_OAUTH_VERIFIER_KEY = "pending_gitlab_oauth_verifier"
private const val GITLAB_OAUTH_CREATED_AT_KEY = "pending_gitlab_oauth_created_at"
private const val GITLAB_OAUTH_REDIRECT_KEY = "pending_gitlab_oauth_redirect_uri"
private const val PROCESSED_OAUTH_CALLBACKS_KEY = "processed_oauth_callbacks"

enum class AppMode { Connected, Guest }
data class DeviceAuthState(
    val code: DeviceCodeResponse? = null,
    val authorizationUrl: String? = null,
    val gitLabAuthorizationUrl: String? = null,
    val status: String? = null,
    val error: String? = null,
    val retryWithBrowser: Boolean = false,
    val retryWithGitLab: Boolean = false,
    val retryWithToken: Boolean = false,
    val autoOpenVerificationUrl: Boolean = false
)
data class ProfileExplorerState(val snapshot: GitHubProfileSnapshot? = null, val loading: Boolean = false, val error: String? = null)
data class MainUiState(
    val mode: AppMode? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val profile: GitHubUser? = null,
    val repositories: List<GitHubRepositoryModel> = emptyList(),
    val workflowRuns: List<WorkflowRun> = emptyList(),
    val rateLimit: RateLimit? = null,
    val profileExplorer: ProfileExplorerState = ProfileExplorerState(),
    val auth: DeviceAuthState = DeviceAuthState(),
    val message: String? = null,
    val loadingMoreRepositories: Boolean = false,
    val repositoriesEndReached: Boolean = false,
    val unreadNotificationCount: Int = 0,
    val savedAccounts: List<StoredAccount> = emptyList()
)

@HiltViewModel
class MainViewModel @Inject constructor(
    private val authRepository: DeviceFlowAuthRepository,
    private val gitLabAuthRepository: GitLabAuthRepository,
    private val githubRepository: GitHubRepository,
    private val dashboardCacheStore: DashboardCacheStore,
    private val monitorScheduler: WorkflowMonitorScheduler,
    private val notificationsRepository: GitHubNotificationsRepository,
    private val notificationScheduler: NotificationSyncScheduler,
    private val savedStateHandle: SavedStateHandle
) : ViewModel() {
    // Resolve the session synchronously so a returning user never sees the
    // login screen for a frame before the home screen appears.
    private val _state = MutableStateFlow(
        when {
            authRepository.guestMode -> MainUiState(mode = AppMode.Guest, isLoading = true, savedAccounts = authRepository.accounts)
            authRepository.hasSession -> MainUiState(mode = AppMode.Connected, isLoading = true, savedAccounts = authRepository.accounts)
            else -> MainUiState(savedAccounts = authRepository.accounts)
        }
    )
    val state: StateFlow<MainUiState> = _state.asStateFlow()
    val loginConfigured: Boolean get() = authRepository.isConfigured
    val browserLoginConfigured: Boolean get() = authRepository.isWebOAuthConfigured
    val gitLabLoginConfigured: Boolean get() = gitLabAuthRepository.isConfigured
    private var authJob: Job? = null
    private var webOAuthTimeoutJob: Job? = null
    private var searchJob: Job? = null
    private var refreshJob: Job? = null
    private var sessionJob: Job? = null
    private var rememberJob: Job? = null
    private var profileJob: Job? = null
    private var pendingRefresh = false
    private var deviceCodeDeadlineEpochSeconds = 0L
    private val oauthCallbackGate = OAuthCallbackGate().also { gate ->
        savedStateHandle.get<ArrayList<String>>(PROCESSED_OAUTH_CALLBACKS_KEY)
            ?.let { gate.restore(it, System.currentTimeMillis()) }
    }
    private var lastSearchOptions: RepositorySearchOptions? = null
    private var repositoryPage = 1
    private var loadMoreRetryAfterMillis = 0L

    init {
        // Keep a saved GitLab session fresh too; GitHub and GitLab storage
        // stay completely separate.
        viewModelScope.launch { runCatchingPreservingCancellation { gitLabAuthRepository.refreshActiveAccountIfNeeded() } }
        if (authRepository.guestMode) continueAsGuest() else if (authRepository.hasSession) connectExistingSession()
    }

    /** Normal quick login: 1-tap GitHub Device Flow with automatic browser launch. */
    fun startLogin() = startDeviceCodeLogin()

    fun startQuickDeviceCodeLogin() = startDeviceCodeLogin(autoOpenBrowser = true)

    fun startDeviceCodeLogin() = startDeviceCodeLogin(autoOpenBrowser = false)

    private fun startDeviceCodeLogin(autoOpenBrowser: Boolean) {
        clearPendingWebOAuth()
        clearPendingGitLabOAuth()
        cancelDataJobs()
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, isRefreshing = false, message = null, auth = DeviceAuthState(status = "Requesting a one-time code…")) }
            try {
                startDeviceCodeLoginInternal(autoOpenBrowser)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                reportAuthFailure(error)
            }
        }
    }

    fun consumeAutoOpenVerificationUrl() {
        _state.update { it.copy(auth = it.auth.copy(autoOpenVerificationUrl = false)) }
    }

    fun startBrowserLogin() {
        // Browser OAuth is a secondary option and needs the backend. If it is
        // not configured, fall straight back to the normal quick login instead
        // of showing a disabled or failing primary path.
        if (!authRepository.isWebOAuthConfigured) {
            startDeviceCodeLogin()
            return
        }
        // Browser login is prepared in-app. The external browser is opened only when
        // the user explicitly taps "Open GitHub authorization".
        clearPendingGitLabOAuth()
        cancelDataJobs()
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    isLoading = true,
                    isRefreshing = false,
                    message = null,
                    auth = DeviceAuthState(status = "Preparing secure GitHub sign-in…")
                )
            }
            try {
                val verifier = GitHubPkce.generateCodeVerifier()
                val challenge = GitHubPkce.codeChallenge(verifier)
                val state = GitHubPkce.generateState()
                savedStateHandle[OAUTH_STATE_KEY] = state
                savedStateHandle[OAUTH_VERIFIER_KEY] = verifier
                savedStateHandle[OAUTH_CREATED_AT_KEY] = System.currentTimeMillis()

                val authorizationUrl = authRepository.startWebAuthorization(state, challenge)
                _state.update {
                    it.copy(
                        isLoading = false,
                        auth = DeviceAuthState(
                            authorizationUrl = authorizationUrl,
                            status = "Ready. Tap Open GitHub authorization to continue."
                        )
                    )
                }
                startWebOAuthWatchdog()
            } catch (cancelled: CancellationException) {
                clearPendingWebOAuth()
                throw cancelled
            } catch (error: Exception) {
                clearPendingWebOAuth()
                reportAuthFailure(error, retryWithBrowser = true)
            }
        }
    }

    fun cancelBrowserLogin() {
        authJob?.cancel()
        authJob = null
        clearPendingWebOAuth()
        _state.update { it.copy(isLoading = false, auth = DeviceAuthState()) }
    }

    /** Last-resort sign-in with a personal access token pasted in the app. */
    fun loginWithPersonalAccessToken(token: String) {
        clearPendingWebOAuth()
        clearPendingGitLabOAuth()
        cancelDataJobs()
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, isRefreshing = false, message = null, auth = DeviceAuthState(status = "Checking token with GitHub…")) }
            try {
                val validation = authRepository.loginWithPersonalAccessToken(token)
                authRepository.setGuestMode(false)
                _state.update {
                    it.copy(
                        mode = AppMode.Connected,
                        auth = DeviceAuthState(),
                        isLoading = true,
                        isRefreshing = false,
                        savedAccounts = authRepository.accounts,
                        message = "Signed in as @${validation.login}."
                    )
                }
                loadConnectedDashboard()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(isLoading = false, auth = DeviceAuthState(error = error.userMessage(), retryWithToken = true)) }
            }
        }
    }

    private fun startWebOAuthWatchdog() {
        webOAuthTimeoutJob?.cancel()
        webOAuthTimeoutJob = viewModelScope.launch {
            delay(OAUTH_STATE_EXPIRY_MS)
            if (savedStateHandle.get<String>(OAUTH_STATE_KEY) != null) {
                clearPendingWebOAuth()
                _state.update { it.copy(isLoading = false, auth = DeviceAuthState(error = "GitHub browser sign-in timed out. Start sign-in again, or use a one-time code.", retryWithBrowser = true)) }
            }
        }
    }

    /**
     * Routes the shared `githubrock://oauth/callback` deep link. GitHub uses
     * it through the backend redirect; GitLab uses it only when its
     * application registration accepts that exact URI and the build is
     * configured for it. Routing is decided solely by which independently
     * generated pending state matches, in constant time.
     */
    fun handleSharedOAuthCallback(uri: Uri) {
        val callback = GitHubOAuthCallbackParser.parse(uri.toString())
        when (
            OAuthCallbackSecurity.providerForSharedCallback(
                state = callback.state,
                pendingGitHubState = savedStateHandle.get<String>(OAUTH_STATE_KEY),
                pendingGitLabState = savedStateHandle.get<String>(GITLAB_OAUTH_STATE_KEY)
            )
        ) {
            OAuthProvider.GitLab -> handleGitLabOAuthCallback(uri)
            OAuthProvider.GitHub -> handleWebOAuthCallback(uri)
            null -> {
                // A replay of an already-processed callback is ignored
                // silently; anything else is an unexpected callback and is
                // rejected without disturbing a saved session.
                val fingerprint = OAuthCallbackSecurity.fingerprint(
                    OAuthProvider.GitHub, callback.state, callback.code, callback.error
                )
                val gitLabFingerprint = OAuthCallbackSecurity.fingerprint(
                    OAuthProvider.GitLab, callback.state, callback.code, callback.error
                )
                val now = System.currentTimeMillis()
                if (oauthCallbackGate.isProcessed(fingerprint, now) ||
                    oauthCallbackGate.isProcessed(gitLabFingerprint, now)
                ) {
                    return
                }
                _state.update {
                    it.copy(
                        isLoading = false,
                        auth = DeviceAuthState(
                            error = "Sign-in callback could not be verified. Start sign-in again.",
                            retryWithBrowser = browserLoginConfigured
                        )
                    )
                }
            }
        }
    }

    fun handleWebOAuthCallback(uri: Uri) {
        val expected = savedStateHandle.get<String>(OAUTH_STATE_KEY)
        val verifier = savedStateHandle.get<String>(OAUTH_VERIFIER_KEY)
        val created = savedStateHandle.get<Long>(OAUTH_CREATED_AT_KEY) ?: 0L
        val callback = GitHubOAuthCallbackParser.parse(uri.toString())
        val now = System.currentTimeMillis()
        val fingerprint = OAuthCallbackSecurity.fingerprint(
            OAuthProvider.GitHub, callback.state, callback.code, callback.error
        )
        if (oauthCallbackGate.isProcessed(fingerprint, now)) return
        if (!callback.isWellFormed || verifier.isNullOrBlank() ||
            !OAuthCallbackSecurity.constantTimeEquals(expected, callback.state) ||
            !OAuthCallbackSecurity.isPendingFresh(created, now)
        ) {
            clearPendingWebOAuth()
            _state.update {
                it.copy(
                    isLoading = false,
                    auth = DeviceAuthState(
                        error = "GitHub sign-in could not be verified. Start sign-in again.",
                        retryWithBrowser = true
                    )
                )
            }
            return
        }
        if (!acquireOAuthCallback(fingerprint, now)) return
        clearPendingWebOAuth()
        if (callback.error != null || callback.code.isNullOrBlank()) {
            _state.update {
                it.copy(
                    isLoading = false,
                    auth = DeviceAuthState(
                        error = OAuthCallbackSecurity.gitHubCallbackError(
                            callback.error, callback.errorDescription
                        ),
                        retryWithBrowser = true
                    )
                )
            }
            return
        }
        val code = callback.code
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, auth = DeviceAuthState(status = "Completing GitHub sign-in…")) }
            try {
                authRepository.exchangeWebAuthorizationCode(code, verifier)
                authRepository.setGuestMode(false)
                _state.update {
                    it.copy(
                        mode = AppMode.Connected,
                        auth = DeviceAuthState(),
                        isLoading = true,
                        isRefreshing = false,
                        savedAccounts = authRepository.accounts,
                        message = "GitHub account connected."
                    )
                }
                loadConnectedDashboard()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                reportAuthFailure(error, retryWithBrowser = true)
            }
        }
    }

    fun startGitLabLogin() {
        clearPendingWebOAuth()
        authJob?.cancel()
        if (!gitLabAuthRepository.isConfigured) {
            gitLabAuthError(GitLabOAuth.NOT_CONFIGURED_MESSAGE)
            return
        }
        val verifier = GitLabOAuth.generateCodeVerifier()
        val state = GitLabOAuth.generateState()
        savedStateHandle[GITLAB_OAUTH_STATE_KEY] = state
        savedStateHandle[GITLAB_OAUTH_VERIFIER_KEY] = verifier
        savedStateHandle[GITLAB_OAUTH_CREATED_AT_KEY] = System.currentTimeMillis()
        savedStateHandle[GITLAB_OAUTH_REDIRECT_KEY] = gitLabAuthRepository.redirectUri
        try {
            val url = gitLabAuthRepository.authorizationUrl(state, GitLabOAuth.codeChallenge(verifier))
            _state.update {
                it.copy(
                    isLoading = false,
                    message = null,
                    auth = DeviceAuthState(
                        gitLabAuthorizationUrl = url,
                        status = "Waiting for GitLab authorization…"
                    )
                )
            }
        } catch (error: Exception) {
            clearPendingGitLabOAuth()
            gitLabAuthError(error.message ?: "GitLab login could not be started.")
        }
    }

    fun cancelGitLabLogin() {
        clearPendingGitLabOAuth()
        _state.update { it.copy(isLoading = false, auth = DeviceAuthState()) }
    }

    fun handleGitLabOAuthCallback(uri: Uri) {
        val callback = GitLabOAuth.parseCallback(uri.toString())
        val expected = savedStateHandle.get<String>(GITLAB_OAUTH_STATE_KEY)
        val verifier = savedStateHandle.get<String>(GITLAB_OAUTH_VERIFIER_KEY)
        val created = savedStateHandle.get<Long>(GITLAB_OAUTH_CREATED_AT_KEY) ?: 0L
        val redirectUri = GitLabOAuth.supportedRedirectUri(
            savedStateHandle.get<String>(GITLAB_OAUTH_REDIRECT_KEY)
        )
        val now = System.currentTimeMillis()
        val fingerprint = OAuthCallbackSecurity.fingerprint(
            OAuthProvider.GitLab, callback.state, callback.code, callback.error
        )
        if (oauthCallbackGate.isProcessed(fingerprint, now)) return
        if (!callback.isWellFormed || verifier.isNullOrBlank() ||
            !OAuthCallbackSecurity.constantTimeEquals(expected, callback.state) ||
            !OAuthCallbackSecurity.isPendingFresh(created, now)
        ) {
            clearPendingGitLabOAuth()
            gitLabAuthError("GitLab sign-in could not be verified. Start GitLab login again.")
            return
        }
        if (!acquireOAuthCallback(fingerprint, now)) return
        clearPendingGitLabOAuth()
        if (callback.error != null || callback.code.isNullOrBlank()) {
            gitLabAuthError(
                OAuthCallbackSecurity.gitLabCallbackError(callback.error, callback.errorDescription)
            )
            return
        }
        val code = callback.code
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, auth = DeviceAuthState(status = "Completing GitLab sign-in…")) }
            try {
                val account = gitLabAuthRepository.completeLogin(code, verifier, redirectUri)
                val connectedMessage = "GitLab account @${account.username} connected."
                if (authRepository.hasSession) {
                    authRepository.setGuestMode(false)
                    _state.update {
                        it.copy(mode = AppMode.Connected, auth = DeviceAuthState(), isLoading = true, message = connectedMessage)
                    }
                    loadConnectedDashboard()
                } else {
                    // No GitHub session: enter the app as Guest with the GitLab
                    // account saved in account management.
                    continueAsGuest()
                    _state.update { it.copy(message = connectedMessage) }
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                gitLabAuthError(error.message ?: "GitLab login failed. Please retry.")
            }
        }
    }

    private fun gitLabAuthError(message: String) {
        _state.update {
            if (it.mode == null) {
                it.copy(isLoading = false, auth = DeviceAuthState(error = message, retryWithGitLab = true))
            } else {
                it.copy(isLoading = false, auth = DeviceAuthState(), message = message)
            }
        }
    }

    fun checkLoginStatus() {
        val code = _state.value.auth.code ?: return
        if (authJob?.isActive == true) {
            _state.update { it.copy(auth = it.auth.copy(status = "Checking GitHub authorization…", error = null)) }
            authRepository.wakePoll()
            return
        }
        val remaining = (deviceCodeDeadlineEpochSeconds - System.currentTimeMillis() / 1_000L)
            .toInt()
            .coerceAtLeast(1)
        authJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, auth = it.auth.copy(status = "Checking GitHub authorization…", error = null)) }
            try {
                completeLogin(code.copy(expiresIn = remaining))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                reportAuthFailure(error)
            }
        }
    }

    /** Switch to Guest without removing any saved GitHub account. */
    fun switchToGuest() = continueAsGuest()

    /** Switch from Login, Guest, or another account to a saved GitHub account in one tap. */
    fun switchToAccount(accountId: String) {
        if (!authRepository.switchAccount(accountId)) return
        notificationsRepository.clearSystemNotifications()
        cancelAllJobs()
        _state.update {
            it.copy(
                mode = AppMode.Connected,
                isLoading = true,
                isRefreshing = false,
                auth = DeviceAuthState(),
                message = null,
                savedAccounts = authRepository.accounts
            )
        }
        connectExistingSession()
    }

    /** Switch from Guest (or another context) to the active saved account. */
    fun activateSavedAccount() {
        if (!authRepository.hasSession) return
        authRepository.setGuestMode(false)
        notificationsRepository.clearSystemNotifications()
        cancelAllJobs()
        _state.value = MainUiState(mode = AppMode.Connected, isLoading = true, savedAccounts = authRepository.accounts)
        connectExistingSession()
    }

    fun continueAsGuest() {
        authRepository.setGuestMode(true)
        notificationScheduler.cancel()
        notificationsRepository.clearSystemNotifications()
        cancelAllJobs()
        _state.value = MainUiState(mode = AppMode.Guest, isLoading = true, savedAccounts = authRepository.accounts)
        val options = RepositorySearchOptions(page = 1, perPage = RepositoryPaging.PAGE_SIZE)
        lastSearchOptions = options
        repositoryPage = 1
        loadMoreRetryAfterMillis = 0L
        searchJob = viewModelScope.launch {
            runCatchingPreservingCancellation { githubRepository.publicRepositoriesPage(options) }
                .onSuccess { page ->
                    _state.update { it.copy(isLoading = false, repositories = page.repositories, repositoriesEndReached = !page.hasMore) }
                }
                .onFailure { error ->
                    _state.update { it.copy(isLoading = false, message = error.userMessage()) }
                }
        }
    }
    fun searchRepositories(options: RepositorySearchOptions) { if (_state.value.mode == null) return; searchJob?.cancel(); refreshJob?.cancel(); lastSearchOptions = options.copy(page = 1, perPage = RepositoryPaging.PAGE_SIZE).let { effective ->
            // Organization context scopes repository browsing/search to that org.
            val organization = authRepository.activeOrganization
            if (_state.value.mode == AppMode.Connected && organization != null && effective.source == RepositorySourceFilter.AllGitHub) {
                effective.copy(source = RepositorySourceFilter.Organization, sourceOwner = organization)
            } else effective
        }; repositoryPage = 1; loadMoreRetryAfterMillis = 0L; searchJob = viewModelScope.launch { _state.update { it.copy(isLoading = true, isRefreshing = false, message = null, repositoriesEndReached = false, loadingMoreRepositories = false) }; runCatchingPreservingCancellation { githubRepository.publicRepositoriesPage(lastSearchOptions!!) }.onSuccess { page -> _state.update { it.copy(isLoading = false, repositories = page.repositories, repositoriesEndReached = !page.hasMore) } }.onFailure { error -> _state.update { it.copy(isLoading = false, message = error.userMessage()) } } } }

    /**
     * Automatic unlimited scrolling for Repositories: append the next global
     * page. When no search has run yet (connected dashboard), automatic
     * loading starts from the first global page instead of skipping it.
     * A failed page never marks the end; it backs off and can be retried.
     */
    fun loadMoreRepositories() {
        val current = _state.value
        if (current.mode == null || current.isLoading || current.isRefreshing || current.loadingMoreRepositories || current.repositoriesEndReached || current.repositories.isEmpty()) return
        if (System.currentTimeMillis() < loadMoreRetryAfterMillis) return
        val existingOptions = lastSearchOptions
        val options = existingOptions ?: RepositorySearchOptions(perPage = RepositoryPaging.PAGE_SIZE)
        val nextPage = if (existingOptions == null) 1 else repositoryPage + 1
        _state.update { it.copy(loadingMoreRepositories = true) }
        searchJob = viewModelScope.launch {
            runCatchingPreservingCancellation { githubRepository.publicRepositoriesPage(options.copy(page = nextPage, perPage = RepositoryPaging.PAGE_SIZE)) }
                .onSuccess { page ->
                    lastSearchOptions = options.copy(page = 1, perPage = RepositoryPaging.PAGE_SIZE)
                    repositoryPage = nextPage
                    _state.update { state ->
                        state.copy(
                            repositories = RepositoryPaging.merge(state.repositories, page.repositories),
                            loadingMoreRepositories = false,
                            repositoriesEndReached = !page.hasMore
                        )
                    }
                }
                .onFailure { error ->
                    // Rate-limit aware backoff; keep already loaded repositories.
                    val rateLimited = error is retrofit2.HttpException && error.code() in setOf(403, 429)
                    loadMoreRetryAfterMillis = System.currentTimeMillis() + if (rateLimited) 60_000L else 10_000L
                    _state.update { it.copy(loadingMoreRepositories = false, message = error.userMessage()) }
                }
        }
    }

    fun refresh() {
        if (_state.value.mode == null) return
        if (_state.value.isLoading || _state.value.isRefreshing) { pendingRefresh = true; return }
        pendingRefresh = false; searchJob?.cancel(); refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            _state.update { it.copy(isRefreshing = true, savedAccounts = authRepository.accounts, message = null) }
            if (_state.value.mode == AppMode.Connected) {
                val cached = dashboardCacheStore.read(authRepository.activeAccountId, authRepository.activeOrganization)
                val activeAccount = authRepository.accounts.firstOrNull { it.id == authRepository.activeAccountId }
                val switchedAccount = activeAccount?.login != null &&
                    _state.value.profile?.login != null &&
                    !activeAccount.login.equals(_state.value.profile?.login, ignoreCase = true)
                if (cached != null && (switchedAccount || _state.value.repositories.isEmpty())) {
                    _state.update {
                        it.copy(
                            isLoading = false,
                            profile = cached.profile,
                            rateLimit = cached.rateLimit,
                            repositories = cached.repositories,
                            profileExplorer = ProfileExplorerState(snapshot = GitHubProfileSnapshot(cached.profile))
                        )
                    }
                }
                loadConnectedDashboard()
            } else {
                val options = (lastSearchOptions ?: RepositorySearchOptions()).copy(page = 1, perPage = RepositoryPaging.PAGE_SIZE)
                lastSearchOptions = options
                repositoryPage = 1
                loadMoreRetryAfterMillis = 0L
                runCatchingPreservingCancellation { githubRepository.publicRepositoriesPage(options) }
                    .onSuccess { page ->
                        _state.update { it.copy(repositories = page.repositories, isRefreshing = false, repositoriesEndReached = !page.hasMore) }
                    }
                    .onFailure { error ->
                        _state.update { it.copy(isRefreshing = false, message = error.userMessage()) }
                    }
            }
        }
    }
    fun rememberRepository(repository: GitHubRepositoryModel) { rememberJob?.cancel(); rememberJob = viewModelScope.launch { runCatchingPreservingCancellation { githubRepository.remember(repository) }.onFailure { error -> _state.update { it.copy(message = "Unable to save recent repository: ${error.userMessage()}") } } } }
    fun inspectProfile(login: String) { val normalized = normalizedGitHubLogin(login) ?: run { _state.update { it.copy(profileExplorer = it.profileExplorer.copy(loading = false, error = "GitHub profile data is unavailable.")) }; return }; profileJob?.cancel(); profileJob = viewModelScope.launch { _state.update { it.copy(profileExplorer = it.profileExplorer.copy(loading = true, error = null)) }; runCatchingPreservingCancellation { githubRepository.profile(normalized) }.onSuccess { snapshot -> _state.update { it.copy(profileExplorer = ProfileExplorerState(snapshot = snapshot)) } }.onFailure { error -> _state.update { it.copy(profileExplorer = it.profileExplorer.copy(loading = false, error = error.userMessage())) } } } }
    fun logout() {
        val removedAccountId = authRepository.activeAccountId
        cancelAllJobs(); monitorScheduler.cancelAll(); authRepository.logout(); clearPendingWebOAuth(); clearPendingGitLabOAuth()
        viewModelScope.launch { dashboardCacheStore.clearAccount(removedAccountId) }
        // Other saved accounts stay signed in: switch straight to the next one
        // instead of forcing a fresh sign-in.
        if (authRepository.hasSession) {
            _state.value = MainUiState(mode = AppMode.Connected, isLoading = true, savedAccounts = authRepository.accounts)
            connectExistingSession()
        } else {
            notificationScheduler.cancel()
            notificationsRepository.clearSystemNotifications()
            _state.value = MainUiState(savedAccounts = authRepository.accounts)
        }
    }
    fun dismissMessage() = _state.update { it.copy(message = null) }

    private suspend fun startDeviceLoginFallback() {
        startDeviceCodeLoginInternal(autoOpenBrowser = false)
    }

    private suspend fun startDeviceCodeLoginInternal(autoOpenBrowser: Boolean = false) {
        _state.update { it.copy(isLoading = true, auth = DeviceAuthState(status = "Requesting a device code…")) }
        val code = authRepository.begin()
        deviceCodeDeadlineEpochSeconds = System.currentTimeMillis() / 1_000L + code.expiresIn.coerceAtLeast(0)
        _state.update {
            it.copy(
                isLoading = false,
                auth = DeviceAuthState(
                    code = code,
                    status = "Waiting for approval on GitHub…",
                    autoOpenVerificationUrl = autoOpenBrowser
                )
            )
        }
        completeLogin(code)
    }

    private suspend fun completeLogin(code: DeviceCodeResponse) {
        authRepository.poll(code) { status ->
            _state.update { current -> current.copy(isLoading = false, auth = current.auth.copy(status = status, error = null)) }
        }
        authRepository.setGuestMode(false)
        _state.update {
            it.copy(
                mode = AppMode.Connected,
                auth = DeviceAuthState(),
                isLoading = true,
                isRefreshing = false,
                savedAccounts = authRepository.accounts,
                message = null
            )
        }
        loadConnectedDashboard()
    }

    private fun reportAuthFailure(error: Exception, retryWithBrowser: Boolean = false) = _state.update {
        it.copy(
            isLoading = false,
            // Replace the active authorization state so expired/denied failures cannot leave
            // the old device code visible while the error is shown underneath it.
            auth = DeviceAuthState(error = error.userMessage(), retryWithBrowser = retryWithBrowser)
        )
    }

    private fun connectExistingSession() {
        sessionJob?.cancel()
        sessionJob = viewModelScope.launch {
            val accountId = authRepository.activeAccountId
            val organization = authRepository.activeOrganization
            val cached = dashboardCacheStore.read(accountId, organization)
            if (cached != null) {
                _state.update {
                    it.copy(
                        mode = AppMode.Connected,
                        isLoading = false,
                        isRefreshing = true,
                        profile = cached.profile,
                        rateLimit = cached.rateLimit,
                        repositories = cached.repositories,
                        savedAccounts = authRepository.accounts,
                        profileExplorer = if (it.profileExplorer.snapshot == null || it.profileExplorer.snapshot.profile.login.equals(cached.profile.login, true)) {
                            ProfileExplorerState(snapshot = GitHubProfileSnapshot(cached.profile))
                        } else {
                            it.profileExplorer
                        },
                        message = null
                    )
                }
            } else {
                _state.update {
                    it.copy(
                        mode = AppMode.Connected,
                        isLoading = true,
                        savedAccounts = authRepository.accounts,
                        message = null
                    )
                }
            }

            try {
                when (authRepository.ensureValidSession()) {
                    SessionRefreshResult.Valid,
                    SessionRefreshResult.Refreshed -> loadConnectedDashboard()
                    SessionRefreshResult.TransientFailure -> _state.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            message = if (cached != null) "Offline · showing saved dashboard." else "Network unavailable. Check your connection and retry."
                        )
                    }
                    SessionRefreshResult.Expired -> expireSession("Your GitHub session expired. Please sign in again.")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                if (error is retrofit2.HttpException && error.code() == 401) {
                    expireSession("Your GitHub session expired. Please sign in again.")
                } else {
                    _state.update { it.copy(isLoading = false, isRefreshing = false, message = error.userMessage()) }
                }
            }
        }
    }

    private suspend fun loadConnectedDashboard() {
        val result = runCatchingPreservingCancellation { githubRepository.dashboardCore() }
        val effectiveResult = result.recoverCatching { error ->
            if (error is retrofit2.HttpException && error.code() == 401 &&
                authRepository.ensureValidSession() == SessionRefreshResult.Refreshed
            ) {
                githubRepository.dashboardCore()
            } else {
                throw error
            }
        }
        effectiveResult.onSuccess { payload ->
            // Remember who this session belongs to so quick re-login and
            // one-tap account switching show the right account.
            authRepository.updateActiveAccount(payload.profile.login, payload.profile.name, payload.profile.avatarUrl)
            val accountId = authRepository.activeAccountId
            val organization = authRepository.activeOrganization
            dashboardCacheStore.write(accountId, organization, payload)
            lastSearchOptions = null; repositoryPage = 1; loadMoreRetryAfterMillis = 0L
            _state.update {
                it.copy(
                    mode = AppMode.Connected,
                    isLoading = false,
                    profile = payload.profile,
                    rateLimit = payload.rateLimit,
                    repositories = payload.repositories,
                    savedAccounts = authRepository.accounts,
                    loadingMoreRepositories = false,
                    repositoriesEndReached = false,
                    profileExplorer = if (it.profileExplorer.snapshot == null || it.profileExplorer.snapshot.profile.login.equals(payload.profile.login, true)) {
                        ProfileExplorerState(snapshot = GitHubProfileSnapshot(payload.profile))
                    } else {
                        it.profileExplorer
                    }
                )
            }
            val runsResult = payload.repositories.firstOrNull()?.let { repo -> runCatchingPreservingCancellation { githubRepository.runs(repo.owner.login, repo.name) } } ?: Result.success(emptyList())
            val enrichedRepos = runCatchingPreservingCancellation { githubRepository.attachArtwork(payload.repositories) }
                .getOrDefault(payload.repositories)
            _state.update {
                it.copy(
                    repositories = if (lastSearchOptions == null && authRepository.activeAccountId == accountId) enrichedRepos else it.repositories,
                    workflowRuns = runsResult.getOrDefault(emptyList()),
                    isRefreshing = false,
                    message = runsResult.exceptionOrNull()?.let { "Repository data refreshed, but workflow activity is temporarily unavailable." }
                )
            }
            // Keep system notifications and the unread badge current for
            // whichever account is active (login, switch, refresh).
            notificationScheduler.ensureScheduled()
            notificationScheduler.syncNow()
            refreshUnreadNotificationCount()
            if (pendingRefresh) refresh()
        }.onFailure { error ->
            if (error is retrofit2.HttpException && error.code() == 401) {
                expireSession("Your GitHub session expired. Please sign in again.")
            } else {
                _state.update { it.copy(isLoading = false, isRefreshing = false, message = error.userMessage()) }
            }
            if (pendingRefresh) refresh()
        }
    }

    fun refreshUnreadNotificationCount() {
        if (_state.value.mode != AppMode.Connected) return
        viewModelScope.launch {
            runCatchingPreservingCancellation { notificationsRepository.unreadCount() }
                .onSuccess { count -> _state.update { it.copy(unreadNotificationCount = count) } }
        }
    }

    private fun clearPendingGitLabOAuth() {
        savedStateHandle[GITLAB_OAUTH_STATE_KEY] = null
        savedStateHandle[GITLAB_OAUTH_VERIFIER_KEY] = null
        savedStateHandle[GITLAB_OAUTH_CREATED_AT_KEY] = null
        savedStateHandle[GITLAB_OAUTH_REDIRECT_KEY] = null
    }

    /**
     * Marks a validated callback as processed exactly once. Only the
     * SHA-256 fingerprint is retained, never the code or state itself.
     */
    private fun acquireOAuthCallback(fingerprint: String, nowMillis: Long): Boolean {
        val acquired = oauthCallbackGate.tryAcquire(fingerprint, nowMillis)
        if (acquired) {
            savedStateHandle[PROCESSED_OAUTH_CALLBACKS_KEY] =
                ArrayList(oauthCallbackGate.snapshot(nowMillis))
        }
        return acquired
    }
    private fun clearPendingWebOAuth() {
        webOAuthTimeoutJob?.cancel(); webOAuthTimeoutJob = null
        savedStateHandle[OAUTH_STATE_KEY] = null
        savedStateHandle[OAUTH_VERIFIER_KEY] = null
        savedStateHandle[OAUTH_CREATED_AT_KEY] = null
    }
    private fun expireSession(message: String) {
        val removedAccountId = authRepository.activeAccountId
        monitorScheduler.cancelAll(); authRepository.logout(); clearPendingWebOAuth(); clearPendingGitLabOAuth()
        viewModelScope.launch { dashboardCacheStore.clearAccount(removedAccountId) }
        if (authRepository.hasSession) {
            _state.value = MainUiState(mode = AppMode.Connected, isLoading = true, savedAccounts = authRepository.accounts, message = message)
            connectExistingSession()
        } else {
            _state.value = MainUiState(savedAccounts = authRepository.accounts, message = message)
        }
    }
    private fun cancelDataJobs() { searchJob?.cancel(); refreshJob?.cancel(); sessionJob?.cancel(); rememberJob?.cancel(); profileJob?.cancel(); searchJob = null; refreshJob = null; sessionJob = null; rememberJob = null; profileJob = null }
    private fun cancelAllJobs() { authJob?.cancel(); authJob = null; cancelDataJobs() }
}

private fun Throwable.userMessage(): String = when (this) { is retrofit2.HttpException -> when (code()) { 401 -> "GitHub rejected this session. Please sign in again."; 403 -> "GitHub denied this request or the API rate limit was reached."; 404 -> "The requested GitHub resource was not found."; 429 -> "GitHub is receiving too many requests. Wait briefly and retry."; in 500..599 -> "GitHub is temporarily unavailable. Please retry."; else -> "GitHub request failed (HTTP ${code()})." }; is java.io.IOException -> "Network unavailable. Check your connection and retry."; else -> message ?: "Something went wrong. Please retry." }
