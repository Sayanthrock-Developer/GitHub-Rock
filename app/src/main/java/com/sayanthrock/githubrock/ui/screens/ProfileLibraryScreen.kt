package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.data.repository.GitHubStarList
import com.sayanthrock.githubrock.data.repository.ProfileLibraryRepository
import com.sayanthrock.githubrock.data.repository.StarListsRepository
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.icons.RockIcon
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProfileLibrarySection(val route: String, val title: String, val subtitle: String, val icon: ImageVector) {
    Stars("stars", "Stars", "Repositories starred on GitHub", RockIcon.Star.vector()),
    StarLists("star-lists", "Star lists", "Your GitHub star lists", RockIcon.Star.vector()),
    Favourites("favourites", "Favourites", "Repositories pinned inside GitHub Rock", RockIcon.Favorite.vector()),
    RecentlyViewed("recent", "Recently viewed", "Repositories opened on this device", RockIcon.History.vector());
    companion object { fun fromRoute(value: String?) = entries.firstOrNull { it.route.equals(value, true) } ?: Stars }
}

data class ProfileLibraryUiState(
    val section: ProfileLibrarySection = ProfileLibrarySection.Stars,
    val repositories: List<GitHubRepositoryModel> = emptyList(),
    val favouriteKeys: Set<String> = emptySet(),
    val searchResults: List<GitHubRepositoryModel> = emptyList(),
    val searching: Boolean = false,
    val searchError: String? = null,
    val hasSearched: Boolean = false,
    val loading: Boolean = false,
    val error: String? = null,
    val starLists: List<GitHubStarList> = emptyList(),
    val selectedStarListId: String? = null,
    val starListError: String? = null,
    val starListBusy: Boolean = false,
    val starListMessage: String? = null
)

