package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubPinnedRepository
import com.sayanthrock.githubrock.core.model.GitHubProfileDetails
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.navigation.NativeProfileSection
import com.sayanthrock.githubrock.core.navigation.normalizedGitHubLogin
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.data.repository.GitHubProfileDetailsResolver
import com.sayanthrock.githubrock.data.repository.NativeProfileRepository
import com.sayanthrock.githubrock.data.repository.ProfilePinsStatusRepository
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.motion.RockReveal
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import retrofit2.HttpException

data class NativeProfileUiState(
    val profile: GitHubUser? = null,
    val details: GitHubProfileDetails? = null,
    val section: NativeProfileSection = NativeProfileSection.Repositories,
    val repositories: List<GitHubRepositoryModel> = emptyList(),
    val people: List<GitHubUser> = emptyList(),
    val loading: Boolean = true,
    val error: String? = null,
    val canFollow: Boolean = false,
    val isOwnProfile: Boolean = false,
    val followStateLoaded: Boolean = false,
    val isFollowing: Boolean = false,
    val followUpdating: Boolean = false,
    val followError: String? = null,
    val pinnableRepositories: List<GitHubPinnedRepository> = emptyList(),
    val pinnableLoading: Boolean = false,
    val pinsSaving: Boolean = false,
    val statusSaving: Boolean = false,
    val pinsStatusError: String? = null,
    val pinsStatusMessage: String? = null
)

