package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.model.GitHubOrganizationAccount
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.security.GitLabStoredAccount
import com.sayanthrock.githubrock.core.security.StoredAccount
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.data.auth.DeviceFlowAuthRepository
import com.sayanthrock.githubrock.data.auth.GitHubAppConfig
import com.sayanthrock.githubrock.data.auth.GitLabAuthRepository
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.data.repository.NativeProfileRepository
import com.sayanthrock.githubrock.ui.AccountContextRefreshBus
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AccountSwitcherUiState(
    val accounts: List<StoredAccount> = emptyList(),
    val gitLabAccounts: List<GitLabStoredAccount> = emptyList(),
    val activeGitLabAccountId: String? = null,
    val organizations: List<GitHubOrganizationAccount> = emptyList(),
    val activeAccountId: String? = null,
    val activeOrganization: String? = null,
    val loading: Boolean = false,
    val auth: AccountAuthUiState = AccountAuthUiState(),
    val error: String? = null
)

data class AccountAuthUiState(
    val code: DeviceCodeResponse? = null,
    val status: String? = null,
    val error: String? = null,
    val checking: Boolean = false
)

@HiltViewModel
class AccountSwitcherViewModel @Inject constructor(
    private val authRepository: DeviceFlowAuthRepository,
    private val gitLabAuthRepository: GitLabAuthRepository,
    private val githubRepository: GitHubRepository,
    private val nativeProfileRepository: NativeProfileRepository
) : ViewModel() {
    private val _state = MutableStateFlow(AccountSwitcherUiState())
    val state: StateFlow<AccountSwitcherUiState> = _state.asStateFlow()
    private var loadJob: Job? = null
    private var authJob: Job? = null
    private var authDeadlineEpochSeconds: Long = 0L
    private var pendingOnChanged: (() -> Unit)? = null

    fun load(connected: Boolean) {
        // Saved accounts and organizations stay switchable from Guest too:
        // organizations load through the active saved session when one exists.
        if (!authRepository.hasSession) {
            // Preserve any in-progress add-account authorization: returning
            // from the browser must not wipe the device-code dialog.
            _state.update {
                it.copy(
                    accounts = authRepository.accounts,
                    gitLabAccounts = gitLabAuthRepository.accounts,
                    activeGitLabAccountId = gitLabAuthRepository.activeAccountId,
                    activeAccountId = authRepository.activeAccountId,
                    activeOrganization = authRepository.activeOrganization,
                    loading = false
                )
            }
            return
        }
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update {
                it.copy(
                    accounts = authRepository.accounts,
                    gitLabAccounts = gitLabAuthRepository.accounts,
                    activeGitLabAccountId = gitLabAuthRepository.activeAccountId,
                    activeAccountId = authRepository.activeAccountId,
                    activeOrganization = authRepository.activeOrganization,
                    loading = true,
                    error = null
                )
            }
            runCatchingPreservingCancellation { nativeProfileRepository.organizations() }
                .onSuccess { organizations ->
                    _state.update {
                        it.copy(
                            accounts = authRepository.accounts,
                            gitLabAccounts = gitLabAuthRepository.accounts,
                            activeGitLabAccountId = gitLabAuthRepository.activeAccountId,
                            organizations = organizations,
                            activeAccountId = authRepository.activeAccountId,
                            activeOrganization = authRepository.activeOrganization,
                            loading = false
                        )
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            accounts = authRepository.accounts,
                            gitLabAccounts = gitLabAuthRepository.accounts,
                            activeGitLabAccountId = gitLabAuthRepository.activeAccountId,
                            activeAccountId = authRepository.activeAccountId,
                            activeOrganization = authRepository.activeOrganization,
                            loading = false,
                            error = error.accountMessage()
                        )
                    }
                }
        }
    }

    fun switchAccount(accountId: String, onChanged: () -> Unit) {
        if (!authRepository.switchAccount(accountId)) {
            _state.update { it.copy(error = "Unable to switch to that account.") }
            return
        }
        // Organizations belong to the previous account; clear and reload
        // for the newly active account instead of showing stale orgs.
        _state.update {
            it.copy(
                activeAccountId = accountId,
                activeOrganization = null,
                organizations = emptyList(),
                accounts = authRepository.accounts
            )
        }
        onChanged()
        load(connected = true)
    }

    fun removeAccount(accountId: String, onChanged: () -> Unit) {
        if (authRepository.accounts.size <= 1) {
            _state.update { it.copy(error = "Keep at least one signed-in account. Use Log out to remove the final account.") }
            return
        }
        if (!authRepository.removeAccount(accountId)) {
            _state.update { it.copy(error = "Unable to remove that account.") }
            return
        }
        _state.update {
            it.copy(
                accounts = authRepository.accounts,
                        gitLabAccounts = gitLabAuthRepository.accounts,
                        activeGitLabAccountId = gitLabAuthRepository.activeAccountId,
                activeAccountId = authRepository.activeAccountId,
                activeOrganization = authRepository.activeOrganization
            )
        }
        onChanged()
    }

    fun selectOrganization(login: String?, onChanged: () -> Unit) {
        authRepository.setOrganization(login)
        _state.update { it.copy(activeOrganization = authRepository.activeOrganization) }
        onChanged()
    }

    fun startAddAccount(onChanged: () -> Unit = {}) {
        pendingOnChanged = onChanged
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(auth = AccountAuthUiState(status = "Requesting a device code…", checking = true), error = null) }
            try {
                val code = authRepository.begin()
                authDeadlineEpochSeconds = System.currentTimeMillis() / 1_000L + code.expiresIn.coerceAtLeast(0)
                _state.update {
                    it.copy(
                        auth = AccountAuthUiState(
                            code = code,
                            status = "Tap Open GitHub and approve GitHub Rock. This screen checks automatically.",
                            checking = true
                        )
                    )
                }
                // Poll automatically, like the main login flow, so approving in
                // the browser adds the account without a manual check tap.
                pollAddAccount(code)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(auth = AccountAuthUiState(error = error.accountMessage())) }
            }
        }
    }

    fun checkAddAccount(onChanged: () -> Unit) {
        pendingOnChanged = onChanged
        val auth = _state.value.auth
        val code = auth.code ?: return
        if (auth.checking) {
            // Automatic polling is already running; do not restart it, which
            // would reset GitHub's required polling interval.
            _state.update {
                it.copy(auth = it.auth.copy(status = "Waiting for approval on GitHub…", error = null))
            }
            return
        }
        authJob?.cancel()
        authJob = viewModelScope.launch {
            _state.update { it.copy(auth = it.auth.copy(status = "Checking GitHub authorization…", error = null, checking = true)) }
            try {
                pollAddAccount(code)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(auth = it.auth.copy(error = error.accountMessage(), checking = false)) }
            }
        }
    }

    private suspend fun pollAddAccount(code: DeviceCodeResponse) {
        val remaining = (authDeadlineEpochSeconds - System.currentTimeMillis() / 1_000L).toInt()
        if (remaining <= 0) {
            _state.update {
                it.copy(
                    auth = it.auth.copy(
                        error = "The device code expired. Start again to get a new code.",
                        checking = false
                    )
                )
            }
            return
        }
        try {
            val tokens = authRepository.poll(code.copy(expiresIn = remaining), onStatus = { status ->
                _state.update { it.copy(auth = it.auth.copy(status = status, error = null, checking = true)) }
            }, save = false)
            authRepository.addAccount(tokens)
            // Identity lookup is best-effort: the account is already added and
            // active, so a dashboard failure must not report login failure.
            runCatchingPreservingCancellation { githubRepository.dashboard() }
                .onSuccess { dashboard ->
                    authRepository.updateActiveAccount(
                        login = dashboard.profile.login,
                        name = dashboard.profile.name,
                        avatarUrl = dashboard.profile.avatarUrl
                    )
                }
            _state.update {
                it.copy(
                    accounts = authRepository.accounts,
                    gitLabAccounts = gitLabAuthRepository.accounts,
                    activeGitLabAccountId = gitLabAuthRepository.activeAccountId,
                    activeAccountId = authRepository.activeAccountId,
                    activeOrganization = null,
                    auth = AccountAuthUiState()
                )
            }
            pendingOnChanged?.invoke()
            pendingOnChanged = null
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _state.update { it.copy(auth = it.auth.copy(error = error.accountMessage(), checking = false)) }
        }
    }

    fun switchGitLabAccount(accountId: String) {
        if (!gitLabAuthRepository.switchAccount(accountId)) {
            _state.update { it.copy(error = "Unable to switch to that GitLab account.") }
            return
        }
        _state.update {
            it.copy(
                gitLabAccounts = gitLabAuthRepository.accounts,
                activeGitLabAccountId = gitLabAuthRepository.activeAccountId
            )
        }
    }

    fun removeGitLabAccount(accountId: String) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            try {
                gitLabAuthRepository.removeAccount(accountId)
                _state.update {
                    it.copy(
                        gitLabAccounts = gitLabAuthRepository.accounts,
                        activeGitLabAccountId = gitLabAuthRepository.activeAccountId
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _state.update { it.copy(error = error.message ?: "Unable to remove that GitLab account.") }
            }
        }
    }

    fun clearAuth() {
        authJob?.cancel()
        pendingOnChanged = null
        _state.update { it.copy(auth = AccountAuthUiState()) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountSwitcherScreen(
    mode: AppMode,
    connectedProfile: GitHubUser?,
    onBack: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onContextChanged: () -> Unit,
    onLogout: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    viewModel: AccountSwitcherViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var accountToRemove by remember { mutableStateOf<StoredAccount?>(null) }
    var gitLabAccountToRemove by remember { mutableStateOf<GitLabStoredAccount?>(null) }
    val connected = mode == AppMode.Connected

    LaunchedEffect(connected) { viewModel.load(connected) }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner, connected) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) viewModel.load(connected)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(tr("Accounts & organizations"), fontWeight = FontWeight.Bold)
                        Text(
                            tr("Manage signed-in accounts and organization context"),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } },
                actions = {
                    if (connected || state.accounts.isNotEmpty() || state.gitLabAccounts.isNotEmpty()) {
                        IconButton(onClick = { viewModel.load(true) }) {
                            Icon(Icons.Default.Refresh, "Refresh accounts")
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (connectedProfile != null) {
                item {
                    AccountContextCard(
                        avatarUrl = connectedProfile.avatarUrl,
                        title = connectedProfile.name ?: connectedProfile.login,
                        subtitle = "@${connectedProfile.login} · Personal account",
                        badge = "ACTIVE",
                        onClick = { onOpenProfile(connectedProfile.login) }
                    )
                }
            } else if (mode == AppMode.Guest) {
                val preferred = state.accounts.firstOrNull { it.id == state.activeAccountId } ?: state.accounts.firstOrNull()
                item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Avatar(preferred?.avatarUrl, preferred?.login ?: "Guest")
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tr("Guest browsing"), fontWeight = FontWeight.Bold)
                                    Text(
                                        if (preferred != null) {
                                            "Saved account @${preferred.login ?: "GitHub"} is ready for instant sign-in."
                                        } else {
                                            "Browsing public repositories without a signed-in GitHub account."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.secondaryContainer
                                ) {
                                    Text(
                                        tr("GUEST"),
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                            if (preferred != null) {
                                Button(
                                    onClick = {
                                        viewModel.switchAccount(preferred.id) {
                                            onContextChanged()
                                            onBack()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp)
                                ) {
                                    Icon(Icons.Default.Login, null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Switch to @${preferred.login ?: preferred.name ?: "saved account"}")
                                }
                            }
                        }
                    }
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Login, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("GitHub accounts"), fontWeight = FontWeight.Bold)
                                Text(
                                    tr("Keep multiple accounts signed in and switch instantly."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(state.accounts.size.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Button(onClick = { viewModel.startAddAccount(onContextChanged) }, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Add another account"))
                        }
                    }
                }
            }

            if (state.accounts.isNotEmpty()) {
                item { Text(tr("Saved accounts"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                items(state.accounts, key = { it.id }) { account ->
                    AccountRow(
                        account = account,
                        active = connected && account.id == state.activeAccountId,
                        onSwitch = {
                            viewModel.switchAccount(account.id) {
                                onContextChanged()
                                if (!connected) onBack()
                            }
                        },
                        onRemove = { accountToRemove = account }
                    )
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Login, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("GitLab accounts"), fontWeight = FontWeight.Bold)
                                Text(
                                    tr("Connect GitLab with browser authorization and manage saved accounts."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(state.gitLabAccounts.size.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = AccountContextRefreshBus::requestGitLabLogin,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Default.Add, null)
                            Spacer(Modifier.width(8.dp))
                            Text(tr("Add GitLab account"))
                        }
                    }
                }
            }

            if (state.gitLabAccounts.isNotEmpty()) {
                item { Text(tr("Saved GitLab accounts"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                items(state.gitLabAccounts, key = { "gitlab-" + it.id }) { account ->
                    GitLabAccountRow(
                        account = account,
                        active = account.id == state.activeGitLabAccountId,
                        onSwitch = { viewModel.switchGitLabAccount(account.id) },
                        onRemove = { gitLabAccountToRemove = account }
                    )
                }
            }

            item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Business, null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(tr("Organization context"), fontWeight = FontWeight.Bold)
                                Text(
                                    state.activeOrganization?.let { "Showing repositories for @$it" } ?: "Personal account context",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.selectOrganization(null, onContextChanged) },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr("Personal account")) }
                    }
                }
            }

            item { Text(tr("Organizations"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            when {
                state.loading -> item {
                    Box(Modifier.fillMaxWidth().padding(vertical = 36.dp), contentAlignment = Alignment.Center) {
                        AppLoadingIndicator()
                    }
                }
                state.error != null -> item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(requireNotNull(state.error), color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { viewModel.load(connected) }) {
                                Icon(Icons.Default.Refresh, null)
                                Spacer(Modifier.width(8.dp))
                                Text(tr("Retry"))
                            }
                            OutlinedButton(onClick = { onOpenGitHubUrl(GitHubAppConfig.organizationAccessUrl) }) {
                                Text(tr("Grant organization access on GitHub"))
                            }
                            OutlinedButton(onClick = { onOpenGitHubUrl(GitHubAppConfig.installUrl) }) {
                                Text(tr("Install app on organizations"))
                            }
                        }
                    }
                }
                state.organizations.isEmpty() -> item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                tr("No organization memberships were returned for this account. If an organization is missing, grant organization access on GitHub, then retry."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(onClick = { onOpenGitHubUrl(GitHubAppConfig.organizationAccessUrl) }) {
                                Text(tr("Grant organization access on GitHub"))
                            }
                            OutlinedButton(onClick = { onOpenGitHubUrl(GitHubAppConfig.installUrl) }) {
                                Text(tr("Install app on organizations"))
                            }
                        }
                    }
                }
                else -> items(state.organizations, key = { it.id }) { organization ->
                    OrganizationRow(
                        organization = organization,
                        active = organization.login.equals(state.activeOrganization, ignoreCase = true),
                        onSelect = { viewModel.selectOrganization(organization.login, onContextChanged) },
                        onOpen = { onOpenProfile(organization.login) }
                    )
                }
            }

            if (connected) {
                item {
                    OutlinedButton(onClick = onLogout, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Login, null)
                        Spacer(Modifier.width(8.dp))
                        Text(tr("Log out of all accounts"))
                    }
                }
            }
        }
    }

    state.auth.code?.let { code ->
        AddGitHubAccountDialog(
            code = code,
            auth = state.auth,
            onOpenGitHubUrl = onOpenGitHubUrl,
            onCheck = { viewModel.checkAddAccount(onContextChanged) },
            onStartOver = { viewModel.startAddAccount(onContextChanged) },
            onCancel = viewModel::clearAuth
        )
    }

    state.auth.error?.takeIf { state.auth.code == null }?.let { error ->
        AlertDialog(
            onDismissRequest = viewModel::clearAuth,
            title = { Text(tr("Account login failed")) },
            text = { Text(error) },
            confirmButton = { TextButton(onClick = { viewModel.startAddAccount(onContextChanged) }) { Text(tr("Start over")) } },
            dismissButton = { TextButton(onClick = viewModel::clearAuth) { Text(tr("Close")) } }
        )
    }

    accountToRemove?.let { account ->
        AlertDialog(
            onDismissRequest = { accountToRemove = null },
            title = { Text("Remove @${account.login ?: account.id}?") },
            text = { Text(tr("This removes the encrypted session from GitHub Rock. It does not revoke the GitHub authorization itself.")) },
            confirmButton = {
                Button(onClick = {
                    accountToRemove = null
                    viewModel.removeAccount(account.id, onContextChanged)
                }) { Text(tr("Remove")) }
            },
            dismissButton = { TextButton(onClick = { accountToRemove = null }) { Text(tr("Cancel")) } }
        )
    }

    gitLabAccountToRemove?.let { account ->
        AlertDialog(
            onDismissRequest = { gitLabAccountToRemove = null },
            title = { Text("Remove @${account.username}?") },
            text = { Text(tr("This revokes the GitLab authorization when possible and removes the encrypted session from GitHub Rock.")) },
            confirmButton = {
                Button(onClick = {
                    gitLabAccountToRemove = null
                    viewModel.removeGitLabAccount(account.id)
                }) { Text(tr("Remove")) }
            },
            dismissButton = { TextButton(onClick = { gitLabAccountToRemove = null }) { Text(tr("Cancel")) } }
        )
    }
}

