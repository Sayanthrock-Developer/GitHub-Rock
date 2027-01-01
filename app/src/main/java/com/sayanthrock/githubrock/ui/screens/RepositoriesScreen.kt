package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Devices
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.RepositoryPlatformFilter
import com.sayanthrock.githubrock.core.model.RepositorySearchOptions
import com.sayanthrock.githubrock.core.model.parseRepositoryFullName
import com.sayanthrock.githubrock.core.model.RepositorySort
import com.sayanthrock.githubrock.core.model.RepositorySourceFilter
import com.sayanthrock.githubrock.core.model.RepositoryTypeFilter
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.ui.components.GitHubAvatar
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockEyebrowLabel
import com.sayanthrock.githubrock.ui.components.RockSearchBar
import com.sayanthrock.githubrock.ui.components.RockSegmentedBar
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockHoldBookButton
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular
import dagger.hilt.android.lifecycle.HiltViewModel
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class RepositorySearchHistoryViewModel @Inject constructor(
    private val preferences: AppPreferences
) : ViewModel() {
    val history = preferences.repositorySearchHistory.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = emptyList()
    )

    fun record(query: String) {
        viewModelScope.launch { preferences.addRepositorySearch(query) }
    }

    fun clear() {
        viewModelScope.launch { preferences.clearRepositorySearchHistory() }
    }
}

private enum class RepositoryChartMode(
    val label: String,
    val defaultSort: RepositoryResultSort
) {
    Trending("Trending", RepositoryResultSort.BestMatch),
    Releases("Releases", RepositoryResultSort.RecentlyReleased),
    Popular("Popular", RepositoryResultSort.MostStars)
}

private enum class RepositoryResultSort(
    val label: String,
    val apiSort: RepositorySort
) {
    MostStars("Most Stars", RepositorySort.Stars),
    MostForks("Most Forks", RepositorySort.Forks),
    BestMatch("Best Match", RepositorySort.Updated),
    RecentlyUpdated("Recently Updated", RepositorySort.Updated),
    RecentlyReleased("Recently Released", RepositorySort.Updated)
}

private enum class RepositoryFilterPanel {
    Main,
    Language,
    Sort
}

