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
import com.sayanthrock.githubrock.data.repository.ProfileLibraryRepository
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
    val error: String? = null
)

@HiltViewModel
class ProfileLibraryViewModel @Inject constructor(private val repository: ProfileLibraryRepository) : ViewModel() {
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
            item { ProfileLibrarySummary(section.icon, section.title, section.subtitle, state.repositories.size) }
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
                        onClick = { onOpenRepository(repo) }
                    )
                }
            }
        }
    }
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
        Text(if (filtered) "No matching repositories" else when (section) { ProfileLibrarySection.Stars -> "No starred repositories"; ProfileLibrarySection.Favourites -> "No favourites yet"; ProfileLibrarySection.RecentlyViewed -> "No recently viewed repositories" }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        Text(if (filtered) "Try another repository name, owner, language, or description." else when (section) { ProfileLibrarySection.Stars -> "Repositories starred on GitHub will appear here."; ProfileLibrarySection.Favourites -> "Use the heart button in Stars or Recently viewed to pin repositories here."; ProfileLibrarySection.RecentlyViewed -> "Repositories you open in GitHub Rock will appear here." }, color = MaterialTheme.colorScheme.onSurfaceVariant)
    } }
}

internal fun GitHubRepositoryModel.profileLibraryKey(): String = fullName.trim().lowercase(Locale.ROOT)

private fun Throwable.libraryMessage(): String = when (this) {
    is retrofit2.HttpException -> when (code()) { 401 -> "GitHub authentication is required."; 403 -> "GitHub rate limit or access restriction reached."; 404 -> "Repository data was not found."; else -> "GitHub request failed (${code()})." }
    else -> message ?: "Unable to load repository library."
}
