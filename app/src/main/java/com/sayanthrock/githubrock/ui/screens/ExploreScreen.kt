package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
    installedAppsViewModel: RepositoryInstalledAppsViewModel = hiltViewModel(),
    onOpenInstallableApps: () -> Unit = {},
    onOpenCollections: () -> Unit = {},
    onOpenRepositoryByName: (String, String) -> Unit = { _, _ -> },
    onOpenRelease: (String, String, String) -> Unit = { _, _, _ -> },
    onOpenGitHubUrl: (String) -> Unit = {},
    onOpenAllSearch: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installedByRepo by installedAppsViewModel.installedByRepo.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.setActive(true)
                Lifecycle.Event.ON_STOP -> viewModel.setActive(false)
                else -> Unit
            }
        }
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            viewModel.setActive(true)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.setActive(false)
        }
    }
    var query by rememberSaveable { mutableStateOf(state.query) }
    var pendingQuery by remember { mutableStateOf<String?>(null) }
    var lastObservedStateQuery by remember { mutableStateOf(state.query) }
    var selectedCategory by remember { mutableStateOf(ExploreCategory.All) }
    var showActivitySheet by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var periodMenuOpen by remember { mutableStateOf(false) }
    var clearMenuOpen by remember { mutableStateOf(false) }
    var searchJob by remember { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val directTarget = remember(query) { parseGitHubLink(query) }
    fun openDirect(target: GitHubLinkTarget) {
        when (target) {
            is GitHubLinkTarget.Repository -> onOpenRepositoryByName(target.owner, target.repo)
            is GitHubLinkTarget.Release -> onOpenRelease(target.owner, target.repo, target.tag)
            is GitHubLinkTarget.IssueOrPull -> onOpenGitHubUrl(target.url)
            is GitHubLinkTarget.Profile -> onOpenProfile(target.login)
        }
    }
    LaunchedEffect(state.query) {
        if (state.query != lastObservedStateQuery) {
            lastObservedStateQuery = state.query
            if (pendingQuery == null && searchJob?.isActive != true && query != state.query) {
                query = state.query
            }
        }
    }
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

    val visibleRepositories = remember(state.repositories, selectedCategory, state.englishOnly) {
        state.repositories.filter { repository ->
            (!state.englishOnly || isLikelyEnglish(repository.name, repository.description)) &&
            (selectedCategory == ExploreCategory.All ||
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
                })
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    RockSearchBar(
                        query = query,
                        onQueryChange = {
                            query = it
                            pendingQuery = it
                            searchJob?.cancel()
                            if (parseGitHubLink(it) == null) {
                                searchJob = scope.launch {
                                    delay(350)
                                    pendingQuery = null
                                    viewModel.search(it)
                                }
                            } else {
                                pendingQuery = null
                            }
                        },
                        placeholder = tr("Search or paste GitHub link / owner/repo"),
                        onSubmit = {
                            searchJob?.cancel()
                            pendingQuery = null
                            directTarget?.let(::openDirect) ?: viewModel.search(query)
                        },
                        onClear = {
                            query = ""
                            searchJob?.cancel()
                            pendingQuery = null
                            viewModel.search("")
                        }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = {
                            clipboard.getText()?.text?.trim()?.takeIf { it.isNotBlank() }?.let { pasted ->
                                query = pasted
                                pendingQuery = null
                                searchJob?.cancel()
                                if (parseGitHubLink(pasted) == null) viewModel.search(pasted)
                            }
                        }) { Text(tr("Paste link")) }
                        OutlinedButton(onClick = onOpenAllSearch) { Text(tr("All GitHub search")) }
                    }
                    directTarget?.let { target ->
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { openDirect(target) }) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(target.label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(tr("Tap to open directly"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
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
                // Trending filters: period, programming language, spoken
                // language, activity and clear-all with an active count.
                val activeCount = exploreActiveFilterCount(
                    period = state.period,
                    language = state.language,
                    englishOnly = state.englishOnly,
                    hideArchived = state.hideArchived,
                    hideForks = state.hideForks,
                    categorySelected = selectedCategory != ExploreCategory.All,
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        Box {
                            RockFilterPill(
                                selected = activeCount > 0,
                                label = if (activeCount > 0) "Filters · $activeCount" else "Filters",
                                onClick = { clearMenuOpen = true },
                            )
                            DropdownMenu(expanded = clearMenuOpen, onDismissRequest = { clearMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text(tr("Clear all filters")) },
                                    onClick = {
                                        clearMenuOpen = false
                                        selectedCategory = ExploreCategory.All
                                        viewModel.clearAllFilters()
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text(tr("Filter Activity")) },
                                    onClick = { clearMenuOpen = false; showActivitySheet = true },
                                )
                            }
                        }
                    }
                    item {
                        Box {
                            RockFilterPill(
                                selected = state.mode == ExploreViewModel.ExploreMode.Trending,
                                label = state.period.label + " ▾",
                                onClick = { periodMenuOpen = true },
                            )
                            DropdownMenu(expanded = periodMenuOpen, onDismissRequest = { periodMenuOpen = false }) {
                                TrendingPeriod.entries.forEach { period ->
                                    DropdownMenuItem(
                                        text = { Text(period.label) },
                                        trailingIcon = {
                                            if (period == state.period) {
                                                Icon(RockIcon.Check.vector(), contentDescription = null)
                                            }
                                        },
                                        onClick = { periodMenuOpen = false; viewModel.setPeriod(period) },
                                    )
                                }
                            }
                        }
                    }
                    item {
                        RockFilterPill(
                            selected = state.language != null,
                            label = (state.language ?: "Language") + " ▾",
                            onClick = { showLanguageSheet = true },
                        )
                    }
                    item {
                        RockFilterPill(
                            selected = state.englishOnly,
                            label = if (state.englishOnly) "English ▾" else "Any language ▾",
                            onClick = { viewModel.setEnglishOnly(!state.englishOnly) },
                        )
                    }
                    item {
                        RockFilterPill(
                            selected = false,
                            label = tr("Filter Activity"),
                            onClick = { showActivitySheet = true },
                        )
                    }
                }
            }

            if (state.englishOnly) {
                item {
                    Text(
                        tr("English filter is best effort: GitHub search has no spoken-language option, so repositories with mostly English descriptions are shown."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (state.visibleActivity.isNotEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(tr("Activity"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            state.visibleActivity.take(5).forEach { event ->
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        activityIcon(event.type).vector(),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            "${event.actor.login} ${activityVerb(event.type)} ${event.repo.name}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            relativeRepositoryTime(event.createdAt),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            state.starMessage?.let { message ->
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = viewModel::clearStarMessage) {
                        Text(message, style = MaterialTheme.typography.bodyMedium)
                    }
                }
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
                            viewModel.clearAllFilters()
                            viewModel.search("")
                        }
                    )
                }
            }

            items(visibleRepositories, key = { it.id }) { repository ->
                ExploreRepositoryCard(
                    repository = repository,
                    period = state.period,
                    starred = repository.id in state.starredIds,
                    starring = repository.id in state.starringIds,
                    contributorCount = state.contributorCounts[repository.id],
                    installedStatus = normalizeRepoFullName(repository.fullName)?.let(installedByRepo::get),
                    onOpenRepo = onOpenRepo,
                    onOpenProfile = onOpenProfile,
                    onToggleStar = { viewModel.toggleStar(repository) },
                )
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
    if (showActivitySheet) {
        var draft by remember(state.activityFilters) { mutableStateOf(state.activityFilters) }
        ModalBottomSheet(onDismissRequest = { showActivitySheet = false }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(tr("Filter Activity"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        viewModel.saveActivityFilters(draft)
                        showActivitySheet = false
                    }) { Text(tr("SAVE"), fontWeight = FontWeight.Bold) }
                }
                ActivityFilter.entries.forEach { filter ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { draft = if (filter in draft) draft - filter else draft + filter }
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Checkbox(
                            checked = filter in draft,
                            onCheckedChange = { checked ->
                                draft = if (checked) draft + filter else draft - filter
                            },
                        )
                        Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                            Icon(
                                activityFilterIcon(filter).vector(),
                                contentDescription = null,
                                modifier = Modifier.padding(8.dp).size(20.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Text(filter.label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                Text(
                    tr("Activity comes from people you follow on GitHub. Sign in to see it."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showLanguageSheet) {
        var languageQuery by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showLanguageSheet = false }) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        RockIcon.Close.vector(),
                        contentDescription = tr("Close"),
                        modifier = Modifier.clickable { showLanguageSheet = false }.padding(4.dp),
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(tr("Filter by language"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                OutlinedTextField(
                    value = languageQuery,
                    onValueChange = { languageQuery = it },
                    placeholder = { Text(tr("Search languages")) },
                    leadingIcon = { Icon(RockIcon.Search.vector(), contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                LazyColumn(Modifier.fillMaxWidth().height(420.dp)) {
                    item {
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { viewModel.setLanguage(null); showLanguageSheet = false }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(MaterialTheme.colorScheme.outline))
                            Text(tr("All languages"), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            if (state.language == null) Icon(RockIcon.Check.vector(), contentDescription = null)
                        }
                    }
                    items(ExploreLanguages.filter {
                        languageQuery.isBlank() || it.name.contains(languageQuery, ignoreCase = true)
                    }) { language ->
                        Row(
                            Modifier.fillMaxWidth()
                                .clickable { viewModel.setLanguage(language.name); showLanguageSheet = false }
                                .padding(vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            Box(Modifier.size(12.dp).clip(CircleShape).background(Color(language.colorHex)))
                            Text(language.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                            if (state.language == language.name) Icon(RockIcon.Check.vector(), contentDescription = null)
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ExploreRepositoryCard(
    repository: GitHubRepositoryModel,
    period: TrendingPeriod,
    starred: Boolean,
    starring: Boolean,
    contributorCount: Int?,
    installedStatus: InstalledRepoAppStatus? = null,
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    onOpenProfile: (String) -> Unit,
    onToggleStar: () -> Unit,
) {
    val showImages = LocalRemoteImagesEnabled.current
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenRepo(repository) }) {
        Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
            if (showImages && !repository.previewImageUrl.isNullOrBlank()) {
                AsyncImage(
                    model = repository.previewImageUrl,
                    contentDescription = "${repository.fullName} banner",
                    modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(18.dp)),
                    contentScale = ContentScale.Crop,
                )
            }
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

            if (repository.topics.isNotEmpty() || installedStatus != null) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalArrangement = Arrangement.spacedBy(7.dp),
                ) {
                    installedStatus?.let { installed ->
                        val ver = installed.versionName?.let { " · v$it" }.orEmpty()
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                if (installed.installed) "Installed$ver" else "Not installed",
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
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
                ExploreMetric(RockIcon.Star.vector(), formatCompact(repository.stars) + " stars")
                repository.language?.takeIf(String::isNotBlank)?.let { language ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        exploreLanguageColor(language)?.let { hex ->
                            Box(Modifier.size(10.dp).clip(CircleShape).background(Color(hex)))
                        }
                        Text(language, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    }
                }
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
            if (contributorCount != null) {
                Row(
                    Modifier.clickable { onOpenRepo(repository) },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(RockIcon.Person.vector(), contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        if (contributorCount >= 100) "100+ contributors" else "$contributorCount contributors",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Icon(RockIcon.ChevronRight.vector(), contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(
                "Trending ${period.starsLabel} · total stars shown",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onToggleStar,
                enabled = !starring,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                Icon(RockIcon.Star.vector(selected = starred), contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        starring -> tr("Working…")
                        starred -> tr("STARRED")
                        else -> tr("STAR")
                    },
                    fontWeight = FontWeight.Bold,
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

private fun activityFilterIcon(filter: ActivityFilter): RockIcon = when (filter) {
    ActivityFilter.Announcements -> RockIcon.Announcement
    ActivityFilter.Releases -> RockIcon.Tag
    ActivityFilter.Stars -> RockIcon.Star
    ActivityFilter.Repositories -> RockIcon.Repositories
    ActivityFilter.Follows -> RockIcon.PersonAdd
    ActivityFilter.Recommendations -> RockIcon.AutoAwesome
}

private fun activityIcon(eventType: String): RockIcon = when (eventType) {
    "ReleaseEvent" -> RockIcon.Tag
    "WatchEvent" -> RockIcon.Star
    "FollowEvent" -> RockIcon.PersonAdd
    "PublicEvent", "MemberEvent", "SponsorshipEvent" -> RockIcon.Announcement
    else -> RockIcon.Repositories
}

private fun activityVerb(eventType: String): String = when (eventType) {
    "ReleaseEvent" -> "released"
    "WatchEvent" -> "starred"
    "ForkEvent" -> "forked"
    "CreateEvent" -> "created"
    "PublicEvent" -> "made public"
    "MemberEvent" -> "added a member to"
    "FollowEvent" -> "followed"
    else -> "updated"
}