@Composable
private fun AccountRow(account: StoredAccount, active: Boolean, onSwitch: () -> Unit, onRemove: () -> Unit) {
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Avatar(account.avatarUrl, account.login ?: account.id)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(account.name ?: account.login ?: "GitHub account", fontWeight = FontWeight.Bold)
                Text("@${account.login ?: "unknown"}", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (active) Icon(Icons.Default.CheckCircle, "Active", tint = MaterialTheme.colorScheme.primary)
            else FilledTonalButton(onClick = onSwitch) { Text(tr("Switch")) }
            IconButton(onClick = onRemove) { Icon(Icons.Default.DeleteOutline, "Remove account") }
        }
    }
}

@Composable
private fun GitLabAccountRow(account: GitLabStoredAccount, active: Boolean, onSwitch: () -> Unit, onRemove: () -> Unit) {
    GlassCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Avatar(account.avatarUrl, account.username)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(account.name ?: account.username, fontWeight = FontWeight.Bold)
                Text("@${account.username} · GitLab", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (active) Icon(Icons.Default.CheckCircle, "Active GitLab account", tint = MaterialTheme.colorScheme.primary)
            else TextButton(onClick = onSwitch) { Text(tr("Switch")) }
            IconButton(onClick = onRemove) { Icon(Icons.Default.DeleteOutline, "Remove GitLab account") }
        }
    }
}

