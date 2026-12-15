package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockFilterPill
import com.sayanthrock.githubrock.ui.components.RockScreenHeroHeader
import com.sayanthrock.githubrock.ui.components.RockSearchBar
import com.sayanthrock.githubrock.ui.components.RockSegmentedBar
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.LocalRemoteImagesEnabled
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

private enum class ExploreCategory(val title: String, val keywords: Set<String>) {
    All("All", emptySet()),
    AI("AI", setOf("ai", "artificial intelligence", "machine learning", "llm", "gpt", "neural")),
    Privacy("Privacy", setOf("privacy", "encryption", "encrypted", "vpn", "password", "security")),
    Networking("Networking", setOf("network", "server", "ssh", "proxy", "http", "socket")),
    Media("Media", setOf("photo", "image", "video", "camera", "audio", "music")),
    Developer("Developer", setOf("developer", "github", "git", "android", "kotlin", "compose", "sdk", "build")),
    Utilities("Utilities", setOf("utility", "tool", "manager", "battery", "screen", "qr")),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExploreScreen(
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    onOpenProfile: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: ExploreViewModel = hiltViewModel(),
    onOpenInstallableApps: () -> Unit = {},
    onOpenCollections: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by remember(state.query) { mutableStateOf(state.query) }
    var selectedCategory by remember { mutableStateOf(ExploreCategory.All) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val nearEnd by remember {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 8
        }
    }
    // Re-check after every page so category-filtered lists keep filling
    // automatically instead of stopping after a single extra page.
    LaunchedEffect(nearEnd, state.repositories.size, state.loadingMore, state.endReached) {
        if (nearEnd && !state.loadingMore && !state.endReached) viewModel.loadMore()
    }

    val visibleRepositories = remember(state.repositories, selectedCategory) {
        state.repositories.filter { repository ->
            selectedCategory == ExploreCategory.All ||
                buildString {
                    append(repository.name)
                    append(' ')
                    append(repository.description.orEmpty())
                    append(' ')
                    append(repository.language.orEmpty())
                    append(' ')
                    append(repository.topics.joinToString(" "))
                }.lowercase(Locale.ROOT).let { searchable ->
                    selectedCategory.keywords.any { keyword ->
                        if (keyword.length <= 2) searchable.split(" ").any { it == keyword }
                        else searchable.contains(keyword)
                    }
                }
        }
    }

    PullToRefreshBox(
        isRefreshing = state.refreshing,
        onRefresh = viewModel::refresh,
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = StandardScreenPadding,
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                RockScreenHeroHeader(
                    title = tr("Explore"),
                    eyebrow = tr("DISCOVER"),
                    subtitle = tr("Discover projects from the GitHub community"),
                    onBack = onBack
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenInstallableApps) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr("Installable Apps"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(tr("Apps with verified release assets only"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenCollections) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(tr("Curated Collections"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(tr("Hand-picked app collections"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            item {
                RockSearchBar(
                    query = query,
                    onQueryChange = {
                        query = it
                        searchJob?.cancel()
                        searchJob = scope.launch {
                            delay(350)
                            viewModel.search(it)
                        }
                    },
                    placeholder = tr("Search repositories, topics…"),
                    onSubmit = {
                        searchJob?.cancel()
                        viewModel.search(query)
                    },
                    onClear = {
                        query = ""
                        searchJob?.cancel()
                        viewModel.search("")
                    }
                )
            }

            item {
                RockSegmentedBar(
                    options = ExploreViewModel.ExploreMode.entries,
                    selected = state.mode,
                    labelFor = { mode ->
                        when (mode) {
                            ExploreViewModel.ExploreMode.Trending -> tr("Trending")
                            ExploreViewModel.ExploreMode.Popular -> tr("Popular")
                            ExploreViewModel.ExploreMode.New -> tr("New")
                        }
                    },
                    onSelect = { mode -> viewModel.load(mode, query) }
                )
            }

            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    items(ExploreCategory.entries) { category ->
                        RockFilterPill(
                            selected = selectedCategory == category,
                            label = category.title,
                            onClick = { selectedCategory = category }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when (state.mode) {
                                ExploreViewModel.ExploreMode.Trending -> "Trending projects"
                                ExploreViewModel.ExploreMode.Popular -> "Popular projects"
                                ExploreViewModel.ExploreMode.New -> "Recently created"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            "${visibleRepositories.size} repositories" +
                                (state.lastUpdated?.let { " · Updated $it" } ?: ""),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium.tabular,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { viewModel.load(state.mode, query) }) {
                        Text(tr("Refresh"))
                    }
                }
            }

            item {
                // Clean results (AppMarket-style result purification): archived
                // and fork noise can be hidden with real search qualifiers.
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        Text(
                            tr("Clean results"),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(end = 4.dp)
                        )
                    }
                    item {
                        RockFilterPill(
                            selected = state.hideArchived,
                            label = tr("Hide archived"),
                            onClick = { viewModel.setCleanResults(hideArchived = !state.hideArchived) },
                        )
                    }
                    item {
                        RockFilterPill(
                            selected = state.hideForks,
                            label = tr("Hide forks"),
                            onClick = { viewModel.setCleanResults(hideForks = !state.hideForks) },
                        )
                    }
                }
            }
            if (state.loading) {
                item {
                    GlassCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            AppLoadingIndicator(Modifier.width(56.dp), compact = true)
                            Text(tr("Finding repositories…"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }

            state.error?.let { message ->
                item {
                    GlassCard {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(RockIcon.Error.vector(), contentDescription = null)
                            Text(message)
                            TextButton(onClick = { viewModel.clearError(); viewModel.load() }) { Text(tr("Try again")) }
                        }
                    }
                }
            }

            if (!state.loading && visibleRepositories.isEmpty() && state.error == null) {
                item {
                    RockEmptyStateCard(
                        icon = RockIcon.Explore.vector(),
                        title = tr("No repositories found"),
                        subtitle = tr("Try another category or search term."),
                        actionLabel = tr("Clear filters"),
                        onAction = {
                            searchJob?.cancel()
                            selectedCategory = ExploreCategory.All
                            query = ""
                            viewModel.search("")
                        }
                    )
                }
            }

            items(visibleRepositories, key = { it.id }) { repository ->
                ExploreRepositoryCard(repository, onOpenRepo, onOpenProfile)
            }
            if (state.loadingMore) {
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        AppLoadingIndicator(Modifier.width(56.dp), compact = true)
                        Spacer(Modifier.size(8.dp))
                        Text(tr("Loading more repositories…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else if (state.endReached && visibleRepositories.isNotEmpty()) {
                item {
                    Text(
                        tr("End of these results. GitHub search returns up to 1,000 repositories per search — try another search to explore more."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
            item { Spacer(Modifier.height(8.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExploreRepositoryCard(
    repository: GitHubRepositoryModel,
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    onOpenProfile: (String) -> Unit,
) {
    val showImages = LocalRemoteImagesEnabled.current
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenRepo(repository) }) {
        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(58.dp),
                    shape = MaterialTheme.shapes.extraLarge,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    if (showImages && repository.owner.avatarUrl.isNotBlank()) {
                        AsyncImage(
                            model = repository.owner.avatarUrl,
                            contentDescription = "${repository.owner.login} avatar",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        androidx.compose.foundation.layout.Box(contentAlignment = Alignment.Center) {
                            Text(
                                repository.name.take(2).uppercase(Locale.ROOT),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        repository.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "@${repository.owner.login}" + (repository.language?.takeIf(String::isNotBlank)?.let { "  •  $it" } ?: ""),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        tr("Public"),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }

            Text(
                repository.description?.takeIf(String::isNotBlank) ?: "No repository description provided.",
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyLarge,
            )

            if (repository.topics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    repository.topics.take(4).forEach { topic ->
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                topic,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ExploreMetric(RockIcon.Star.vector(), formatCompact(repository.stars))
                ExploreMetric(RockIcon.CallSplit.vector(), formatCompact(repository.forks))
                ExploreMetric(RockIcon.Schedule.vector(), relativeRepositoryTime(repository.updatedAt))
                Spacer(Modifier.weight(1f))
                TextButton(onClick = { onOpenProfile(repository.owner.login) }) {
                    Text(tr("Developer"))
                }
                Icon(
                    RockIcon.ChevronRight.vector(),
                    contentDescription = "Open ${repository.name}",
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ExploreMetric(icon: androidx.compose.ui.graphics.vector.ImageVector, value: String) {
    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))) {
        Row(Modifier.padding(horizontal = 9.dp, vertical = 5.dp), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

private fun formatCompact(value: Int): String = when {
    value >= 1_000_000 -> "%.1fM".format(value / 1_000_000.0)
    value >= 1_000 -> "%.1fk".format(value / 1_000.0)
    else -> value.toString()
}