/** Searchable native repository library presented as a compact top-charts experience. */
@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
fun RepositoriesScreen(
    repositories: List<GitHubRepositoryModel>,
    loading: Boolean,
    onSearch: (RepositorySearchOptions) -> Unit,
    creationEnabled: Boolean,
    onOpen: (GitHubRepositoryModel) -> Unit,
    connectedLogin: String? = null,
    onLoadMore: () -> Unit = {},
    loadingMore: Boolean = false,
    endReached: Boolean = false,
    historyViewModel: RepositorySearchHistoryViewModel = hiltViewModel(),
    visibilityViewModel: RepositoryVisibilityViewModel = hiltViewModel(),
    installedAppsViewModel: RepositoryInstalledAppsViewModel = hiltViewModel(),
    bookmarkViewModel: BookmarkActionViewModel = hiltViewModel()
) {
    val history by historyViewModel.history.collectAsStateWithLifecycle()
    val bookmarks by bookmarkViewModel.bookmarks.collectAsStateWithLifecycle()
    val hiddenRepositories by visibilityViewModel.hiddenRepositories.collectAsStateWithLifecycle()
    val installedByRepo by installedAppsViewModel.installedByRepo.collectAsStateWithLifecycle()
    var showHiddenRepositories by rememberSaveable { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current
    val searchFocusRequester = remember { FocusRequester() }

    var query by rememberSaveable { mutableStateOf("") }
    var language by rememberSaveable { mutableStateOf<String?>(null) }
    var typeName by rememberSaveable { mutableStateOf(RepositoryTypeFilter.All.name) }
    val type = RepositoryTypeFilter.entries.firstOrNull { it.name == typeName } ?: RepositoryTypeFilter.All
    var sourceName by rememberSaveable { mutableStateOf(RepositorySourceFilter.AllGitHub.name) }
    val source = RepositorySourceFilter.entries.firstOrNull { it.name == sourceName } ?: RepositorySourceFilter.AllGitHub
    var sourceOwner by rememberSaveable { mutableStateOf("") }
    var selectedModeName by rememberSaveable { mutableStateOf(RepositoryChartMode.Trending.name) }
    var selectedPlatformName by rememberSaveable { mutableStateOf(HomePlatform.All.name) }
    var selectedSortName by rememberSaveable { mutableStateOf(RepositoryResultSort.BestMatch.name) }
    var sortAscending by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var showCreateRepository by rememberSaveable { mutableStateOf(false) }

    val selectedMode = RepositoryChartMode.entries.firstOrNull { it.name == selectedModeName }
        ?: RepositoryChartMode.Trending
    val selectedPlatform = HomePlatform.entries.firstOrNull { it.name == selectedPlatformName }
        ?: HomePlatform.All
    val selectedSort = RepositoryResultSort.entries.firstOrNull { it.name == selectedSortName }
        ?: RepositoryResultSort.BestMatch

    val effectiveOwner = when (source) {
        RepositorySourceFilter.ConnectedAccount -> connectedLogin
        RepositorySourceFilter.User,
        RepositorySourceFilter.Organization -> sourceOwner
        else -> null
    }

    val options = RepositorySearchOptions(
        query = query,
        language = language,
        type = type,
        sort = selectedSort.apiSort,
        source = source,
        platform = RepositoryPlatformFilter.All,
        sourceOwner = effectiveOwner
    )

    val languages = remember(repositories) {
        (COMMON_LANGUAGES + repositories.mapNotNull { it.language })
            .distinct()
            .sorted()
    }

    val visibleRepositories = remember(
        repositories,
        query,
        language,
        type,
        source,
        effectiveOwner,
        selectedPlatform,
        selectedSort,
        sortAscending,
        hiddenRepositories
    ) {
        val filtered = options.applyLocally(repositories)
            .asSequence()
            .filterNot { repository -> hiddenRepositories.any { it.equals(repository.fullName, ignoreCase = true) } }
            .filter { it.matchesRepositoryQuery(query) }
            .filter { repositoryMatchesPlatform(it, selectedPlatform) }
            .toList()

        val descending = when (selectedSort) {
            RepositoryResultSort.MostStars -> filtered.sortedWith(
                compareByDescending<GitHubRepositoryModel> { it.stars }
                    .thenByDescending { it.updatedAt }
            )
            RepositoryResultSort.MostForks -> filtered.sortedWith(
                compareByDescending<GitHubRepositoryModel> { it.forks }
                    .thenByDescending { it.stars }
            )
            RepositoryResultSort.BestMatch -> filtered.sortedWith(
                compareByDescending<GitHubRepositoryModel> { it.updatedAt }
                    .thenByDescending { it.stars }
                    .thenByDescending { it.forks }
            )
            RepositoryResultSort.RecentlyUpdated,
            RepositoryResultSort.RecentlyReleased -> filtered.sortedWith(
                compareByDescending<GitHubRepositoryModel> { it.updatedAt }
                    .thenByDescending { it.stars }
            )
        }

        if (sortAscending) descending.reversed() else descending
    }

    val activeFilterCount = listOf(
        query.isNotBlank(),
        language != null,
        type != RepositoryTypeFilter.All,
        source != RepositorySourceFilter.AllGitHub,
        selectedPlatform != HomePlatform.All,
        selectedSort != selectedMode.defaultSort,
        sortAscending
    ).count { it }

    val directRepository = parseRepositoryFullName(query)

    fun submit() {
        val normalized = query.trim()
        if (normalized.isNotBlank()) historyViewModel.record(normalized)
        if (directRepository != null) {
            // A pasted link names one exact repository; leftover filters
            // must not hide it (the screenshot bug: "No repositories match").
            language = null
            typeName = RepositoryTypeFilter.All.name
            sourceName = RepositorySourceFilter.AllGitHub.name
            selectedPlatformName = HomePlatform.All.name
        }
        onSearch(
            options.copy(
                query = normalized,
                language = if (directRepository != null) null else language,
                type = if (directRepository != null) RepositoryTypeFilter.All else type,
                source = if (directRepository != null) RepositorySourceFilter.AllGitHub else source,
                sourceOwner = when (source) {
                    RepositorySourceFilter.ConnectedAccount -> connectedLogin
                    RepositorySourceFilter.User,
                    RepositorySourceFilter.Organization -> sourceOwner.trim()
                    else -> null
                }
            )
        )
    }

    fun resetFilters() {
        query = ""
        language = null
        typeName = RepositoryTypeFilter.All.name
        sourceName = RepositorySourceFilter.AllGitHub.name
        sourceOwner = ""
        selectedPlatformName = HomePlatform.All.name
        selectedSortName = selectedMode.defaultSort.name
        sortAscending = false
        onSearch(RepositorySearchOptions(sort = selectedMode.defaultSort.apiSort))
    }

    var autoSearchedLink by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) {
        val link = query.trim()
        if (directRepository != null && link.contains("github.com", ignoreCase = true) &&
            link != autoSearchedLink
        ) {
            autoSearchedLink = link
            submit()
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
    // Re-check after every page so short/filtered lists keep filling
    // automatically instead of stopping after a single extra page.
    LaunchedEffect(nearEnd, visibleRepositories.size, loadingMore, endReached) {
        if (nearEnd && !loadingMore && !endReached) onLoadMore()
    }

    val density = LocalDensity.current
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    val topHeaderPadding = with(density) { headerHeightPx.toDp() }.coerceAtLeast(74.dp)
    val scrollOffsetPx = {
        if (listState.firstVisibleItemIndex > 0) 240f
        else listState.firstVisibleItemScrollOffset.toFloat()
    }

    RockProgressiveBlurHeaderBox(
        scrollOffsetPx = scrollOffsetPx,
        headerContent = {
            RockFloatingHeaderBar(
                title = tr("Repositories"),
                eyebrow = tr("REPOSITORY LIBRARY"),
                subtitle = "${visibleRepositories.size} repositor${if (visibleRepositories.size == 1) "y" else "ies"}",
                scrollOffsetPx = scrollOffsetPx,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() },
                trailing = {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RepositoryRoundAction(
                            icon = Icons.Default.Search,
                            contentDescription = tr("Search repositories"),
                            onClick = { searchFocusRequester.requestFocus() },
                        )
                        if (creationEnabled) {
                            RepositoryRoundAction(
                                icon = Icons.Default.Add,
                                contentDescription = tr("Create repository"),
                                onClick = { showCreateRepository = true },
                            )
                        }
                        if (hiddenRepositories.isNotEmpty()) {
                            RepositoryRoundAction(
                                icon = Icons.Default.Close,
                                contentDescription = tr("Manage hidden repositories"),
                                onClick = { showHiddenRepositories = true },
                            )
                        }
                        BadgedBox(
                            badge = {
                                if (activeFilterCount > 0) {
                                    Badge { Text(activeFilterCount.toString()) }
                                }
                            }
                        ) {
                            RepositoryRoundAction(
                                icon = Icons.Default.Tune,
                                contentDescription = tr("Filter repositories"),
                                primary = true,
                                onClick = { showFilters = true },
                            )
                        }
                    }
                },
            )
        },
        bodyContent = {
            ProvideNoPlatformOverscroll {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .elasticOverscroll(Orientation.Vertical),
                    contentPadding = PaddingValues(
                        start = RockSpacing.screen,
                        top = topHeaderPadding + RockSpacing.xs,
                        end = RockSpacing.screen,
                        bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current,
                    ),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
                ) {

        item {
            RockReveal(1) {
                RepositoryChartTabs(
                    selected = selectedMode,
                    onSelect = { mode ->
                        selectedModeName = mode.name
                        selectedSortName = mode.defaultSort.name
                        sortAscending = false
                        onSearch(options.copy(sort = mode.defaultSort.apiSort))
                    }
                )
            }
        }

        item {
            RockReveal(2) {
                RepositorySearchField(
                    query = query,
                    onQueryChange = { query = it },
                    onSubmit = {
                        submit()
                        focusManager.clearFocus()
                    },
                    onClear = { query = "" },
                    focusRequester = searchFocusRequester
                )
            }
        }

        if (directRepository != null) {
            item {
                RockReveal(2) {
                    val alreadyLoaded = repositories.firstOrNull {
                        it.fullName.equals(directRepository, ignoreCase = true)
                    }
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Search, contentDescription = null)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(directRepository, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    if (alreadyLoaded != null) tr("Tap to open this repository")
                                    else tr("Tap to find this repository"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Button(onClick = {
                                if (alreadyLoaded != null) onOpen(alreadyLoaded) else submit()
                            }) { Text(tr("Open")) }
                        }
                    }
                }
            }
        }

        if (history.isNotEmpty() && query.isBlank()) {
            item {
                RockReveal(2) {
                    RepositorySearchHistory(
                        history = history,
                        onUse = {
                            query = it
                            submit()
                        },
                        onClear = historyViewModel::clear
                    )
                }
            }
        }

        if (activeFilterCount > 0) {
            item {
                RockReveal(2) {
                    RepositoryActiveFilters(
                        query = query,
                        selectedPlatform = selectedPlatform,
                        language = language,
                        type = type,
                        source = source,
                        sort = selectedSort,
                        ascending = sortAscending,
                        onOpenFilters = { showFilters = true },
                        onReset = ::resetFilters
                    )
                }
            }
        }

        if (loading) {
            item { RockReveal(2) { AppLoadingIndicator() } }
        }

        if (!loading && visibleRepositories.isEmpty()) {
            item {
                RockReveal(3) {
                    RepositoryChartsEmptyState(
                        hasFilters = activeFilterCount > 0,
                        onReset = ::resetFilters,
                        onRefresh = ::submit
                    )
                }
            }
        }

        itemsIndexed(visibleRepositories, key = { _, item -> item.id }) { index, repository ->
            val badge = when (selectedMode) {
                RepositoryChartMode.Trending -> null
                RepositoryChartMode.Releases -> "New"
                RepositoryChartMode.Popular -> "No. ${index + 1}"
            }
            RockReveal(index + 3) {
                RepositoryChartCard(
                    repository = repository,
                    badge = badge,
                    currentLogin = connectedLogin,
                    installedStatus = normalizeRepoFullName(repository.fullName)?.let(installedByRepo::get),
                    booked = repository.fullName.lowercase() in bookmarks,
                    onToggleBook = { booked -> bookmarkViewModel.setBookmarked(repository.fullName, booked) },
                    onClick = { onOpen(repository) }
                )
            }
        }

        if (loadingMore) {
            item { AppLoadingIndicator() }
            item {
                Text(
                    tr("Loading more repositories, releases and tools…"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        } else if (endReached && visibleRepositories.isNotEmpty()) {
            item {
                Text(
                    tr("End of these results. GitHub search returns up to 1,000 repositories per search — refine the filters to explore more."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
                }
            }
        }
    )

    if (showHiddenRepositories) {
        ModalBottomSheet(onDismissRequest = { showHiddenRepositories = false }) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Hidden repositories"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                if (hiddenRepositories.isEmpty()) Text(tr("No hidden repositories."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                hiddenRepositories.sortedBy(String::lowercase).forEach { fullName ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(fullName, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        TextButton(onClick = { visibilityViewModel.unhide(fullName) }) { Text(tr("Unhide")) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

    if (showFilters) {
        RepositoryFiltersSheet(
            selectedPlatform = selectedPlatform,
            onPlatformChange = { selectedPlatformName = it.name },
            source = source,
            onSourceChange = { selected ->
                sourceName = selected.name
                if (selected == RepositorySourceFilter.ConnectedAccount) {
                    sourceOwner = connectedLogin.orEmpty()
                }
            },
            connectedLogin = connectedLogin,
            sourceOwner = sourceOwner,
            onSourceOwnerChange = { sourceOwner = it.removePrefix("@") },
            type = type,
            onTypeChange = { typeName = it.name },
            language = language,
            languages = languages,
            onLanguageChange = { language = it },
            sort = selectedSort,
            onSortChange = { selectedSortName = it.name },
            ascending = sortAscending,
            onAscendingChange = { sortAscending = it },
            onReset = ::resetFilters,
            onApply = {
                submit()
                showFilters = false
            },
            onDismiss = { showFilters = false }
        )
    }

    if (showCreateRepository && creationEnabled) {
        CreateRepositorySheet(
            onDismiss = { showCreateRepository = false },
            onCreated = { repository ->
                showCreateRepository = false
                onOpen(repository)
            }
        )
    }
}

@Composable
private fun RepositoryChartsHeader(
    repositoryCount: Int,
    creationEnabled: Boolean,
    activeFilterCount: Int,
    onCreate: () -> Unit,
    onSearch: () -> Unit,
    onOpenFilters: () -> Unit,
    hiddenCount: Int,
    onOpenHidden: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                RockEyebrowLabel(tr("REPOSITORY LIBRARY"))
                Text(
                    tr("Repositories"),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            RepositoryRoundAction(
                icon = Icons.Default.Search,
                contentDescription = tr("Search repositories"),
                onClick = onSearch
            )

            if (creationEnabled) {
                RepositoryRoundAction(
                    icon = Icons.Default.Add,
                    contentDescription = tr("Create repository"),
                    onClick = onCreate
                )
            }

            if (hiddenCount > 0) {
                RepositoryRoundAction(
                    icon = Icons.Default.Close,
                    contentDescription = tr("Manage hidden repositories"),
                    onClick = onOpenHidden
                )
            }

            BadgedBox(
                badge = {
                    if (activeFilterCount > 0) {
                        Badge { Text(activeFilterCount.toString()) }
                    }
                }
            ) {
                RepositoryRoundAction(
                    icon = Icons.Default.Tune,
                    contentDescription = tr("Filter repositories"),
                    primary = true,
                    onClick = onOpenFilters
                )
            }
        }
        Text(
            "$repositoryCount project${if (repositoryCount == 1) "" else "s"} available · repositories, releases and tools",
            style = MaterialTheme.typography.bodyMedium.tabular,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RepositoryRoundAction(
    icon: ImageVector,
    contentDescription: String,
    primary: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .size(42.dp)
            .rockPressScale()
            .semantics { this.contentDescription = contentDescription },
        shape = CircleShape,
        color = if (primary) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (primary) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        border = if (primary) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun RepositoryChartTabs(
    selected: RepositoryChartMode,
    onSelect: (RepositoryChartMode) -> Unit
) {
    RockSegmentedBar(
        options = RepositoryChartMode.entries,
        selected = selected,
        labelFor = { it.label },
        onSelect = onSelect
    )
}

@Composable
private fun RepositorySearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    onClear: () -> Unit,
    focusRequester: FocusRequester
) {
    RockSearchBar(
        query = query,
        onQueryChange = onQueryChange,
        placeholder = tr("Search or paste a GitHub repository link"),
        focusRequester = focusRequester,
        onSubmit = onSubmit,
        onClear = onClear
    )
}

@Composable
private fun RepositorySearchHistory(
    history: List<String>,
    onUse: (String) -> Unit,
    onClear: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(8.dp))
            Text(
                tr("Recent searches"),
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            TextButton(onClick = onClear) { Text(tr("Clear")) }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(history, key = { it }) { item ->
                AssistChip(onClick = { onUse(item) }, label = { Text(item, maxLines = 1) })
            }
        }
    }
}

@Composable
private fun RepositoryActiveFilters(
    query: String,
    selectedPlatform: HomePlatform,
    language: String?,
    type: RepositoryTypeFilter,
    source: RepositorySourceFilter,
    sort: RepositoryResultSort,
    ascending: Boolean,
    onOpenFilters: () -> Unit,
    onReset: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (query.isNotBlank()) AssistChip(onClick = onOpenFilters, label = { Text("Search: $query") })
        if (selectedPlatform != HomePlatform.All) {
            AssistChip(
                onClick = onOpenFilters,
                leadingIcon = {
                    Icon(selectedPlatform.icon, contentDescription = null, modifier = Modifier.size(17.dp))
                },
                label = { Text(selectedPlatform.label) }
            )
        }
        language?.let { AssistChip(onClick = onOpenFilters, label = { Text(it) }) }
        if (type != RepositoryTypeFilter.All) {
            AssistChip(onClick = onOpenFilters, label = { Text(type.label) })
        }
        if (source != RepositorySourceFilter.AllGitHub) {
            AssistChip(onClick = onOpenFilters, label = { Text(source.label) })
        }
        if (sort != RepositoryResultSort.BestMatch || ascending) {
            AssistChip(
                onClick = onOpenFilters,
                label = { Text("${sort.label} · ${if (ascending) "Ascending" else "Descending"}") }
            )
        }
        TextButton(onClick = onReset) { Text(tr("Clear")) }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RepositoryChartCard(
    repository: GitHubRepositoryModel,
    badge: String?,
    currentLogin: String?,
    installedStatus: InstalledRepoAppStatus? = null,
    booked: Boolean = false,
    onToggleBook: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit
) {
    val platforms = remember(repository) { repositoryPlatforms(repository) }

    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(16.dp),
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GitHubAvatar(
                    imageUrl = repository.owner.avatarUrl,
                    fallbackText = repository.name,
                    contentDescription = "${repository.owner.login} repository owner",
                    modifier = Modifier.size(60.dp),
                    shape = RoundedCornerShape(RockRadius.lg)
                )

                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = repository.name,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (currentLogin != null && repository.owner.login.equals(currentLogin, ignoreCase = true)) {
                            Icon(
                                imageVector = RockIcon.Check.vector(),
                                contentDescription = tr("Owned by your signed-in GitHub account"),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append("@")
                            append(repository.owner.login)
                            repository.language?.takeIf(String::isNotBlank)?.let {
                                append("  •  ")
                                append(it)
                            }
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                badge?.let {
                    Surface(
                        shape = RoundedCornerShape(RockRadius.md),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = .12f),
                        contentColor = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = it,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Text(
                text = repository.description ?: "No repository description provided.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (platforms.isEmpty()) {
                    RepositoryChartPlatformChip(Icons.Default.Devices, "Cross-platform")
                } else {
                    platforms.forEach { platform ->
                        RepositoryChartPlatformChip(platform.icon, platform.label)
                    }
                }
                RepositoryChartPlatformChip(
                    icon = if (repository.private) Icons.Default.Lock else Icons.Default.Check,
                    label = if (repository.private) "Private" else "Public"
                )
                installedStatus?.let { installed ->
                    val ver = installed.versionName?.let { " · v$it" }.orEmpty()
                    RepositoryChartPlatformChip(
                        icon = Icons.Default.Check,
                        label = if (installed.installed) "Installed$ver" else "Not installed"
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RepositoryChartMetric(Icons.Default.Star, compactRepositoryCount(repository.stars))
                    RepositoryChartMetric(Icons.Default.CallSplit, compactRepositoryCount(repository.forks))
                    RepositoryChartMetric(Icons.Default.Schedule, relativeRepositoryTime(repository.updatedAt))
                }
                if (onToggleBook != null) {
                    RockHoldBookButton(
                        booked = booked,
                        label = "Book",
                        bookedLabel = "Booked",
                        itemTitle = repository.name,
                        onToggleBook = onToggleBook,
                        onViewBooked = onClick,
                    )
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(tr("Open"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Icon(
                            Icons.Default.ChevronRight,
                            contentDescription = "Open ${repository.name}",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RepositoryChartPlatformChip(icon: ImageVector, label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun RepositoryChartMetric(icon: ImageVector, value: String) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainer, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium.tabular, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
private fun RepositoryChartsEmptyState(
    hasFilters: Boolean,
    onReset: () -> Unit,
    onRefresh: () -> Unit
) {
    RockEmptyStateCard(
        icon = if (hasFilters) Icons.Default.Search else Icons.Default.Refresh,
        title = if (hasFilters) tr("No repositories match") else tr("No repositories loaded"),
        subtitle = if (hasFilters) {
            tr("Try another OS, source, language, type, sort order, or search term.")
        } else {
            tr("Refresh or search GitHub to load repository results.")
        },
        actionLabel = if (hasFilters) tr("Reset filters") else tr("Refresh"),
        onAction = if (hasFilters) onReset else onRefresh
    )
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
private fun RepositoryFiltersSheet(
    selectedPlatform: HomePlatform,
    onPlatformChange: (HomePlatform) -> Unit,
    source: RepositorySourceFilter,
    onSourceChange: (RepositorySourceFilter) -> Unit,
    connectedLogin: String?,
    sourceOwner: String,
    onSourceOwnerChange: (String) -> Unit,
    type: RepositoryTypeFilter,
    onTypeChange: (RepositoryTypeFilter) -> Unit,
    language: String?,
    languages: List<String>,
    onLanguageChange: (String?) -> Unit,
    sort: RepositoryResultSort,
    onSortChange: (RepositoryResultSort) -> Unit,
    ascending: Boolean,
    onAscendingChange: (Boolean) -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit,
    onDismiss: () -> Unit
) {
    var panelName by rememberSaveable { mutableStateOf(RepositoryFilterPanel.Main.name) }
    val panel = RepositoryFilterPanel.entries.firstOrNull { it.name == panelName }
        ?: RepositoryFilterPanel.Main

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        when (panel) {
            RepositoryFilterPanel.Main -> RepositoryFilterMainPanel(
                selectedPlatform = selectedPlatform,
                onPlatformChange = onPlatformChange,
                source = source,
                onSourceChange = onSourceChange,
                connectedLogin = connectedLogin,
                sourceOwner = sourceOwner,
                onSourceOwnerChange = onSourceOwnerChange,
                type = type,
                onTypeChange = onTypeChange,
                language = language,
                sort = sort,
                ascending = ascending,
                onOpenLanguage = { panelName = RepositoryFilterPanel.Language.name },
                onOpenSort = { panelName = RepositoryFilterPanel.Sort.name },
                onReset = onReset,
                onApply = onApply
            )
            RepositoryFilterPanel.Language -> RepositoryLanguagePanel(
                selected = language,
                languages = languages,
                onSelect = {
                    onLanguageChange(it)
                    panelName = RepositoryFilterPanel.Main.name
                },
                onBack = { panelName = RepositoryFilterPanel.Main.name }
            )
            RepositoryFilterPanel.Sort -> RepositorySortPanel(
                selected = sort,
                ascending = ascending,
                onSelect = onSortChange,
                onAscendingChange = onAscendingChange,
                onBack = { panelName = RepositoryFilterPanel.Main.name }
            )
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RepositoryFilterMainPanel(
    selectedPlatform: HomePlatform,
    onPlatformChange: (HomePlatform) -> Unit,
    source: RepositorySourceFilter,
    onSourceChange: (RepositorySourceFilter) -> Unit,
    connectedLogin: String?,
    sourceOwner: String,
    onSourceOwnerChange: (String) -> Unit,
    type: RepositoryTypeFilter,
    onTypeChange: (RepositoryTypeFilter) -> Unit,
    language: String?,
    sort: RepositoryResultSort,
    ascending: Boolean,
    onOpenLanguage: () -> Unit,
    onOpenSort: () -> Unit,
    onReset: () -> Unit,
    onApply: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.xl), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))) {
            Box(Modifier.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .68f), MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .48f))))) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(Modifier.size(width = 28.dp, height = 6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                            Text(tr("FILTER"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Text(text = tr("Filter results"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    }
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)) {
                        TextButton(onClick = onReset) {
                            Text(tr("Reset all"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        RepositoryFilterSectionTitle("Source")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RepositorySourceFilter.entries.forEach { item ->
                FilterChip(
                    selected = item == source,
                    enabled = item != RepositorySourceFilter.ConnectedAccount || !connectedLogin.isNullOrBlank(),
                    onClick = { onSourceChange(item) },
                    label = { Text(item.label) },
                    leadingIcon = if (item == source) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else {
                        null
                    }
                )
            }
        }

        if (source == RepositorySourceFilter.Organization || source == RepositorySourceFilter.User) {
            OutlinedTextField(
                value = sourceOwner,
                onValueChange = onSourceOwnerChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = {
                    Text(if (source == RepositorySourceFilter.Organization) "Organization login" else "GitHub username")
                },
                supportingText = { Text(tr("Limit results to this public account.")) },
                shape = RoundedCornerShape(RockRadius.md)
            )
        }

        RepositoryFilterSectionTitle("Platform")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            HomePlatform.entries.forEach { platform ->
                FilterChip(
                    selected = platform == selectedPlatform,
                    onClick = { onPlatformChange(platform) },
                    label = { Text(if (platform == HomePlatform.All) "All" else platform.label) },
                    leadingIcon = if (platform == selectedPlatform) {
                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    } else {
                        { Icon(platform.icon, contentDescription = null, modifier = Modifier.size(18.dp)) }
                    }
                )
            }
        }

        RepositoryFilterSectionTitle("Repository type")
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            RepositoryTypeFilter.entries.forEach { item ->
                FilterChip(
                    selected = item == type,
                    onClick = { onTypeChange(item) },
                    label = { Text(item.label) }
                )
            }
        }

        RepositoryFilterSectionTitle("Language")
        RepositoryFilterNavigationRow(
            icon = Icons.Default.Code,
            label = language ?: "All Languages",
            contentDescription = tr("Choose repository language"),
            onClick = onOpenLanguage
        )

        RepositoryFilterSectionTitle("Sort by")
        RepositoryFilterNavigationRow(
            icon = Icons.Default.Tune,
            label = "${sort.label} · ${if (ascending) "Ascending" else "Descending"}",
            contentDescription = tr("Choose repository sort order"),
            onClick = onOpenSort
        )

        Spacer(Modifier.height(6.dp))
        Button(
            onClick = onApply,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(RockRadius.xl)
        ) {
            Text(tr("Done"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RepositoryFilterSectionTitle(title: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.size(width = 4.dp, height = 22.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
        Text(text = title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun RepositoryFilterNavigationRow(
    icon: ImageVector,
    label: String,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .semantics { this.contentDescription = contentDescription },
        shape = RoundedCornerShape(RockRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(Modifier.size(44.dp), shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.primaryContainer) {
                Box(contentAlignment = Alignment.Center) { Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.size(20.dp)) }
            }
            Text(text = label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Surface(Modifier.size(34.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp)) }
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun RepositoryLanguagePanel(
    selected: String?,
    languages: List<String>,
    onSelect: (String?) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        RepositoryNestedPanelHeader(title = "Filter by Language", onBack = onBack)

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            maxItemsInEachRow = 2
        ) {
            RepositoryChoiceTile(
                label = "All Languages",
                selected = selected == null,
                modifier = Modifier.weight(1f),
                onClick = { onSelect(null) }
            )
            languages.forEach { item ->
                RepositoryChoiceTile(
                    label = item,
                    selected = item == selected,
                    modifier = Modifier.weight(1f),
                    onClick = { onSelect(item) }
                )
            }
        }
    }
}

@Composable
private fun RepositorySortPanel(
    selected: RepositoryResultSort,
    ascending: Boolean,
    onSelect: (RepositoryResultSort) -> Unit,
    onAscendingChange: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        RepositoryNestedPanelHeader(title = "Sort by", onBack = onBack)

        RepositoryResultSort.entries.forEach { item ->
            Surface(
                onClick = { onSelect(item) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.md),
                color = if (item == selected) {
                    MaterialTheme.colorScheme.primary.copy(alpha = .12f)
                } else {
                    MaterialTheme.colorScheme.surface
                }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (item == selected) {
                        Icon(
                            Icons.Default.Check,
                            contentDescription = tr("Selected"),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(
                        text = item.label,
                        modifier = Modifier.weight(1f),
                        color = if (item == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(vertical = 8.dp),
            color = MaterialTheme.colorScheme.outlineVariant
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RepositoryChoiceTile(
                label = "Descending",
                selected = !ascending,
                modifier = Modifier.weight(1f),
                onClick = { onAscendingChange(false) }
            )
            RepositoryChoiceTile(
                label = "Ascending",
                selected = ascending,
                modifier = Modifier.weight(1f),
                onClick = { onAscendingChange(true) }
            )
        }

        TextButton(
            onClick = onBack,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(tr("Close"), fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun RepositoryNestedPanelHeader(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.Default.ArrowBack, contentDescription = tr("Back"))
        }
        Spacer(Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun RepositoryChoiceTile(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(RockRadius.md),
        color = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = .14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun GitHubRepositoryModel.matchesRepositoryQuery(query: String): Boolean {
    parseRepositoryFullName(query)?.let { return fullName.equals(it, ignoreCase = true) }
    val normalized = query.trim().lowercase(Locale.US)
    if (normalized.isBlank()) return true
    return listOfNotNull(
        name,
        fullName,
        owner.login,
        description,
        language,
        topics.joinToString(" ")
    ).any { it.lowercase(Locale.US).contains(normalized) }
}

private fun repositoryMatchesPlatform(
    repository: GitHubRepositoryModel,
    platform: HomePlatform
): Boolean {
    if (platform == HomePlatform.All) return true
    val supported = repositoryPlatforms(repository)
    return supported.isEmpty() || platform in supported
}

private fun compactRepositoryCount(value: Int): String = when {
    value >= 1_000_000 -> {
        val whole = value / 1_000_000
        val decimal = (value % 1_000_000) / 100_000
        if (decimal == 0) "${whole}M" else "$whole.${decimal}M"
    }
    value >= 1_000 -> {
        val whole = value / 1_000
        val decimal = (value % 1_000) / 100
        if (decimal == 0) "${whole}k" else "$whole.${decimal}k"
    }
    else -> value.toString()
}

private val COMMON_LANGUAGES = listOf(
    "C", "C#", "C++", "Dart", "Go", "HTML", "Java", "JavaScript", "Kotlin", "PHP",
    "Python", "Ruby", "Rust", "Shell", "Swift", "TypeScript"
)
