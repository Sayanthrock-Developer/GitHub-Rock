package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.onFocusChanged
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockFilterPill
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.motion.LocalLiveIslandController
import com.sayanthrock.githubrock.ui.motion.LiveIslandPayload
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockHoldBookButton
import com.sayanthrock.githubrock.ui.motion.RockOriginMenu
import com.sayanthrock.githubrock.ui.motion.RockOriginMenuItem
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import com.sayanthrock.githubrock.ui.motion.rememberVelocitySnapFlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.runtime.mutableFloatStateOf
import kotlin.math.abs
import com.sayanthrock.githubrock.ui.theme.LocalRemoteImagesEnabled
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular
import androidx.hilt.navigation.compose.hiltViewModel
import java.time.Duration
import java.time.Instant
import java.util.Locale

internal enum class HomePlatform(
    val label: String,
    val icon: ImageVector,
) {
    All("All Platforms", RockIcon.Devices.vector()),
    Android("Android", RockIcon.Android.vector()),
    MacOS("macOS", RockIcon.LaptopMac.vector()),
    Windows("Windows", RockIcon.DesktopWindows.vector()),
    Linux("Linux", RockIcon.Terminal.vector()),
    IOS("iOS", RockIcon.PhoneIphone.vector()),
}

internal enum class HomeCategory(
    val label: String,
    val keywords: Set<String>,
) {
    All("All", emptySet()),
    AI(
        "AI",
        setOf(
            "ai",
            "artificial intelligence",
            "machine learning",
            "deep learning",
            "llm",
            "gpt",
            "neural",
            "computer vision",
        ),
    ),
    Privacy(
        "Privacy",
        setOf("privacy", "encryption", "encrypted", "vpn", "password", "secure", "security"),
    ),
    Networking(
        "Networking",
        setOf("network", "networking", "server", "remote desktop", "ssh", "proxy", "socket", "http"),
    ),
    Media(
        "Media",
        setOf("photo", "image", "video", "camera", "wallpaper", "audio", "music", "media"),
    ),
    Developer(
        "Developer",
        setOf(
            "developer",
            "github",
            "git",
            "android",
            "kotlin",
            "compose",
            "gradle",
            "sdk",
            "build",
            "ci",
            "automation",
        ),
    ),
    Utilities(
        "Utilities",
        setOf("utility", "utilities", "tool", "manager", "battery", "screen", "ota", "qr"),
    ),
    Games(
        "Games",
        setOf("game", "gaming", "godot", "unity", "engine"),
    ),
}