@HiltViewModel
class ProfileLibraryViewModel @Inject constructor(
    private val repository: ProfileLibraryRepository,
    private val starListsRepository: StarListsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(ProfileLibraryUiState())
    val state: StateFlow<ProfileLibraryUiState> = _state.asStateFlow()
    private var loadedSection: ProfileLibrarySection? = null
    // Monotonic load id: a slow earlier load (e.g. Stars paging) finishing
    // after a newer section/refresh must not overwrite it or clear its
    // loading state — that read as "starred stuck loading" (Komi #1210).
    private var loadGeneration = 0

    init { viewModelScope.launch { repository.favouriteKeys.collect { keys -> _state.update { it.copy(favouriteKeys = keys) } } } }

    fun open(section: ProfileLibrarySection) {
        if (loadedSection == section) return
        _state.update { it.copy(section = section) }
        refresh()
    }

    fun refresh() {
        val section = _state.value.section
        val generation = ++loadGeneration
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatchingPreservingCancellation { loadRepositories(section) }
                .onSuccess { repositories ->
                    if (generation == loadGeneration && _state.value.section == section) {
                        loadedSection = section
                        _state.update { it.copy(repositories = repositories, loading = false, error = null) }
                        if (section == ProfileLibrarySection.Stars ||
                            section == ProfileLibrarySection.StarLists
                        ) {
                            loadStarLists(generation, section)
                        }
                    }
                }
                .onFailure { problem ->
                    if (generation == loadGeneration && _state.value.section == section) {
                        _state.update { it.copy(loading = false, error = problem.libraryMessage()) }
                    }
                }
        }
    }

    fun toggleFavourite(repositoryModel: GitHubRepositoryModel) {
        val key = repositoryModel.profileLibraryKey()
        val currentlyFavourite = key in _state.value.favouriteKeys
        viewModelScope.launch { repository.toggleFavourite(repositoryModel.fullName) }
        _state.update { current ->
            val updatedKeys = if (currentlyFavourite) current.favouriteKeys - key else current.favouriteKeys + key
            val updatedRepos = if (current.section == ProfileLibrarySection.Favourites) {
                if (currentlyFavourite) {
                    current.repositories.filterNot { repo -> repo.profileLibraryKey() == key }
                } else if (current.repositories.none { repo -> repo.profileLibraryKey() == key }) {
                    listOf(repositoryModel) + current.repositories
                } else {
                    current.repositories
                }
            } else {
                current.repositories
            }
            current.copy(favouriteKeys = updatedKeys, repositories = updatedRepos)
        }
    }

    fun removeRecentlyViewed(repositoryModel: GitHubRepositoryModel) {
        viewModelScope.launch {
            runCatchingPreservingCancellation { repository.removeRecentlyViewed(repositoryModel.fullName) }
                .onSuccess {
                    _state.update { current ->
                        current.copy(repositories = current.repositories.filterNot { it.profileLibraryKey() == repositoryModel.profileLibraryKey() })
                    }
                }
        }
    }

    fun clearRecentlyViewed() {
        viewModelScope.launch {
            runCatchingPreservingCancellation { repository.clearRecentlyViewed() }
                .onSuccess {
                    _state.update { it.copy(repositories = emptyList()) }
                }
        }
    }

    private fun loadStarLists(generation: Int, section: ProfileLibrarySection) {
        viewModelScope.launch {
            runCatchingPreservingCancellation { starListsRepository.starLists() }
                .onSuccess { lists ->
                    if (generation == loadGeneration && _state.value.section == section) {
                        _state.update { current ->
                            val selected = lists.firstOrNull { it.id == current.selectedStarListId }
                                ?: lists.firstOrNull()
                            current.copy(
                                starLists = lists,
                                selectedStarListId = selected?.id,
                                starListError = null,
                                repositories = if (section == ProfileLibrarySection.StarLists) {
                                    selected?.repositories.orEmpty()
                                } else {
                                    current.repositories
                                }
                            )
                        }
                    }
                }
                .onFailure { problem ->
                    if (generation == loadGeneration && _state.value.section == section) {
                        _state.update {
                            it.copy(
                                starListError = problem.message
                                    ?: "GitHub could not load star lists.",
                                error = if (section == ProfileLibrarySection.StarLists) {
                                    problem.message ?: "GitHub could not load star lists."
                                } else {
                                    it.error
                                }
                            )
                        }
                    }
                }
        }
    }

    fun selectStarList(list: GitHubStarList) {
        _state.update {
            it.copy(selectedStarListId = list.id, repositories = list.repositories, error = null)
        }
    }

    fun createStarList(name: String, description: String, isPrivate: Boolean) {
        if (_state.value.starListBusy) return
        viewModelScope.launch {
            _state.update { it.copy(starListBusy = true, starListError = null, starListMessage = null) }
            runCatchingPreservingCancellation {
                starListsRepository.createStarList(name, description, isPrivate)
            }.onSuccess { created ->
                _state.update { current ->
                    current.copy(
                        starLists = current.starLists + created,
                        selectedStarListId = created.id,
                        repositories = if (current.section == ProfileLibrarySection.StarLists) {
                            created.repositories
                        } else {
                            current.repositories
                        },
                        starListBusy = false,
                        starListMessage = "Star list created on GitHub."
                    )
                }
            }.onFailure { problem ->
                _state.update {
                    it.copy(
                        starListBusy = false,
                        starListError = problem.message ?: "GitHub could not create this star list."
                    )
                }
            }
        }
    }

    fun deleteStarList(list: GitHubStarList) {
        if (_state.value.starListBusy) return
        viewModelScope.launch {
            _state.update { it.copy(starListBusy = true, starListError = null, starListMessage = null) }
            runCatchingPreservingCancellation { starListsRepository.deleteStarList(list.id) }
                .onSuccess {
                    _state.update { current ->
                        val remaining = current.starLists.filterNot { it.id == list.id }
                        val selected = remaining.firstOrNull()
                        current.copy(
                            starLists = remaining,
                            selectedStarListId = selected?.id,
                            repositories = if (current.section == ProfileLibrarySection.StarLists) {
                                selected?.repositories.orEmpty()
                            } else {
                                current.repositories
                            },
                            starListBusy = false,
                            starListMessage = "Star list deleted on GitHub."
                        )
                    }
                }
                .onFailure { problem ->
                    _state.update {
                        it.copy(
                            starListBusy = false,
                            starListError = problem.message
                                ?: "GitHub could not delete this star list."
                        )
                    }
                }
        }
    }

    /** Sets exactly which star lists [repositoryModel] belongs to, on GitHub. */
    fun setRepositoryStarLists(repositoryModel: GitHubRepositoryModel, listIds: Set<String>) {
        if (_state.value.starListBusy) return
        if (repositoryModel.nodeId.isBlank()) {
            _state.update {
                it.copy(starListError = "GitHub did not return this repository id. Refresh and try again.")
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(starListBusy = true, starListError = null, starListMessage = null) }
            runCatchingPreservingCancellation {
                starListsRepository.setRepositoryLists(repositoryModel.nodeId, listIds.toList())
            }.onSuccess { confirmedIds ->
                _state.update { current ->
                    val updatedLists = current.starLists.map { list ->
                        val inList = list.id in confirmedIds
                        val hasRepo = list.repositories.any {
                            it.profileLibraryKey() == repositoryModel.profileLibraryKey()
                        }
                        when {
                            inList && !hasRepo -> list.copy(
                                totalCount = list.totalCount + 1,
                                repositories = list.repositories + repositoryModel
                            )
                            !inList && hasRepo -> list.copy(
                                totalCount = (list.totalCount - 1).coerceAtLeast(0),
                                repositories = list.repositories.filterNot {
                                    it.profileLibraryKey() == repositoryModel.profileLibraryKey()
                                }
                            )
                            else -> list
                        }
                    }
                    val selected = updatedLists.firstOrNull { it.id == current.selectedStarListId }
                    current.copy(
                        starLists = updatedLists,
                        repositories = if (current.section == ProfileLibrarySection.StarLists) {
                            selected?.repositories.orEmpty()
                        } else {
                            current.repositories
                        },
                        starListBusy = false,
                        starListMessage = "Star lists updated on GitHub."
                    )
                }
            }.onFailure { problem ->
                _state.update {
                    it.copy(
                        starListBusy = false,
                        starListError = problem.message
                            ?: "GitHub could not update this repository's lists."
                    )
                }
            }
        }
    }

    fun searchForFavourites(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isBlank()) {
            clearFavouriteSearch()
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(searching = true, searchError = null, hasSearched = true) }
            runCatchingPreservingCancellation { repository.searchRepositories(trimmed) }
                .onSuccess { results ->
                    _state.update { it.copy(searchResults = results, searching = false, searchError = null) }
                }
                .onFailure { problem ->
                    _state.update { it.copy(searching = false, searchError = problem.libraryMessage()) }
                }
        }
    }

    fun clearFavouriteSearch() {
        _state.update { it.copy(searchResults = emptyList(), searching = false, searchError = null, hasSearched = false) }
    }

    private suspend fun loadRepositories(section: ProfileLibrarySection): List<GitHubRepositoryModel> = when (section) {
        ProfileLibrarySection.Stars -> repository.starredRepositories()
        // Repositories come from the selected star list once lists load.
        ProfileLibrarySection.StarLists -> emptyList()
        ProfileLibrarySection.RecentlyViewed -> repository.recentlyViewed()
        ProfileLibrarySection.Favourites -> repository.favouriteKeys.first().take(50).mapNotNull { key ->
            val owner = key.substringBefore('/', "")
            val name = key.substringAfter('/', "")
            if (owner.isBlank() || name.isBlank()) null else repository.repository(owner, name)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileLibraryScreen(section: ProfileLibrarySection, onBack: () -> Unit, onOpenRepository: (GitHubRepositoryModel) -> Unit, viewModel: ProfileLibraryViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable(section.route) { mutableStateOf("") }
    var gitHubSearchQuery by rememberSaveable(section.route) { mutableStateOf("") }
    var showCreateStarList by rememberSaveable(section.route) { mutableStateOf(false) }
    var deleteStarListTarget by remember { mutableStateOf<GitHubStarList?>(null) }
    var listsTarget by remember { mutableStateOf<GitHubRepositoryModel?>(null) }
    LaunchedEffect(section) { viewModel.open(section) }
    val visibleRepositories = remember(state.repositories, query) {
        val normalized = query.trim()
        if (normalized.isBlank()) state.repositories else state.repositories.filter { it.name.contains(normalized, true) || it.owner.login.contains(normalized, true) || it.fullName.contains(normalized, true) || it.description.orEmpty().contains(normalized, true) || it.language.orEmpty().contains(normalized, true) }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, topBar = {
        TopAppBar(
            title = { Column { Text(section.title, fontWeight = FontWeight.Bold); Text(section.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
            navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } },
            actions = {
                if (section == ProfileLibrarySection.RecentlyViewed && state.repositories.isNotEmpty()) {
                    TextButton(onClick = viewModel::clearRecentlyViewed) {
                        Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(tr("Clear all"))
                    }
                }
                IconButton(onClick = viewModel::refresh) { Icon(RockIcon.Refresh.vector(), "Refresh ${section.title}") }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
            )
        )
    }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                ProfileLibrarySummary(
                    section.icon,
                    section.title,
                    section.subtitle,
                    if (section == ProfileLibrarySection.StarLists) {
                        state.starLists.size
                    } else {
                        state.repositories.size
                    }
                )
            }
            if (section == ProfileLibrarySection.Stars ||
                section == ProfileLibrarySection.StarLists
            ) {
                item {
                    StarListsCard(
                        state = state,
                        showLists = section == ProfileLibrarySection.StarLists,
                        onCreate = { showCreateStarList = true },
                        onSelect = viewModel::selectStarList,
                        onDelete = { deleteStarListTarget = it }
                    )
                }
            }
            if (section == ProfileLibrarySection.Favourites) {
                item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Search & add repositories"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedTextField(
                                    value = gitHubSearchQuery,
                                    onValueChange = {
                                        gitHubSearchQuery = it
                                        if (it.isBlank()) viewModel.clearFavouriteSearch()
                                    },
                                    modifier = Modifier.weight(1f),
                                    singleLine = true,
                                    label = { Text(tr("Search GitHub to add")) },
                                    placeholder = { Text("owner/repo or keyword") },
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(onSearch = { viewModel.searchForFavourites(gitHubSearchQuery) }),
                                    trailingIcon = {
                                        if (gitHubSearchQuery.isNotBlank()) {
                                            IconButton(onClick = {
                                                gitHubSearchQuery = ""
                                                viewModel.clearFavouriteSearch()
                                            }) {
                                                Icon(Icons.Default.Close, contentDescription = tr("Clear"))
                                            }
                                        }
                                    }
                                )
                                Button(
                                    onClick = { viewModel.searchForFavourites(gitHubSearchQuery) },
                                    enabled = !state.searching && gitHubSearchQuery.isNotBlank()
                                ) {
                                    Icon(Icons.Default.Search, contentDescription = tr("Search"), modifier = Modifier.size(18.dp))
                                }
                            }
                            if (state.searching) {
                                LinearProgressIndicator(Modifier.fillMaxWidth())
                            }
                            state.searchError?.let { err ->
                                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }
                            if (state.hasSearched && !state.searching && state.searchResults.isEmpty() && state.searchError == null) {
                                Text(tr("No matching repositories found on GitHub."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                if (state.searchResults.isNotEmpty()) {
                    item {
                        Text(tr("Search results"), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    items(state.searchResults, key = { "search-${it.id}" }) { repo ->
                        ProfileLibraryRepositoryCard(
                            repository = repo,
                            isFavourite = repo.profileLibraryKey() in state.favouriteKeys,
                            onToggleFavourite = { viewModel.toggleFavourite(repo) },
                            onClick = { onOpenRepository(repo) }
                        )
                    }
                }
            }
            item { OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Filter ${section.title.lowercase()}") }, placeholder = { Text(tr("Name, owner, description, or language")) }) }
            when {
                state.loading -> item { Box(Modifier.fillMaxWidth().padding(vertical = 56.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
                state.error != null -> item { val errorMessage = state.error ?: return@item; GlassCard { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { Text(errorMessage, color = MaterialTheme.colorScheme.error); OutlinedButton(onClick = viewModel::refresh) { Icon(RockIcon.Refresh.vector(), null); Spacer(Modifier.width(8.dp)); Text(tr("Retry")) } } } }
                visibleRepositories.isEmpty() -> item { ProfileLibraryEmpty(section, query.isNotBlank()) }
                else -> items(visibleRepositories, key = GitHubRepositoryModel::id) { repo ->
                    ProfileLibraryRepositoryCard(
                        repository = repo,
                        isFavourite = repo.profileLibraryKey() in state.favouriteKeys,
                        onToggleFavourite = { viewModel.toggleFavourite(repo) },
                        onRemoveRecent = if (section == ProfileLibrarySection.RecentlyViewed) {
                            { viewModel.removeRecentlyViewed(repo) }
                        } else null,
                        onEditStarLists = if (
                            section == ProfileLibrarySection.Stars ||
                            section == ProfileLibrarySection.StarLists
                        ) {
                            { listsTarget = repo }
                        } else null,
                        onClick = { onOpenRepository(repo) }
                    )
                }
            }
        }
    }
    if (showCreateStarList) {
        CreateStarListDialog(
            busy = state.starListBusy,
            onDismiss = { showCreateStarList = false },
            onCreate = { name, description, isPrivate ->
                showCreateStarList = false
                viewModel.createStarList(name, description, isPrivate)
            }
        )
    }
    deleteStarListTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteStarListTarget = null },
            title = { Text(tr("Delete star list?")) },
            text = {
                Text(
                    "\"${target.name}\" will be deleted on GitHub. " +
                        "Repositories in it stay starred."
                )
            },
            confirmButton = {
                TextButton(
                    enabled = !state.starListBusy,
                    onClick = {
                        deleteStarListTarget = null
                        viewModel.deleteStarList(target)
                    }
                ) { Text(tr("Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { deleteStarListTarget = null }) { Text(tr("Cancel")) }
            }
        )
    }
    listsTarget?.let { target ->
        EditRepositoryStarListsDialog(
            repository = target,
            starLists = state.starLists,
            busy = state.starListBusy,
            onDismiss = { listsTarget = null },
            onSave = { ids ->
                listsTarget = null
                viewModel.setRepositoryStarLists(target, ids)
            }
        )
    }
}

@Composable
private fun StarListsCard(
    state: ProfileLibraryUiState,
    showLists: Boolean,
    onCreate: () -> Unit,
    onSelect: (GitHubStarList) -> Unit,
    onDelete: (GitHubStarList) -> Unit
) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    tr("Star lists"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(onClick = onCreate, enabled = !state.starListBusy) {
                    Text(tr("New list"))
                }
            }
            if (state.starListBusy) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            state.starListMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall)
            }
            state.starListError?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
            if (!showLists) {
                Text(
                    tr("Use the Lists button on a starred repository to add it to a list."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            } else if (state.starLists.isEmpty() && !state.loading && state.starListError == null) {
                Text(
                    tr("No star lists yet. Create one to organise starred repositories."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                state.starLists.forEach { list ->
                    val selected = list.id == state.selectedStarListId
                    Surface(
                        onClick = { onSelect(list) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = .12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(list.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    buildString {
                                        append("${list.totalCount} repositories")
                                        if (list.isPrivate) append(" · Private")
                                        list.description?.let { append(" · $it") }
                                    },
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (list.totalCount > list.repositories.size) {
                                    Text(
                                        "Showing first ${list.repositories.size} of ${list.totalCount}.",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            IconButton(onClick = { onDelete(list) }, enabled = !state.starListBusy) {
                                Icon(
                                    Icons.Default.Close,
                                    contentDescription = "Delete ${list.name}",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateStarListDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, Boolean) -> Unit
) {
    var name by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var isPrivate by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("New star list")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(tr("List name")) }
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(tr("Description (optional)")) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(tr("Private list"))
                    Switch(checked = isPrivate, onCheckedChange = { isPrivate = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && name.isNotBlank(),
                onClick = { onCreate(name, description, isPrivate) }
            ) { Text(tr("Create")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel")) }
        }
    )
}

@Composable
private fun EditRepositoryStarListsDialog(
    repository: GitHubRepositoryModel,
    starLists: List<GitHubStarList>,
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    var selectedIds by remember(repository.fullName) {
        mutableStateOf(
            starLists.filter { list ->
                list.repositories.any { it.profileLibraryKey() == repository.profileLibraryKey() }
            }.map { it.id }.toSet()
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Star lists")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    repository.fullName,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                if (starLists.isEmpty()) {
                    Text(
                        tr("No star lists yet. Create one first."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    starLists.forEach { list ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = list.id in selectedIds,
                                onCheckedChange = { checked ->
                                    selectedIds = if (checked) {
                                        selectedIds + list.id
                                    } else {
                                        selectedIds - list.id
                                    }
                                }
                            )
                            Column(Modifier.weight(1f)) {
                                Text(list.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                if (list.isPrivate) {
                                    Text(
                                        tr("Private"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !busy && starLists.isNotEmpty(),
                onClick = { onSave(selectedIds) }
            ) { Text(tr("Save")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel")) }
        }
    )
}

@Composable
private fun ProfileLibrarySummary(icon: ImageVector, title: String, subtitle: String, count: Int) {
    Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(18.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(52.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primary.copy(alpha = .12f)) { Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = MaterialTheme.colorScheme.primary) } }
            Column(Modifier.weight(1f)) { Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            Text(count.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun ProfileLibraryRepositoryCard(
    repository: GitHubRepositoryModel,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onRemoveRecent: (() -> Unit)? = null,
    onEditStarLists: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    GlassCard(onClick = onClick) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(repository.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(repository.owner.login, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
            Text(repository.description ?: "No repository description.", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) { Text("★ ${repository.stars}", style = MaterialTheme.typography.labelMedium); Text("Forks ${repository.forks}", style = MaterialTheme.typography.labelMedium); Text(repository.language ?: "Repository", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onToggleFavourite) { Icon(if (isFavourite) RockIcon.Favorite.vector(selected = true) else RockIcon.FavoriteBorder.vector(), if (isFavourite) "Remove from favourites" else "Add to favourites", tint = if (isFavourite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant) }
            onEditStarLists?.let { editLists ->
                TextButton(onClick = editLists) { Text(tr("Lists")) }
            }
            onRemoveRecent?.let { remove ->
                IconButton(onClick = remove) {
                    Icon(Icons.Default.Close, contentDescription = tr("Remove from recently viewed"), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    } }
}

@Composable
private fun ProfileLibraryEmpty(section: ProfileLibrarySection, filtered: Boolean) {
    GlassCard { Column(Modifier.fillMaxWidth().padding(vertical = 30.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(section.icon, null, Modifier.size(34.dp), tint = MaterialTheme.colorScheme.primary)
        Text(if (filtered) "No matching repositories" else when (section) { ProfileLibrarySection.Stars -> "No starred repositories"; ProfileLibrarySection.StarLists -> "No repositories in this list"; ProfileLibrarySection.Favourites -> "No favourites yet"; ProfileLibrarySection.RecentlyViewed -> "No recently viewed repositories" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(if (filtered) "Try another repository name, owner, language, or description." else when (section) { ProfileLibrarySection.Stars -> "Repositories starred on GitHub will appear here."; ProfileLibrarySection.StarLists -> "Add starred repositories to this list from the Stars screen."; ProfileLibrarySection.Favourites -> "Use the heart button in Stars or Recently viewed to pin repositories here."; ProfileLibrarySection.RecentlyViewed -> "Repositories you open in GitHub Rock will appear here." }, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
}

internal fun GitHubRepositoryModel.profileLibraryKey(): String = fullName.trim().lowercase(Locale.ROOT)

private fun Throwable.libraryMessage(): String = when (this) {
    is retrofit2.HttpException -> when (code()) { 401 -> "GitHub authentication is required."; 403 -> "GitHub rate limit or access restriction reached."; 404 -> "Repository data was not found."; else -> "GitHub request failed (${code()})." }
    else -> message ?: "Unable to load repository library."
}