@HiltViewModel
class NativeProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: NativeProfileRepository,
    private val detailsResolver: GitHubProfileDetailsResolver,
    private val pinsStatusRepository: ProfilePinsStatusRepository
) : ViewModel() {
    private val login: String = checkNotNull(savedStateHandle["login"])
    private val initialSection = NativeProfileSection.fromRoute(savedStateHandle["section"])
    private val _state = MutableStateFlow(NativeProfileUiState(section = initialSection))
    val state: StateFlow<NativeProfileUiState> = _state.asStateFlow()
    private var contentJob: Job? = null
    private var followJob: Job? = null
    private var followConfiguration: Pair<Boolean, String?>? = null

    init {
        load(initialSection)
    }

    fun configureFollow(connected: Boolean, ownLogin: String?) {
        val normalizedOwnLogin = normalizedGitHubLogin(ownLogin)
        val isOwnProfile = normalizedOwnLogin?.equals(login, ignoreCase = true) == true
        val configuration = connected to normalizedOwnLogin
        if (followConfiguration == configuration && _state.value.followStateLoaded) return
        followConfiguration = configuration
        val canFollow = connected && !isOwnProfile
        _state.update {
            it.copy(
                canFollow = canFollow,
                isOwnProfile = isOwnProfile,
                followStateLoaded = !canFollow,
                followError = null
            )
        }
        if (canFollow) loadFollowStatus()
    }

    fun selectSection(section: NativeProfileSection) {
        if (section == _state.value.section && !_state.value.loading) return
        load(section)
    }

    fun refresh() {
        load(_state.value.section)
        if (_state.value.canFollow) loadFollowStatus()
    }

    fun toggleFollow() {
        val current = _state.value
        if (!current.canFollow || !current.followStateLoaded || current.followUpdating) return
        val desired = !current.isFollowing
        followJob?.cancel()
        followJob = viewModelScope.launch {
            _state.update { it.copy(followUpdating = true, followError = null) }
            runCatchingPreservingCancellation { repository.setFollowing(login, desired) }
                .onSuccess { accepted ->
                    if (!accepted) {
                        _state.update {
                            it.copy(
                                followUpdating = false,
                                followError = "GitHub did not accept the follow change. Sign in again if Follow permission was not granted."
                            )
                        }
                    } else {
                        _state.update { state ->
                            val delta = if (desired) 1 else -1
                            state.copy(
                                profile = state.profile?.copy(
                                    followers = (state.profile.followers + delta).coerceAtLeast(0)
                                ),
                                isFollowing = desired,
                                followUpdating = false,
                                followError = null
                            )
                        }
                    }
                }
                .onFailure { problem ->
                    _state.update {
                        it.copy(followUpdating = false, followError = problem.profileMessage(followAction = true))
                    }
                }
        }
    }

    fun clearPinsStatusAction() {
        _state.update { it.copy(pinsStatusError = null, pinsStatusMessage = null) }
    }

    fun loadPinnableRepositories() {
        if (_state.value.pinnableLoading || _state.value.pinnableRepositories.isNotEmpty()) return
        viewModelScope.launch {
            _state.update { it.copy(pinnableLoading = true, pinsStatusError = null) }
            runCatchingPreservingCancellation { pinsStatusRepository.pinnableRepositories(login) }
                .onSuccess { repositories ->
                    _state.update {
                        it.copy(pinnableRepositories = repositories, pinnableLoading = false)
                    }
                }
                .onFailure { problem ->
                    _state.update {
                        it.copy(pinnableLoading = false, pinsStatusError = problem.pinsStatusMessage())
                    }
                }
        }
    }

    fun savePinnedRepositories(orderedNodeIds: List<String>) {
        if (_state.value.pinsSaving) return
        viewModelScope.launch {
            _state.update { it.copy(pinsSaving = true, pinsStatusError = null, pinsStatusMessage = null) }
            runCatchingPreservingCancellation {
                pinsStatusRepository.updatePinnedRepositories(orderedNodeIds)
            }.onSuccess { pinned ->
                _state.update { state ->
                    state.copy(
                        pinsSaving = false,
                        details = state.details?.copy(pinnedRepositories = pinned),
                        pinsStatusMessage = "Pinned repositories saved on GitHub."
                    )
                }
            }.onFailure { problem ->
                _state.update {
                    it.copy(pinsSaving = false, pinsStatusError = problem.pinsStatusMessage())
                }
            }
        }
    }

    fun saveStatus(emoji: String?, message: String?, limitedAvailability: Boolean) {
        if (_state.value.statusSaving) return
        viewModelScope.launch {
            _state.update { it.copy(statusSaving = true, pinsStatusError = null, pinsStatusMessage = null) }
            runCatchingPreservingCancellation {
                pinsStatusRepository.changeStatus(emoji, message, limitedAvailability)
            }.onSuccess { status ->
                _state.update { state ->
                    state.copy(
                        statusSaving = false,
                        details = state.details?.copy(status = status),
                        pinsStatusMessage = "Status saved on GitHub."
                    )
                }
            }.onFailure { problem ->
                _state.update {
                    it.copy(statusSaving = false, pinsStatusError = problem.pinsStatusMessage())
                }
            }
        }
    }

    fun clearStatus() {
        if (_state.value.statusSaving) return
        viewModelScope.launch {
            _state.update { it.copy(statusSaving = true, pinsStatusError = null, pinsStatusMessage = null) }
            runCatchingPreservingCancellation { pinsStatusRepository.clearStatus() }
                .onSuccess { status ->
                    _state.update { state ->
                        state.copy(
                            statusSaving = false,
                            details = state.details?.copy(status = status),
                            pinsStatusMessage = "Status cleared on GitHub."
                        )
                    }
                }
                .onFailure { problem ->
                    _state.update {
                        it.copy(statusSaving = false, pinsStatusError = problem.pinsStatusMessage())
                    }
                }
        }
    }

    private fun load(section: NativeProfileSection) {
        contentJob?.cancel()
        contentJob = viewModelScope.launch {
            _state.update {
                it.copy(section = section, loading = true, error = null, people = emptyList())
            }
            runCatchingPreservingCancellation {
                coroutineScope {
                    val profileTask = async { repository.profile(login) }
                    val detailsTask = async { runCatchingPreservingCancellation { detailsResolver.resolve(login) }.getOrNull() }
                    val repositoriesTask = async {
                        if (_state.value.repositories.isNotEmpty()) _state.value.repositories else repository.repositories(login)
                    }
                    val peopleTask = async {
                        when (section) {
                            NativeProfileSection.Repositories -> emptyList()
                            NativeProfileSection.Followers -> repository.followers(login)
                            NativeProfileSection.Following -> repository.following(login)
                        }
                    }
                    LoadedProfile(
                        profile = profileTask.await(),
                        details = detailsTask.await(),
                        repositories = repositoriesTask.await(),
                        people = peopleTask.await()
                    )
                }
            }.onSuccess { loaded ->
                _state.update {
                    it.copy(
                        profile = loaded.profile,
                        details = loaded.details,
                        repositories = loaded.repositories,
                        people = loaded.people,
                        loading = false,
                        error = null
                    )
                }
            }.onFailure { problem ->
                _state.update { it.copy(loading = false, error = problem.profileMessage()) }
            }
        }
    }

    private fun loadFollowStatus() {
        followJob?.cancel()
        followJob = viewModelScope.launch {
            _state.update { it.copy(followStateLoaded = false, followError = null) }
            runCatchingPreservingCancellation { repository.isFollowing(login) }
                .onSuccess { following ->
                    _state.update { it.copy(isFollowing = following, followStateLoaded = true) }
                }
                .onFailure { problem ->
                    _state.update {
                        it.copy(
                            followStateLoaded = true,
                            followError = problem.profileMessage(followAction = true)
                        )
                    }
                }
        }
    }

    private data class LoadedProfile(
        val profile: GitHubUser,
        val details: GitHubProfileDetails?,
        val repositories: List<GitHubRepositoryModel>,
        val people: List<GitHubUser>
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NativeProfileScreen(
    mode: AppMode,
    ownLogin: String?,
    onBack: () -> Unit,
    onOpenRepository: (GitHubRepositoryModel) -> Unit,
    onOpenProfile: (String) -> Unit,
    viewModel: NativeProfileViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val errorMessage = state.error
    val context = LocalContext.current
    var query by rememberSaveable(state.profile?.login) { mutableStateOf("") }
    var filterName by rememberSaveable(state.profile?.login) { mutableStateOf(ProfileRepositoryFilter.All.name) }
    val filter = ProfileRepositoryFilter.entries.firstOrNull { it.name == filterName } ?: ProfileRepositoryFilter.All

    LaunchedEffect(mode, ownLogin) {
        viewModel.configureFollow(mode == AppMode.Connected, ownLogin)
    }

    val filteredRepositories = remember(state.repositories, query, filter) {
        filterProfileRepositories(state.repositories, query, filter)
    }

    val openExternal: (String) -> Unit = { rawUrl ->
        val url = if (rawUrl.startsWith("https://", ignoreCase = true)) rawUrl else "https://$rawUrl"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        state.profile?.login ?: "GitHub profile",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = tr("Back"))
                    }
                },
                actions = {
                    state.profile?.login?.let { login ->
                        IconButton(
                            onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "https://github.com/$login")
                                }
                                runCatching { context.startActivity(Intent.createChooser(share, "Share profile")) }
                            }
                        ) {
                            Icon(Icons.Default.Share, contentDescription = tr("Share profile"))
                        }
                    }
                    IconButton(onClick = viewModel::refresh) {
                        Icon(Icons.Default.Refresh, contentDescription = tr("Refresh profile"))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentAlignment = Alignment.TopCenter
        ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = RockSpacing.screen,
                end = RockSpacing.screen,
                top = RockSpacing.sm,
                bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current
            ),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
        ) {
            item {
                RockReveal(0) {
                    ProfileDashboardHeader(
                        profile = state.profile,
                        isOwnProfile = state.isOwnProfile,
                        canFollow = state.canFollow,
                        followStateLoaded = state.followStateLoaded,
                        isFollowing = state.isFollowing,
                        followUpdating = state.followUpdating,
                        onToggleFollow = viewModel::toggleFollow,
                        onRepositories = { viewModel.selectSection(NativeProfileSection.Repositories) },
                        onFollowers = { viewModel.selectSection(NativeProfileSection.Followers) },
                        onFollowing = { viewModel.selectSection(NativeProfileSection.Following) }
                    )
                }
            }

            item { RockReveal(1) { ContributionActivityCard(state.details) } }
            item { RockReveal(2) { ProfileIdentitySummary(state.profile, state.details, openExternal) } }
            item {
                RockReveal(3) {
                    ProfilePinsStatusSection(
                        details = state.details,
                        isOwnProfile = state.isOwnProfile,
                        connected = mode == AppMode.Connected,
                        pinnable = state.pinnableRepositories,
                        pinnableLoading = state.pinnableLoading,
                        pinsSaving = state.pinsSaving,
                        statusSaving = state.statusSaving,
                        actionError = state.pinsStatusError,
                        actionMessage = state.pinsStatusMessage,
                        onLoadPinnable = viewModel::loadPinnableRepositories,
                        onSavePins = viewModel::savePinnedRepositories,
                        onSaveStatus = viewModel::saveStatus,
                        onClearStatus = viewModel::clearStatus,
                        onOpenPinned = { pinned ->
                            val owner = pinned.nameWithOwner.substringBefore('/', "")
                            if (owner.isNotBlank()) {
                                onOpenRepository(
                                    GitHubRepositoryModel(
                                        id = pinned.nameWithOwner.hashCode().toLong(),
                                        name = pinned.name,
                                        fullName = pinned.nameWithOwner,
                                        owner = Owner(owner),
                                        description = pinned.description,
                                        private = pinned.isPrivate,
                                        htmlUrl = pinned.url,
                                        language = pinned.language,
                                        stars = pinned.stars
                                    )
                                )
                            } else if (pinned.url.isNotBlank()) {
                                openExternal(pinned.url)
                            }
                        },
                        onOpenGitHubProfile = {
                            state.profile?.login?.let { login ->
                                openExternal("https://github.com/$login")
                            }
                        },
                        onClearAction = viewModel::clearPinsStatusAction
                    )
                }
            }

            state.followError?.let { message ->
                item { RockReveal(3) { GlassCard { Text(message, color = MaterialTheme.colorScheme.error) } } }
            }

            if (state.section == NativeProfileSection.Repositories) {
                item {
                    RockReveal(3) {
                        ProfileRepositoryToolbar(
                            query = query,
                            onQueryChange = { query = it },
                            selectedFilter = filter,
                            onFilterChange = { filterName = it.name },
                            shown = filteredRepositories.size,
                            total = state.repositories.size,
                            filterCounts = ProfileRepositoryFilter.entries.associateWith { option ->
                                filterProfileRepositories(state.repositories, query, option).size
                            }
                        )
                    }
                }
            }

            when {
                state.loading -> item {
                    RockReveal(4) {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 54.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            AppLoadingIndicator()
                        }
                    }
                }
                errorMessage != null -> item {
                    RockReveal(4) {
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(errorMessage, color = MaterialTheme.colorScheme.error)
                                OutlinedButton(onClick = viewModel::refresh) {
                                    Icon(Icons.Default.Refresh, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(tr("Retry"))
                                }
                            }
                        }
                    }
                }
                state.section == NativeProfileSection.Repositories && filteredRepositories.isEmpty() -> item {
                    RockReveal(4) {
                        if (query.isBlank() && filter == ProfileRepositoryFilter.All) {
                            ProfileEmpty("No public repositories to show.")
                        } else {
                            GlassCard {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Text(
                                        tr("No repositories match this search and filter."),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    OutlinedButton(
                                        onClick = {
                                            query = ""
                                            filterName = ProfileRepositoryFilter.All.name
                                        }
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = null)
                                        Spacer(Modifier.width(8.dp))
                                        Text(tr("Clear search and filter"))
                                    }
                                }
                            }
                        }
                    }
                }
                state.section != NativeProfileSection.Repositories && state.people.isEmpty() -> item {
                    RockReveal(4) { ProfileEmpty("No ${state.section.title.lowercase()} to show.") }
                }
                state.section == NativeProfileSection.Repositories -> itemsIndexed(
                    items = filteredRepositories,
                    key = { _, repository -> repository.id }
                ) { index, repository ->
                    RockReveal(index + 4) {
                        ProfileRepositoryCard(repository) { onOpenRepository(repository) }
                    }
                }
                else -> itemsIndexed(items = state.people, key = { _, person -> person.id }) { index, person ->
                    RockReveal(index + 4) {
                        ProfilePersonCard(person) { onOpenProfile(person.login) }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun ProfileEmpty(message: String) {
    GlassCard {
        Text(
            message,
            modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

private fun Throwable.profileMessage(followAction: Boolean = false): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Your GitHub session expired. Sign in again."
        403 -> if (followAction) {
            "GitHub denied Follow access. Sign out and sign in again to grant user:follow permission."
        } else {
            "GitHub denied this profile request or the API limit was reached."
        }
        404 -> "This GitHub profile is unavailable."
        else -> "GitHub profile request failed (HTTP ${code()})."
    }
    is java.io.IOException -> "Network unavailable. Check your connection and retry."
    else -> message ?: "Unable to load this GitHub profile."
}

private fun Throwable.pinsStatusMessage(): String = when (this) {
    is HttpException -> when (code()) {
        401 -> "Your GitHub session expired. Sign in again, then retry."
        403 -> "GitHub denied this change or the API limit was reached. " +
            "Sign in again and approve profile access, then retry."
        else -> "GitHub request failed (HTTP ${code()}). Nothing was changed."
    }
    is java.io.IOException -> "Network unavailable. Check your connection and retry. Nothing was changed."
    else -> message ?: "GitHub could not complete this change. Nothing was changed."
}