internal enum class HomeSort(val label: String) {
    Updated("Updated"),
    Popular("Popular"),
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
fun HomeScreen(
    repositories: List<GitHubRepositoryModel>,
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
    currentLogin: String? = null,
    isLoading: Boolean = false,
    isRefreshing: Boolean = false,
    onRefresh: () -> Unit = {},
    onOpenExplore: (() -> Unit)? = null,
    onOpenActivity: (() -> Unit)? = null,
    visibilityViewModel: RepositoryVisibilityViewModel = hiltViewModel(),
    publicRepositories: List<GitHubRepositoryModel> = emptyList(),
    organizationLogins: List<String> = emptyList(),
    scopeViewModel: HomeRepositoryScopeViewModel = hiltViewModel(),
    bookmarkViewModel: BookmarkActionViewModel = hiltViewModel(),
) {
    val separateMyPublic by scopeViewModel.separateMyPublic.collectAsState()
    val bookmarks by bookmarkViewModel.bookmarks.collectAsState()
    var selectedPlatformName by rememberSaveable { mutableStateOf(HomePlatform.All.name) }
    var selectedCategoryName by rememberSaveable { mutableStateOf(HomeCategory.All.name) }
    var selectedSortName by rememberSaveable { mutableStateOf(HomeSort.Updated.name) }
    var showMyRepositories by rememberSaveable { mutableStateOf(false) }
    var showPlatformSheet by rememberSaveable { mutableStateOf(false) }
    var hiddenRepositoryName by rememberSaveable { mutableStateOf<String?>(null) }
    val hiddenRepositories by visibilityViewModel.hiddenRepositories.collectAsState()

    val selectedPlatform = HomePlatform.entries.firstOrNull { it.name == selectedPlatformName }
        ?: HomePlatform.All
    val selectedCategory = HomeCategory.entries.firstOrNull { it.name == selectedCategoryName }
        ?: HomeCategory.All
    val selectedSort = HomeSort.entries.firstOrNull { it.name == selectedSortName }
        ?: HomeSort.Updated

    val publicRepositoryCount = remember(publicRepositories, repositories, currentLogin, organizationLogins) {
        (publicRepositories + repositories).distinctBy { it.id }
            .count { isHomePublicRepository(it, currentLogin, organizationLogins) }
    }
    val visibleRepositories = remember(
        repositories,
        selectedPlatform,
        selectedCategory,
        selectedSort,
        hiddenRepositories,
        showMyRepositories,
        currentLogin,
        publicRepositories,
        organizationLogins,
        separateMyPublic,
    ) {
        // My source: signed-in user's repositories (own + their orgs).
        // Public source: real global public repositories. Search is not
        // filtered here and may show everything.
        val scoped = when {
            !separateMyPublic ->
                (repositories + publicRepositories).distinctBy { it.id }
            showMyRepositories ->
                repositories.filter { isHomeMyRepository(it, currentLogin, organizationLogins) }
            else ->
                (publicRepositories + repositories).distinctBy { it.id }
                    .filter { isHomePublicRepository(it, currentLogin, organizationLogins) }
        }
        homeRepositoryFeed(
            repositories = scoped,
            platform = selectedPlatform,
            category = selectedCategory,
            sort = selectedSort,
        ).filterNot { repository ->
            hiddenRepositories.any { it.equals(repository.fullName, ignoreCase = true) }
        }
    }
    val featuredRepositories = remember(visibleRepositories) {
        visibleRepositories.sortedByDescending { it.stars }.take(5)
    }

    val listState = rememberLazyListState()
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
                title = tr("Home"),
                eyebrow = tr("GITHUB ROCK · 2027"),
                subtitle = tr("Discover, hold to book, and track releases"),
                scrollOffsetPx = scrollOffsetPx,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() },
                trailing = if (onOpenExplore != null) {
                    {
                        Surface(
                            onClick = onOpenExplore,
                            shape = RoundedCornerShape(percent = 50),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                            modifier = Modifier.rockPressScale(shape = RoundedCornerShape(percent = 50))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                Icon(RockIcon.Explore.vector(), contentDescription = null, modifier = Modifier.size(16.dp))
                                Text(tr("Explore"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                        }
                    }
                } else null,
            )
        },
        bodyContent = {
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize(),
            ) {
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
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.lg),
                    ) {
            if (onOpenActivity != null) {
                item {
                    RockReveal(1) {
                        GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenActivity) {
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Surface(shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Icon(
                                        RockIcon.Announcement.vector(),
                                        contentDescription = null,
                                        modifier = Modifier.padding(10.dp).size(22.dp),
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(tr("Activity"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        tr("Announcements, releases, stars and more"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(RockIcon.ChevronRight.vector(), contentDescription = tr("Open Activity"), modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            item {
                RockReveal(1) {
                    HomeBrowsingHeader(
                        selectedPlatform = selectedPlatform,
                        onSelectPlatform = { showPlatformSheet = true },
                    )
                }
            }

            item {
                RockReveal(2) {
                    HomeCategoryRow(
                        selected = selectedCategory,
                        onSelected = { selectedCategoryName = it.name },
                    )
                }
            }

            if (separateMyPublic) item {
                RockReveal(2) {
                    HomeMyPublicToggle(
                        showMy = showMyRepositories,
                        onShowMy = { showMyRepositories = it },
                    )
                }
            }

            if (featuredRepositories.size > 1) {
                item {
                    RockReveal(3) {
                        HomeFeaturedCarousel(
                            repositories = featuredRepositories,
                            currentLogin = currentLogin,
                            bookmarks = bookmarks,
                            onToggleBook = { repo, booked -> bookmarkViewModel.setBookmarked(repo.fullName, booked) },
                            onOpenRepo = onOpenRepo,
                        )
                    }
                }
            }

            item {
                RockReveal(3) {
                    HomeResultsHeader(
                        category = selectedCategory,
                        repositoryCount = visibleRepositories.size,
                        selectedSort = selectedSort,
                        onSelectSort = { selectedSortName = it.name },
                    )
                }
            }

            if (isLoading) {
                item { RockReveal(4) { LoadingWorkspaceCard() } }
            }

            if (!isLoading && visibleRepositories.isEmpty()) {
                item {
                    RockReveal(4) {
                        EmptyDiscoveryCard(
                            hasPublicRepositories = publicRepositoryCount > 0,
                            onClearFilters = {
                                selectedPlatformName = HomePlatform.All.name
                                selectedCategoryName = HomeCategory.All.name
                            },
                            onRefresh = onRefresh,
                        )
                    }
                }
            }

            itemsIndexed(
                items = visibleRepositories,
                key = { _, item -> item.id },
            ) { index, repository ->
                RockReveal(index + 4, modifier = Modifier.animateItem()) {
                    DiscoveryRepositoryCard(
                        repository = repository,
                        currentLogin = currentLogin,
                        rank = if (selectedSort == HomeSort.Popular) {
                            index + 1
                        } else {
                            null
                        },
                        booked = repository.fullName.lowercase() in bookmarks,
                        onToggleBook = { booked -> bookmarkViewModel.setBookmarked(repository.fullName, booked) },
                        onClick = { onOpenRepo(repository) },
                        onLongClick = { hiddenRepositoryName = repository.fullName },
                    )
                }
            }


            item { Spacer(Modifier.height(8.dp)) }
                    }
                }
            }
        }
    )

    if (showPlatformSheet) {
        HomePlatformPickerSheet(
            selected = selectedPlatform,
            onSelect = {
                selectedPlatformName = it.name
                showPlatformSheet = false
            },
            onDismiss = { showPlatformSheet = false },
        )
    }
    hiddenRepositoryName?.let { fullName ->
        ModalBottomSheet(onDismissRequest = { hiddenRepositoryName = null }, sheetState = rememberModalBottomSheetState()) {
            Column(Modifier.fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Hide repository"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(fullName, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(tr("This removes the repository from Home and the normal Repositories feed. Installed/library data is not deleted."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = { visibilityViewModel.hide(fullName); hiddenRepositoryName = null }, modifier = Modifier.fillMaxWidth()) { Text(tr("Hide repository")) }
                TextButton(onClick = { hiddenRepositoryName = null }, modifier = Modifier.fillMaxWidth()) { Text(tr("Cancel")) }
                Spacer(Modifier.height(12.dp))
            }
        }
    }

}

@Composable
private fun HomeBrowsingHeader(
    selectedPlatform: HomePlatform,
    onSelectPlatform: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
        Text(
            text = tr("Browsing"),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        Surface(
            onClick = onSelectPlatform,
            modifier = Modifier.rockPressScale(),
            shape = RoundedCornerShape(percent = 50),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = selectedPlatform.icon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = selectedPlatform.label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Icon(
                    imageVector = RockIcon.ArrowDropDown.vector(),
                    contentDescription = tr("Choose platform"),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeCategoryRow(
    selected: HomeCategory,
    onSelected: (HomeCategory) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        items(HomeCategory.entries, key = { it.name }) { category ->
            RockFilterPill(
                selected = category == selected,
                label = category.label,
                onClick = { onSelected(category) },
            )
        }
    }
}

@Composable
private fun HomeResultsHeader(
    category: HomeCategory,
    repositoryCount: Int,
    selectedSort: HomeSort,
    onSelectSort: (HomeSort) -> Unit,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(width = 4.dp, height = 32.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
        Column(Modifier.weight(1f)) {
            Text(
                text = category.label,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "$repositoryCount repositor${if (repositoryCount == 1) "y" else "ies"}",
                style = MaterialTheme.typography.bodySmall.tabular,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            Surface(
                onClick = { sortMenuOpen = !sortMenuOpen },
                modifier = Modifier.rockPressScale(shape = RoundedCornerShape(percent = 50)),
                shape = RoundedCornerShape(percent = 50),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = selectedSort.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Icon(
                        imageVector = RockIcon.ArrowDropDown.vector(),
                        contentDescription = tr("Choose sort order"),
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            RockOriginMenu(
                expanded = sortMenuOpen,
                onDismissRequest = { sortMenuOpen = false },
                origin = TransformOrigin(0.9f, 0f),
            ) {
                HomeSort.entries.forEach { sort ->
                    RockOriginMenuItem(
                        text = tr(sort.label),
                        selected = sort == selectedSort,
                        onClick = {
                            sortMenuOpen = false
                            onSelectSort(sort)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun LoadingWorkspaceCard() {
    GlassCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = "Loading GitHub workspace" },
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppLoadingIndicator(Modifier.width(56.dp), compact = true)
            Column {
                Text(tr("Loading your workspace…"), fontWeight = FontWeight.Bold)
                Text(
                    tr("Fetching public repositories and discovery metadata."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun EmptyDiscoveryCard(
    hasPublicRepositories: Boolean,
    onClearFilters: () -> Unit,
    onRefresh: () -> Unit,
) {
    RockEmptyStateCard(
        icon = RockIcon.Explore.vector(),
        title = if (hasPublicRepositories) "No public repositories match" else "No public repositories found",
        subtitle = if (hasPublicRepositories) "Try another platform or category." else "Pull down to refresh public repositories.",
        actionLabel = if (hasPublicRepositories) "Show all public repositories" else "Refresh",
        onAction = if (hasPublicRepositories) onClearFilters else onRefresh,
    )
}

@Composable
@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
private fun DiscoveryRepositoryCard(
    modifier: Modifier = Modifier,
    repository: GitHubRepositoryModel,
    currentLogin: String?,
    rank: Int?,
    booked: Boolean = false,
    onToggleBook: ((Boolean) -> Unit)? = null,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
) {
    val showImages = LocalRemoteImagesEnabled.current
    val platforms = remember(repository) { repositoryPlatforms(repository) }
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    var focused by remember { mutableStateOf(false) }

    GlassCard(
        modifier = modifier
            .fillMaxWidth()
            .rockPressScale()
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .then(if (isTv && focused) Modifier.border(BorderStroke(3.dp, MaterialTheme.colorScheme.primary), MaterialTheme.shapes.extraLarge) else Modifier)
            .semantics { contentDescription = repository.fullName + ". Tap to open. Long-press to hide repository." },
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    modifier = Modifier.size(58.dp),
                    shape = RoundedCornerShape(RockRadius.lg),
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
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = repository.name.take(2).uppercase(Locale.US),
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }

                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        rank?.let {
                            Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = .14f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .35f))) {
                                Text("#$it", Modifier.padding(horizontal = 8.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        Text(
                            text = repository.name,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (currentLogin != null && repository.owner.login.equals(currentLogin, ignoreCase = true)) {
                            SelfOwnedBadge()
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
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Text(
                text = repository.description ?: "No repository description provided.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (platforms.isEmpty()) {
                    RepositoryPlatformChip(
                        icon = RockIcon.Devices.vector(),
                        label = "Cross-platform",
                    )
                } else {
                    platforms.forEach { platform ->
                        RepositoryPlatformChip(
                            icon = platform.icon,
                            label = platform.label,
                        )
                    }
                }
                repository.topics.take(3).forEach { topic ->
                    RepositoryPlatformChip(
                        icon = RockIcon.Code.vector(),
                        label = topic,
                    )
                }
                RepositoryPlatformChip(
                    icon = RockIcon.Check.vector(),
                    label = "Public",
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FlowRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    RepositoryFooterMetric(
                        icon = RockIcon.Star.vector(),
                        value = compactCount(repository.stars),
                        contentDescription = "${compactCount(repository.stars)} stars",
                    )
                    RepositoryFooterMetric(
                        icon = RockIcon.CallSplit.vector(),
                        value = compactCount(repository.forks),
                        contentDescription = "${compactCount(repository.forks)} forks",
                    )
                    RepositoryFooterMetric(
                        icon = RockIcon.ErrorOutline.vector(),
                        value = compactCount(repository.openIssues),
                        contentDescription = "${compactCount(repository.openIssues)} open issues",
                    )
                    RepositoryFooterMetric(
                        icon = RockIcon.Schedule.vector(),
                        value = relativeRepositoryTime(repository.updatedAt),
                        contentDescription = "Updated ${relativeRepositoryTime(repository.updatedAt)}",
                    )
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
                Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(tr("Open"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Icon(RockIcon.ChevronRight.vector(), contentDescription = "Open ${repository.name}", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
        }
    }
}

@Composable
private fun RepositoryPlatformChip(
    icon: ImageVector,
    label: String,
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Text(label, style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
private fun RepositoryFooterMetric(
    icon: ImageVector,
    value: String,
    contentDescription: String,
) {
    Surface(
        modifier = Modifier.clearAndSetSemantics { this.contentDescription = contentDescription },
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
    ) {
        Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
            Text(value, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomePlatformPickerSheet(
    selected: HomePlatform,
    onSelect: (HomePlatform) -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(width = 28.dp, height = 6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                    Text(tr("PLATFORM"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Text(text = tr("Choose your OS"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            }
            HomePlatform.entries.chunked(2).forEach { rowPlatforms ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowPlatforms.forEach { platform ->
                        val isSelected = platform == selected
                        Surface(
                            onClick = { onSelect(platform) },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(RockRadius.lg),
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerLow,
                            contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f)),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Surface(Modifier.size(44.dp), shape = RoundedCornerShape(RockRadius.md), color = if (isSelected) MaterialTheme.colorScheme.onPrimary.copy(alpha = .18f) else MaterialTheme.colorScheme.primary.copy(alpha = .13f)) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(platform.icon, contentDescription = null, tint = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                                        }
                                    }
                                    if (isSelected) Icon(RockIcon.Check.vector(), contentDescription = tr("Selected"), modifier = Modifier.size(22.dp))
                                }
                                Text(platform.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    if (rowPlatforms.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

internal fun homeRepositoryFeed(
    repositories: List<GitHubRepositoryModel>,
    platform: HomePlatform,
    category: HomeCategory,
    sort: HomeSort,
): List<GitHubRepositoryModel> {
    val filtered = repositories.asSequence()
        .filterNot(GitHubRepositoryModel::private)
        .filter { repository ->
            if (platform == HomePlatform.All) {
                true
            } else {
                val supportedPlatforms = repositoryPlatforms(repository)
                supportedPlatforms.isEmpty() || platform in supportedPlatforms
            }
        }
        .filter { repositoryMatchesCategory(it, category) }

    return when (sort) {
        HomeSort.Updated -> filtered
            .sortedWith(
                compareByDescending<GitHubRepositoryModel> { it.updatedAt }
                    .thenByDescending { it.stars },
            )
            .toList()
        HomeSort.Popular -> filtered
            .sortedWith(
                compareByDescending<GitHubRepositoryModel> { it.stars }
                    .thenByDescending { it.updatedAt },
            )
            .toList()
    }
}

internal fun repositoryPlatforms(repository: GitHubRepositoryModel): List<HomePlatform> {
    val text = repositoryDiscoveryText(repository)
    val language = repository.language.orEmpty().lowercase(Locale.US)
    val platforms = linkedSetOf<HomePlatform>()

    if (matchesAny(text, ANDROID_KEYWORDS)) platforms += HomePlatform.Android
    if (matchesAny(text, MACOS_KEYWORDS)) platforms += HomePlatform.MacOS
    if (matchesAny(text, WINDOWS_KEYWORDS)) platforms += HomePlatform.Windows
    if (matchesAny(text, LINUX_KEYWORDS)) platforms += HomePlatform.Linux
    if (matchesAny(text, IOS_KEYWORDS)) platforms += HomePlatform.IOS

    if (language in setOf("swift", "objective c", "objective-c")) {
        platforms += HomePlatform.MacOS
        platforms += HomePlatform.IOS
    }
    if (language in setOf("c#", "powershell")) platforms += HomePlatform.Windows

    return platforms.toList()
}

internal fun repositoryMatchesCategory(
    repository: GitHubRepositoryModel,
    category: HomeCategory,
): Boolean {
    if (category == HomeCategory.All) return true
    val text = repositoryDiscoveryText(repository)
    return matchesAny(text, category.keywords)
}

internal fun relativeRepositoryTime(
    value: String,
    now: Instant = Instant.now(),
): String {
    val updated = runCatching { Instant.parse(value) }.getOrNull() ?: return "Updated"
    val seconds = Duration.between(updated, now).seconds.coerceAtLeast(0L)
    return when {
        seconds < 60L -> "now"
        seconds < 3_600L -> "${seconds / 60L} m ago"
        seconds < 86_400L -> "${seconds / 3_600L} h ago"
        seconds < 604_800L -> "${seconds / 86_400L} d ago"
        seconds < 2_592_000L -> "${seconds / 604_800L} w ago"
        seconds < 31_536_000L -> "${seconds / 2_592_000L} mo ago"
        else -> "${seconds / 31_536_000L} y ago"
    }
}

private fun repositoryDiscoveryText(repository: GitHubRepositoryModel): String = normalizeDiscoveryText(
    listOfNotNull(
        repository.name,
        repository.fullName,
        repository.description,
        repository.language,
        repository.topics.joinToString(" "),
    ).joinToString(" "),
)

private fun normalizeDiscoveryText(value: String): String = value
    .lowercase(Locale.US)
    .replace(Regex("[^a-z0-9+#]+"), " ")
    .trim()

private fun matchesAny(text: String, keywords: Set<String>): Boolean = keywords.any { keyword ->
    val normalizedKeyword = normalizeDiscoveryText(keyword)
    if (normalizedKeyword.length <= 2) {
        text.split(' ').any { it == normalizedKeyword }
    } else {
        text.contains(normalizedKeyword)
    }
}

private fun compactCount(value: Int): String = when {
    value >= 1_000_000 -> "${value / 1_000_000}M"
    value >= 1_000 -> "${value / 1_000}k"
    else -> value.toString()
}

private val ANDROID_KEYWORDS = setOf(
    "android",
    "apk",
    "aab",
    "jetpack compose",
    "android studio",
)
private val MACOS_KEYWORDS = setOf("macos", "mac os", "osx", "appkit", "cocoa")
private val WINDOWS_KEYWORDS = setOf("windows", "win32", "winui", "wpf", "uwp")
private val LINUX_KEYWORDS = setOf("linux", "appimage", "flatpak", "gtk", "wayland", "x11")
private val IOS_KEYWORDS = setOf("ios", "iphone", "ipad", "swiftui", "uikit")

 
@Composable
private fun SelfOwnedBadge() {
    Icon(
        imageVector = RockIcon.Check.vector(),
        contentDescription = tr("Owned by your signed-in GitHub account"),
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(18.dp),
    )
}

/**
 * Home "My repositories": only repositories owned by the signed-in user.
 * Home "Public repositories": only other people's public repositories;
 * the signed-in user's own repositories never appear there. Search does
 * not use these filters, so search still finds everything, including
 * the user's own repositories.
 */
internal fun isHomeMyRepository(
    repository: GitHubRepositoryModel,
    currentLogin: String?,
    organizationLogins: List<String> = emptyList(),
): Boolean =
    (currentLogin != null && repository.owner.login.equals(currentLogin, ignoreCase = true)) ||
        organizationLogins.any { it.equals(repository.owner.login, ignoreCase = true) }

internal fun isHomePublicRepository(
    repository: GitHubRepositoryModel,
    currentLogin: String?,
    organizationLogins: List<String> = emptyList(),
): Boolean =
    !repository.private && !isHomeMyRepository(repository, currentLogin, organizationLogins)

@dagger.hilt.android.lifecycle.HiltViewModel
class HomeRepositoryScopeViewModel @javax.inject.Inject constructor(
    private val preferences: com.sayanthrock.githubrock.data.settings.AppPreferences
) : androidx.lifecycle.ViewModel() {
    private val _separateMyPublic = kotlinx.coroutines.flow.MutableStateFlow(true)
    val separateMyPublic: kotlinx.coroutines.flow.StateFlow<Boolean> = _separateMyPublic
    init {
        viewModelScope.launch {
            preferences.separateMyPublicRepositories.collect { _separateMyPublic.value = it }
        }
    }
    fun setSeparateMyPublic(value: Boolean) {
        _separateMyPublic.value = value
        viewModelScope.launch { preferences.setSeparateMyPublicRepositories(value) }
    }
}

/** One segmented toggle: My repositories on one side, Public (others) on the other. */
@Composable
private fun HomeMyPublicToggle(showMy: Boolean, onShowMy: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(percent = 50))
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f), RoundedCornerShape(percent = 50))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        for ((isMy, label) in listOf(true to "My repositories", false to "Public repositories")) {
            val selected = showMy == isMy
            Surface(
                onClick = { onShowMy(isMy) },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(percent = 50),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Text(
                    tr(label),
                    modifier = Modifier.padding(vertical = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                )
            }
        }
    }
}

/**
 * Featured repositories side-slide automatically like a cinema carousel.
 * Touch/swipe pauses it; system reduced-motion (animator scale 0) disables
 * auto-advance. Manual swipe always works.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeFeaturedCarousel(
    repositories: List<GitHubRepositoryModel>,
    currentLogin: String?,
    bookmarks: Set<String> = emptySet(),
    onToggleBook: ((GitHubRepositoryModel, Boolean) -> Unit)? = null,
    onOpenRepo: (GitHubRepositoryModel) -> Unit,
) {
    val context = LocalContext.current
    val reducedMotion = remember(context) {
        runCatching {
            android.provider.Settings.Global.getFloat(
                context.contentResolver,
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            ) == 0f
        }.getOrDefault(false)
    }
    val pagerState = rememberPagerState(pageCount = { repositories.size })
    val velocityFling = rememberVelocitySnapFlingBehavior(pagerState)
    LaunchedEffect(pagerState, repositories.size, reducedMotion) {
        if (reducedMotion || repositories.size < 2) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(5200)
            if (!pagerState.isScrollInProgress) {
                val next = (pagerState.currentPage + 1) % repositories.size
                pagerState.animateScrollToPage(next)
            }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(tr("Featured"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                tr("Flick to browse"),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ProvideNoPlatformOverscroll {
            HorizontalPager(
                state = pagerState,
                flingBehavior = velocityFling,
                modifier = Modifier
                    .fillMaxWidth()
                    .elasticOverscroll(Orientation.Horizontal, maxPullPx = 180f, resistance = 0.5f),
                pageSpacing = 12.dp,
            ) { page ->
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                val depth = abs(pageOffset).coerceIn(0f, 1f)
                val repo = repositories[page]
                DiscoveryRepositoryCard(
                    modifier = Modifier.graphicsLayer {
                        if (!reducedMotion) {
                            val s = 1f - depth * 0.055f
                            scaleX = s
                            scaleY = s
                            alpha = 1f - depth * 0.22f
                        }
                    },
                    repository = repo,
                    currentLogin = currentLogin,
                    rank = page + 1,
                    booked = repo.fullName.lowercase() in bookmarks,
                    onToggleBook = onToggleBook?.let { cb -> { booked -> cb(repo, booked) } },
                    onClick = { onOpenRepo(repo) },
                    onLongClick = {},
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
        ) {
            for (index in repositories.indices) {
                Box(
                    Modifier.padding(horizontal = 4.dp)
                        .size(width = if (index == pagerState.currentPage) 22.dp else 7.dp, height = 7.dp)
                        .clip(RoundedCornerShape(percent = 50))
                        .background(
                            if (index == pagerState.currentPage) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant
                        )
                )
            }
        }
    }
}