@Composable
private fun OrganizationRow(
    organization: GitHubOrganizationAccount,
    active: Boolean,
    onSelect: () -> Unit,
    onOpen: () -> Unit
) {
    GlassCard(onClick = onSelect) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Avatar(organization.avatarUrl, organization.login)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(organization.login, fontWeight = FontWeight.Bold)
                Text(
                    organization.description?.takeIf(String::isNotBlank) ?: "GitHub organization",
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (active) Icon(Icons.Default.CheckCircle, "Active organization", tint = MaterialTheme.colorScheme.primary)
            else TextButton(onClick = onSelect) { Text(tr("Use")) }
            TextButton(onClick = onOpen) { Text(tr("Open")) }
        }
    }
}

@Composable
private fun AccountContextCard(avatarUrl: String, title: String, subtitle: String, badge: String, onClick: () -> Unit) {
    GlassCard(onClick = onClick) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Avatar(avatarUrl, title)
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(badge, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun Avatar(url: String?, fallback: String) {
    if (!url.isNullOrBlank()) {
        coil3.compose.AsyncImage(
            model = url,
            contentDescription = "$fallback avatar",
            modifier = Modifier.size(52.dp).clip(MaterialTheme.shapes.extraLarge)
        )
    } else {
        Surface(
            modifier = Modifier.size(52.dp),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.AccountCircle, null) }
        }
    }
}

