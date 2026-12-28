package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.RepositorySearchOptions
import com.sayanthrock.githubrock.core.model.RepositorySort
import com.sayanthrock.githubrock.data.feed.BookmarkStore
import com.sayanthrock.githubrock.data.feed.FeedRepository
import com.sayanthrock.githubrock.data.feed.SmartFeedItem
import com.sayanthrock.githubrock.data.feed.SmartFeedSignals
import com.sayanthrock.githubrock.data.feed.deriveSmartFeedInterests
import com.sayanthrock.githubrock.data.feed.rankSmartFeed
import com.sayanthrock.githubrock.data.feed.smartFeedQueries
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * "For you" — GitHub Rock's own smart feed.
 *
 * Built only from signals already on this phone (bookmarks, favourites,
 * tracked apps, repository search history). Candidate repositories come
 * from at most four bounded GitHub search queries, ranking is local, and
 * every card says why it is shown. When there are no signals yet the
 * screen says so honestly instead of dressing trending up as personal.
 */
@HiltViewModel
class SmartFeedViewModel @Inject constructor(
    @ApplicationContext context: Context,
    private val repository: GitHubRepository,
    private val preferences: AppPreferences,
    private val bookmarkStore: BookmarkStore,
    private val trackedApps: TrackedAppDao,
) : ViewModel() {

    data class State(
        val items: List<SmartFeedItem> = emptyList(),
        val loading: Boolean = false,
        val refreshing: Boolean = false,
        val error: String? = null,
        val hasSignals: Boolean = false,
        val personalisationOn: Boolean = true,
        val savedCount: Int = 0,
        val searchCount: Int = 0,
        val topTopics: List<String> = emptyList(),
        val bookmarks: Set<String> = emptySet(),
        val starredIds: Set<Long> = emptySet(),
        val starringIds: Set<Long> = emptySet(),
        val message: String? = null,
    )

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(
        State(
            personalisationOn = prefs.getBoolean(KEY_PERSONALISATION, true),
            bookmarks = bookmarkStore.all(),
        )
    )
    val state: StateFlow<State> = _state.asStateFlow()
    private var loadedAtMillis = 0L

    init { load() }

    fun load(refresh: Boolean = false) {
        val current = _state.value
        if (!current.personalisationOn) return
        if (!refresh && current.items.isNotEmpty() &&
            System.currentTimeMillis() - loadedAtMillis < CACHE_MILLIS
        ) return
        viewModelScope.launch {
            _state.update { it.copy(loading = !refresh, refreshing = refresh, error = null) }
            try {
                val favourites = preferences.favoriteRepositories.first()
                val history = preferences.repositorySearchHistory.first()
                val hidden = preferences.hiddenRepositories.first()
                val tracked = trackedApps.observeAll().first()
                    .map { "${it.owner}/${it.repository}" }.toSet()
                val saved = (favourites + bookmarkStore.all() + tracked)
                    .map { it.trim() }.filter { it.count { c -> c == '/' } == 1 }.toSet()
                val signals = SmartFeedSignals(
                    savedFullNames = saved,
                    searchTerms = history,
                )
                if (!signals.hasSignals) {
                    _state.update {
                        it.copy(
                            items = emptyList(), loading = false, refreshing = false,
                            hasSignals = false, savedCount = 0, searchCount = 0,
                            topTopics = emptyList(),
                        )
                    }
                    return@launch
                }

                // Bounded seed lookups: details for at most six saved repos
                // give topics/languages; owners come from the names alone.
                val seedDetails = coroutineScope {
                    saved.take(MAX_SEED_LOOKUPS).map { fullName ->
                        async {
                            val owner = fullName.substringBefore('/')
                            val name = fullName.substringAfter('/')
                            runCatching { repository.repository(owner, name) }.getOrNull()
                        }
                    }.awaitAll().filterNotNull()
                }
                val interests = deriveSmartFeedInterests(
                    signals.copy(savedRepositories = seedDetails)
                )
                val queries = smartFeedQueries(interests)
                if (queries.isEmpty()) {
                    _state.update {
                        it.copy(
                            items = emptyList(), loading = false, refreshing = false,
                            hasSignals = true, savedCount = saved.size,
                            searchCount = history.size,
                            error = "Your saved repositories could not be read just now. " +
                                "Check your connection and try again.",
                        )
                    }
                    return@launch
                }

                val candidates = mutableListOf<GitHubRepositoryModel>()
                var failures = 0
                var lastFailure: Throwable? = null
                // Sequential on purpose: four small searches, friendly to
                // the GitHub search rate limit for guests and signed-in alike.
                for (query in queries) {
                    try {
                        val page = repository.publicRepositoriesPage(
                            RepositorySearchOptions(
                                query = query.query,
                                sort = RepositorySort.Stars,
                                hideArchived = true,
                                page = 1,
                                perPage = CANDIDATES_PER_QUERY,
                            )
                        )
                        candidates += page.repositories
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (error: Throwable) {
                        failures++
                        lastFailure = error
                    }
                }

                val items = rankSmartFeed(
                    candidates = candidates,
                    interests = interests,
                    excludedFullNames = saved + hidden,
                )
                loadedAtMillis = System.currentTimeMillis()
                _state.update {
                    it.copy(
                        items = items, loading = false, refreshing = false,
                        hasSignals = true, savedCount = saved.size,
                        searchCount = history.size,
                        topTopics = interests.topics.entries
                            .sortedByDescending { entry -> entry.value }
                            .take(4).map { entry -> entry.key },
                        bookmarks = bookmarkStore.all(),
                        error = when {
                            failures == queries.size -> smartFeedMessage(lastFailure)
                            failures > 0 ->
                                "Some results could not load. Showing what arrived — pull to retry."
                            else -> null
                        },
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        loading = false, refreshing = false,
                        error = smartFeedMessage(error),
                    )
                }
            }
        }
    }

    /** Real star/unstar, same behaviour as Explore; guest failure is said plainly. */
    fun toggleStar(repo: GitHubRepositoryModel) {
        if (repo.id in _state.value.starringIds) return
        val currentlyStarred = repo.id in _state.value.starredIds
        _state.update { it.copy(starringIds = it.starringIds + repo.id, message = null) }
        viewModelScope.launch {
            val known = if (currentlyStarred) true
                else repository.isRepositoryStarred(repo.owner.login, repo.name)
            val target = !(known ?: false)
            val ok = repository.setRepositoryStarred(repo.owner.login, repo.name, target)
            _state.update { state ->
                state.copy(
                    starringIds = state.starringIds - repo.id,
                    starredIds = when {
                        ok && target -> state.starredIds + repo.id
                        ok -> state.starredIds - repo.id
                        else -> state.starredIds
                    },
                    message = when {
                        ok && target -> "Starred ${repo.fullName}"
                        ok -> "Unstarred ${repo.fullName}"
                        else -> "Could not star — sign in to GitHub and check your connection."
                    },
                )
            }
        }
    }

    fun toggleBookmark(fullName: String) {
        val added = bookmarkStore.toggle(fullName)
        _state.update {
            it.copy(
                bookmarks = bookmarkStore.all(),
                message = if (added) {
                    "Bookmarked $fullName. It will shape this feed and leave the list on refresh."
                } else {
                    "Removed bookmark for $fullName."
                },
            )
        }
    }

    /** Clears the search-history signal only; saved/tracked repos stay untouched. */
    fun clearSearchHistory() {
        viewModelScope.launch {
            preferences.clearRepositorySearchHistory()
            _state.update { it.copy(message = "Search history cleared.", searchCount = 0) }
            loadedAtMillis = 0L
            load(refresh = true)
        }
    }

    /** Feed-level reset: stop using every on-device signal until turned back on. */
    fun setPersonalisation(on: Boolean) {
        prefs.edit().putBoolean(KEY_PERSONALISATION, on).apply()
        loadedAtMillis = 0L
        _state.update {
            it.copy(
                personalisationOn = on,
                items = if (on) it.items else emptyList(),
                error = null,
                message = if (on) null else "Personalisation is off. No signals are used.",
            )
        }
        if (on) load(refresh = true)
    }

    fun clearMessage() = _state.update { it.copy(message = null) }

    private companion object {
        const val PREFS_NAME = "smart_feed"
        const val KEY_PERSONALISATION = "personalisation_on"
        const val MAX_SEED_LOOKUPS = 6
        const val CANDIDATES_PER_QUERY = 20
        const val CACHE_MILLIS = 15 * 60 * 1000L
    }
}

private fun smartFeedMessage(error: Throwable?): String = when {
    error is retrofit2.HttpException && error.code() in setOf(403, 429) ->
        "GitHub API rate limit reached. Wait a little, then try again. " +
            "Signing in gives a higher limit."
    error is retrofit2.HttpException && error.code() in 500..599 ->
        "GitHub is temporarily unavailable. Please try again."
    error is java.io.IOException ->
        "Network unavailable. Check your connection and try again."
    else -> error?.message ?: "Could not build your feed. Please try again."
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SmartFeedScreen(
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    onTrack: (FeedRepository) -> Unit,
    onBack: () -> Unit,
    viewModel: SmartFeedViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = { viewModel.load(refresh = true) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = StandardScreenPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onBack) { Text("Back") }
                    Text(
                        "For you",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "Built on this phone from repositories you saved, tracked " +
                            "and searched for. Nothing about your interests is uploaded.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (state.personalisationOn && state.hasSignals) {
                        val basedOn = buildList {
                            if (state.savedCount > 0) add("${state.savedCount} saved/tracked")
                            if (state.searchCount > 0) add("${state.searchCount} searches")
                            if (state.topTopics.isNotEmpty()) {
                                add("topics: ${state.topTopics.joinToString(", ")}")
                            }
                        }
                        if (basedOn.isNotEmpty()) {
                            Text(
                                "Based on " + basedOn.joinToString(" · "),
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelMedium,
                            )
                        }
                    }
                }
            }

            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        Modifier.padding(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text("Your signals, your control", fontWeight = FontWeight.Bold)
                        Text(
                            if (state.personalisationOn) {
                                "Bookmarks, favourites, tracked apps and search history " +
                                    "on this phone shape this feed."
                            } else {
                                "Personalisation is off, so no saved or searched " +
                                    "repositories are used."
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (state.personalisationOn && state.searchCount > 0) {
                                TextButton(onClick = viewModel::clearSearchHistory) {
                                    Text("Clear search history")
                                }
                            }
                            TextButton(
                                onClick = {
                                    viewModel.setPersonalisation(!state.personalisationOn)
                                }
                            ) {
                                Text(
                                    if (state.personalisationOn) {
                                        "Turn off personalisation"
                                    } else {
                                        "Turn on personalisation"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            state.message?.let { message ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = viewModel::clearMessage) {
                        Text(message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (state.loading) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator()
                        Text("Building your feed from this phone's signals…")
                    }
                }
            }

            state.error?.let { error ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(error)
                            TextButton(onClick = { viewModel.load(refresh = true) }) {
                                Text("Try again")
                            }
                        }
                    }
                }
            }

            if (!state.loading && state.personalisationOn && !state.hasSignals &&
                state.error == null
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("Nothing to personalise yet", fontWeight = FontWeight.Bold)
                            Text(
                                "Bookmark or favourite a repository, track an app, or " +
                                    "search for repositories — then this feed will suggest " +
                                    "related projects and say why. Until then, Explore " +
                                    "trending is not personal, so it is not shown here as if it were.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = onBack) { Text("Back to Explore") }
                        }
                    }
                }
            }

            if (!state.loading && state.personalisationOn && state.hasSignals &&
                state.items.isEmpty() && state.error == null
            ) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            Modifier.padding(4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("No new matches right now", fontWeight = FontWeight.Bold)
                            Text(
                                "Everything that matched is already saved or tracked. " +
                                    "Save or search for something new, then pull to refresh.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            TextButton(onClick = { viewModel.load(refresh = true) }) {
                                Text("Try again")
                            }
                        }
                    }
                }
            }

            items(state.items, key = { it.repository.fullName.lowercase() }) { item ->
                SmartFeedCard(
                    item = item,
                    bookmarked = item.repository.fullName.lowercase() in state.bookmarks,
                    starred = item.repository.id in state.starredIds,
                    starring = item.repository.id in state.starringIds,
                    onOpen = { onOpenRepo(item.repository) },
                    onToggleStar = { viewModel.toggleStar(item.repository) },
                    onBookmark = { viewModel.toggleBookmark(item.repository.fullName) },
                    onTrack = { onTrack(item.repository.toFeedRepository()) },
                )
            }

            if (state.items.isNotEmpty()) {
                item {
                    Text(
                        "Already saved and tracked repositories are left out. " +
                            "Pull to refresh after saving or searching for more.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun SmartFeedCard(
    item: SmartFeedItem,
    bookmarked: Boolean,
    starred: Boolean,
    starring: Boolean,
    onOpen: () -> Unit,
    onToggleStar: () -> Unit,
    onBookmark: () -> Unit,
    onTrack: () -> Unit,
) {
    val repo = item.repository
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(repo.fullName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            repo.description?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            item.reasons.forEach { reason ->
                Text(
                    reason,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelMedium,
                )
            }
            val meta = buildList {
                add("★ ${repo.stars}")
                add("Forks ${repo.forks}")
                repo.language?.takeIf { it.isNotBlank() }?.let { add(it) }
                repo.updatedAt.take(10).takeIf { it.isNotBlank() }?.let { add("Updated $it") }
                if (repo.topics.isNotEmpty()) add(repo.topics.take(4).joinToString(", "))
            }
            Text(
                meta.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onToggleStar, enabled = !starring) {
                    Text(if (starred) "Starred" else "Star")
                }
                TextButton(onClick = onBookmark) {
                    Text(if (bookmarked) "Bookmarked" else "Bookmark")
                }
                TextButton(onClick = onTrack) { Text("Track") }
            }
        }
    }
}

/** Minimal feed entry for the existing Track action; no asset is invented. */
private fun GitHubRepositoryModel.toFeedRepository(): FeedRepository = FeedRepository(
    id = id,
    name = name,
    fullName = fullName,
    owner = Owner(owner.login, owner.avatarUrl),
    description = description,
    htmlUrl = htmlUrl.ifBlank { "https://github.com/$fullName" },
    language = language,
    stars = stars,
    forks = forks,
    updatedAt = updatedAt,
    topics = topics,
)
