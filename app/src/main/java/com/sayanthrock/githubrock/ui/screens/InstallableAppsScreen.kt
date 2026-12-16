package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.data.feed.AppPlatform
import com.sayanthrock.githubrock.data.feed.BookmarkStore
import com.sayanthrock.githubrock.data.feed.FeedAsset
import com.sayanthrock.githubrock.data.feed.FeedDataRepository
import com.sayanthrock.githubrock.data.feed.FeedSource
import com.sayanthrock.githubrock.data.feed.InstallableFilter
import com.sayanthrock.githubrock.data.feed.filterFeed
import com.sayanthrock.githubrock.data.feed.paginateFeed
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject
import com.sayanthrock.githubrock.data.feed.FeedRepository as FeedRepoEntry

@HiltViewModel
class InstallableAppsViewModel @Inject constructor(
    private val feedRepository: FeedDataRepository,
    private val bookmarkStore: BookmarkStore,
) : ViewModel() {
    data class State(
        val all: List<FeedRepoEntry> = emptyList(),
        val visible: List<FeedRepoEntry> = emptyList(),
        val filter: InstallableFilter = InstallableFilter.InstallableOnly,
        val query: String = "",
        val page: Int = 1,
        val endReached: Boolean = true,
        val loading: Boolean = false,
        val refreshing: Boolean = false,
        val source: FeedSource? = null,
        val lastUpdated: String? = null,
        val error: String? = null,
        val bookmarks: Set<String> = emptySet(),
    )

    private val _state = MutableStateFlow(State(bookmarks = bookmarkStore.all()))
    val state: StateFlow<State> = _state.asStateFlow()

    init { load() }

    fun load(refresh: Boolean = false) {
        viewModelScope.launch {
            _state.update { it.copy(loading = !refresh, refreshing = refresh, error = null) }
            val result = feedRepository.installableFeed()
            _state.update { current ->
                val next = current.copy(
                    all = result.repositories, loading = false, refreshing = false,
                    source = result.source, lastUpdated = result.lastUpdated,
                    error = result.error, page = 1,
                )
                next.withVisible()
            }
        }
    }

    fun setFilter(filter: InstallableFilter) =
        _state.update { it.copy(filter = filter, page = 1).withVisible() }

    fun search(query: String) = _state.update { it.copy(query = query, page = 1).withVisible() }

    fun loadMore() = _state.update {
        if (it.endReached) it else it.copy(page = it.page + 1).withVisible()
    }

    fun toggleBookmark(fullName: String) {
        bookmarkStore.toggle(fullName)
        _state.update { it.copy(bookmarks = bookmarkStore.all()) }
    }

    private fun State.withVisible(): State {
        val filtered = filterFeed(all, filter, query)
        val pageResult = paginateFeed(filtered, page, PAGE_SIZE)
        return copy(visible = pageResult.items, endReached = pageResult.endReached)
    }

    private companion object { const val PAGE_SIZE = 20 }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstallableAppsScreen(
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    onDownload: (FeedRepoEntry, FeedAsset) -> Unit,
    onTrack: (FeedRepoEntry) -> Unit,
    onBack: () -> Unit,
    viewModel: InstallableAppsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            info.totalItemsCount > 0 &&
                (info.visibleItemsInfo.lastOrNull()?.index ?: 0) >= info.totalItemsCount - 4
        }
    }
    LaunchedEffect(nearEnd) { if (nearEnd) viewModel.loadMore() }

    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = { viewModel.load(refresh = true) }) {
        LazyColumn(
            state = listState, modifier = Modifier.fillMaxSize(),
            contentPadding = StandardScreenPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onBack) { Text("Back") }
                    Text("Installable Apps", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(
                        feedSourceLabel(state.source, state.lastUpdated),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = state.query, onValueChange = viewModel::search,
                    modifier = Modifier.fillMaxWidth(), singleLine = true,
                    placeholder = { Text("Search installable apps…") },
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(InstallableFilter.entries) { filter ->
                        FilterChip(
                            selected = state.filter == filter,
                            onClick = { viewModel.setFilter(filter) },
                            label = { Text(filter.label) },
                        )
                    }
                }
            }
            if (state.loading) item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator()
                    Text("Loading verified installable apps…")
                }
            }
            state.error?.let { error ->
                item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (state.visible.isEmpty()) error
                                else "Showing saved data. Refresh failed: $error",
                            )
                            TextButton(onClick = { viewModel.load(refresh = true) }) { Text("Try again") }
                        }
                    }
                }
            }
            if (!state.loading && state.visible.isEmpty() && state.error == null) item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No installable apps found", fontWeight = FontWeight.Bold)
                        Text(
                            "No verified release assets match this filter yet. " +
                                "Try All Platforms or check back after the feed refreshes.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(state.visible, key = { it.fullName.lowercase() }) { repo ->
                FeedRepositoryCard(
                    repo = repo,
                    bookmarked = repo.fullName.lowercase() in state.bookmarks,
                    onOpen = { onOpenRepo(repo.toRepositoryModel()) },
                    onDownload = onDownload,
                    onTrack = { onTrack(repo) },
                    onBookmark = { viewModel.toggleBookmark(repo.fullName) },
                )
            }
            if (state.endReached && state.visible.isNotEmpty()) item {
                Text("You have seen everything for now.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@Composable
internal fun FeedRepositoryCard(
    repo: FeedRepoEntry,
    bookmarked: Boolean,
    onOpen: () -> Unit,
    onDownload: (FeedRepoEntry, FeedAsset) -> Unit,
    onTrack: () -> Unit,
    onBookmark: () -> Unit,
    note: String? = null,
) {
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen) {
        Column(Modifier.padding(4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(repo.fullName, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            repo.description?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            note?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            val meta = buildList {
                add("★ ${repo.stars}")
                repo.latestRelease?.tagName?.takeIf { it.isNotBlank() }?.let { add(it) }
                repo.latestRelease?.publishedAt?.take(10)?.let { add("Updated $it") }
                repo.packageName?.let { add(it) }
                repo.minAndroidVersion?.let { add("Android $it+") }
            }
            Text(meta.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (repo.assetPlatforms.isEmpty()) {
                Text(
                    "No verified installable release asset yet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Text(
                    repo.assetPlatforms.joinToString(" · ") { it.label },
                    style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // Download is offered per real asset; Android label only for a real APK.
                repo.androidApk?.let { apk ->
                    TextButton(onClick = { onDownload(repo, apk) }) { Text("Download APK") }
                }
                repo.assetPlatforms.filter { it != AppPlatform.Android }.forEach { platform ->
                    repo.assetsFor(platform).firstOrNull()?.let { asset ->
                        TextButton(onClick = { onDownload(repo, asset) }) { Text("Download ${platform.label}") }
                    }
                }
                TextButton(onClick = onTrack) { Text("Track") }
                TextButton(onClick = onBookmark) { Text(if (bookmarked) "Bookmarked" else "Bookmark") }
            }
        }
    }
}

internal fun feedSourceLabel(source: FeedSource?, lastUpdated: String?): String = when (source) {
    FeedSource.BackendApi -> "Live from GitHub Rock backend"
    FeedSource.CachedDataFeed -> "Verified curated feed"
    FeedSource.BundledFeed -> "Curated collections (bundled snapshot)"
    FeedSource.OfflineCache -> "Offline — showing last saved feed"
    FeedSource.Unavailable -> "Feed unavailable"
    null -> "Verified release assets only"
} + (lastUpdated?.let { " · Updated ${it.take(10)}" } ?: "")
