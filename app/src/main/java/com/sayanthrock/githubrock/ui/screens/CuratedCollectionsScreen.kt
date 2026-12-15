package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.sayanthrock.githubrock.data.feed.BookmarkStore
import com.sayanthrock.githubrock.data.feed.CollectionCategory
import com.sayanthrock.githubrock.data.feed.CollectionEntry
import com.sayanthrock.githubrock.data.feed.FeedAsset
import com.sayanthrock.githubrock.data.feed.FeedDataRepository
import com.sayanthrock.githubrock.data.feed.FeedSource
import com.sayanthrock.githubrock.data.feed.filterCollections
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
class CuratedCollectionsViewModel @Inject constructor(
    private val feedRepository: FeedDataRepository,
    private val bookmarkStore: BookmarkStore,
) : ViewModel() {
    data class State(
        val all: List<CollectionEntry> = emptyList(),
        val visible: List<CollectionEntry> = emptyList(),
        val category: CollectionCategory? = null,
        val query: String = "",
        val installableOnly: Boolean = false,
        val bookmarksOnly: Boolean = false,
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
            val result = feedRepository.collections()
            _state.update { current ->
                current.copy(
                    all = result.entries, loading = false, refreshing = false,
                    source = result.source, lastUpdated = result.lastUpdated, error = result.error,
                ).withVisible()
            }
        }
    }

    fun setCategory(category: CollectionCategory?) =
        _state.update { it.copy(category = category).withVisible() }
    fun search(query: String) = _state.update { it.copy(query = query).withVisible() }
    fun setInstallableOnly(value: Boolean) =
        _state.update { it.copy(installableOnly = value).withVisible() }
    fun setBookmarksOnly(value: Boolean) =
        _state.update { it.copy(bookmarksOnly = value).withVisible() }
    fun toggleBookmark(fullName: String) {
        bookmarkStore.toggle(fullName)
        _state.update { it.copy(bookmarks = bookmarkStore.all()).withVisible() }
    }

    private fun State.withVisible(): State = copy(
        visible = filterCollections(all, category, query, installableOnly)
            .filter { !bookmarksOnly || it.repository.fullName.lowercase() in bookmarks },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuratedCollectionsScreen(
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    onDownload: (FeedRepoEntry, FeedAsset) -> Unit,
    onTrack: (FeedRepoEntry) -> Unit,
    onBack: () -> Unit,
    viewModel: CuratedCollectionsViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    PullToRefreshBox(isRefreshing = state.refreshing, onRefresh = { viewModel.load(refresh = true) }) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(), contentPadding = StandardScreenPadding,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = onBack) { Text("Back") }
                    Text("Curated Collections", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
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
                    placeholder = { Text("Search collections…") },
                )
            }
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = state.category == null,
                            onClick = { viewModel.setCategory(null) },
                            label = { Text("All") },
                        )
                    }
                    items(CollectionCategory.entries) { category ->
                        FilterChip(
                            selected = state.category == category,
                            onClick = { viewModel.setCategory(category) },
                            label = { Text(category.title) },
                        )
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = state.installableOnly,
                        onClick = { viewModel.setInstallableOnly(!state.installableOnly) },
                        label = { Text("Android installable") },
                    )
                    FilterChip(
                        selected = state.bookmarksOnly,
                        onClick = { viewModel.setBookmarksOnly(!state.bookmarksOnly) },
                        label = { Text("Bookmarked") },
                    )
                }
            }
            if (state.loading) item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator()
                    Text("Loading curated collections…")
                }
            }
            state.error?.let { error ->
                item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                if (state.visible.isEmpty()) error
                                else "Showing saved collections. Refresh failed: $error",
                            )
                            TextButton(onClick = { viewModel.load(refresh = true) }) { Text("Try again") }
                        }
                    }
                }
            }
            if (!state.loading && state.visible.isEmpty() && state.error == null) item {
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("No collection entries yet", fontWeight = FontWeight.Bold)
                        Text(
                            "Collections are generated and validated by the backend-data pipeline. " +
                                "Nothing is shown until real entries are published.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            items(state.visible, key = { it.categoryId + ":" + it.repository.fullName.lowercase() }) { entry ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        entry.category?.title.orEmpty(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    FeedRepositoryCard(
                        repo = entry.repository,
                        bookmarked = entry.repository.fullName.lowercase() in state.bookmarks,
                        onOpen = { onOpenRepo(entry.repository.toRepositoryModel()) },
                        onDownload = onDownload,
                        onTrack = { onTrack(entry.repository) },
                        onBookmark = { viewModel.toggleBookmark(entry.repository.fullName) },
                        note = entry.note,
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}