private fun Throwable.accountMessage(): String = when (this) {
    is retrofit2.HttpException -> when (code()) {
        401 -> "This GitHub session expired. Sign in again."
        403 -> "GitHub denied organization access. Grant organization access on GitHub (or complete organization SSO), then retry. The API rate limit can also cause this."
        else -> "GitHub request failed (HTTP ${code()})."
    }
    is java.io.IOException -> "Network unavailable. Check your connection and retry."
    else -> message ?: "Unable to manage GitHub accounts."
}

/**
 * Add-account device authorization dialog shared by the account screens.
 * "Open GitHub" uses the direct verification link with the code pre-filled,
 * and authorization is polled automatically while the dialog is shown.
 */
@Composable
internal fun AddGitHubAccountDialog(
    code: DeviceCodeResponse,
    auth: AccountAuthUiState,
    onOpenGitHubUrl: (String) -> Unit,
    onCheck: () -> Unit,
    onStartOver: () -> Unit,
    onCancel: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var copied by remember(code.userCode) { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(tr("Add GitHub account")) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text(
                    tr("Tap Open GitHub — your one-time code is filled in for you. Approve GitHub Rock, then return here; the account is added automatically."),
                    style = MaterialTheme.typography.bodyMedium
                )
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(tr("YOUR DEVICE CODE"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            code.userCode,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold
                        )
                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(code.userCode))
                                copied = true
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (copied) "Copied" else "Copy code")
                        }
                    }
                }
                Text(
                    tr("GitHub verification page"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(code.verificationUri, color = MaterialTheme.colorScheme.primary)
                if (auth.checking) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            auth.status ?: "Waiting for approval on GitHub…",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    auth.status?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                auth.error?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = onStartOver, modifier = Modifier.fillMaxWidth()) {
                        Text(tr("Start over"))
                    }
                }
                TextButton(onClick = onCancel, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Cancel"))
                }
            }
        },
        confirmButton = {
            Button(onClick = { onOpenGitHubUrl(code.directVerificationUri) }) { Text(tr("Open GitHub")) }
        },
        dismissButton = {
            TextButton(onClick = onCheck) { Text(tr("I've approved — Check")) }
        }
    )
}
