package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.navigation.normalizedGitHubLogin
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.ProfileExplorerState
import com.sayanthrock.githubrock.ui.components.LogoutConfirmationSheet
import com.sayanthrock.githubrock.ui.components.M3OrganicShape
import com.sayanthrock.githubrock.ui.components.M3OrganicStyle
import com.sayanthrock.githubrock.ui.components.RockExpressiveHeroCard
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import com.sayanthrock.githubrock.ui.theme.tabular
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockOriginMenu
import com.sayanthrock.githubrock.ui.motion.RockOriginMenuItem
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Locale

data class ConnectedProfileDashboardUiState(
    val repositories: List<GitHubRepositoryModel> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

private data class ProfileMenuItem(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit,
    val destructive: Boolean = false
)

@Suppress("UNUSED_PARAMETER")
@Composable
fun ProfileScreen(
    mode: AppMode,
    profile: GitHubUser?,
    explorerState: ProfileExplorerState = ProfileExplorerState(),
    onInspectProfile: (String) -> Unit = {},
    onOpenDownloads: () -> Unit,
    onOpenFeatures: () -> Unit,
    onOpenAccounts: () -> Unit = onOpenFeatures,
    onOpenSettings: () -> Unit,
    onOpenAppInfo: () -> Unit = {},
    onOpenGitHubUrl: (String) -> Unit,
    onOpenRepository: (GitHubRepositoryModel) -> Unit = {},
    onLogout: () -> Unit,
    onOpenRepositories: () -> Unit = {},
    onOpenFollowers: () -> Unit = {},
    onOpenFollowing: () -> Unit = {},
    dashboardStateOverride: ConnectedProfileDashboardUiState? = null,
    onOpenRepositoryByName: (String, String) -> Unit = { _, _ -> }
) {
    var activeLibraryRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var activeUpdateRoute by rememberSaveable { mutableStateOf<String?>(null) }
    var showLogoutSheet by rememberSaveable { mutableStateOf(false) }

    activeLibraryRoute?.let { route ->
        ProfileLibraryScreen(
            section = ProfileLibrarySection.fromRoute(route),
            onBack = { activeLibraryRoute = null },
            onOpenRepository = onOpenRepository
        )
        return
    }

    activeUpdateRoute?.let { route ->
        ProfileUpdatesScreen(
            section = ProfileUpdateSection.fromRoute(route),
            onBack = { activeUpdateRoute = null },
            onOpenRepository = onOpenRepositoryByName
        )
        return
    }

    val displayedProfile = explorerState.snapshot?.profile ?: profile
    val login = normalizedGitHubLogin(displayedProfile?.login)

    LaunchedEffect(mode, login) {
        login?.let(onInspectProfile)
    }

    val openFullProfile = login?.let { normalizedLogin ->
        { onInspectProfile(normalizedLogin) }
    }

    val bookmarksCount = if (dashboardStateOverride == null) {
        val bookmarkViewModel: BookmarkActionViewModel = hiltViewModel()
        bookmarkViewModel.bookmarks.collectAsStateWithLifecycle().value.size
    } else 0
    val libraryItems = listOf(
        ProfileMenuItem(RockIcon.Star.vector(), "Stars", "Your starred repositories from GitHub", { activeLibraryRoute = ProfileLibrarySection.Stars.route }),
        ProfileMenuItem(RockIcon.Star.vector(), "Star lists", "Your GitHub star lists", { activeLibraryRoute = ProfileLibrarySection.StarLists.route }),
        ProfileMenuItem(RockIcon.Favorite.vector(), "Favourites", if (bookmarksCount > 0) "$bookmarksCount booked repositories saved on this device" else "Repositories pinned inside GitHub Rock", { activeLibraryRoute = ProfileLibrarySection.Favourites.route }),
        ProfileMenuItem(RockIcon.History.vector(), "Recently viewed", "Repositories you have opened on this device", { activeLibraryRoute = ProfileLibrarySection.RecentlyViewed.route })
    )
    val updateItems = listOf(
        ProfileMenuItem(RockIcon.AutoAwesome.vector(), "What's new", "Highlights from recent GitHub Rock updates", { activeUpdateRoute = ProfileUpdateSection.WhatsNew.route }),
        ProfileMenuItem(RockIcon.Announcement.vector(), "Announcements", "Security, account, and important app notices", { activeUpdateRoute = ProfileUpdateSection.Announcements.route })
    )
    val appItems = listOf(
        ProfileMenuItem(RockIcon.Tune.vector(), "Tweaks", "App settings, theme, network, and display", onOpenSettings),
        ProfileMenuItem(RockIcon.Settings.vector(), "GitHub settings", "Account, security, notifications, and applications", onOpenSettings),
        ProfileMenuItem(RockIcon.AutoAwesome.vector(), "GitHub features", "Native, connected, and roadmap capabilities", onOpenFeatures),
        ProfileMenuItem(RockIcon.Downloads.vector(), "Downloads", "Applications, artifacts, files, and APK safety", onOpenDownloads),
        ProfileMenuItem(RockIcon.Info.vector(), "About", "Version, Android capabilities, community, and legal", onOpenAppInfo)
    )
    val accountItems = listOf(
        ProfileMenuItem(RockIcon.AccountCircle.vector(), "Accounts & organizations", "Connected account, organizations, and public profiles", onOpenAccounts),
        ProfileMenuItem(
            RockIcon.Logout.vector(),
            if (mode == AppMode.Connected) "Logout" else "Exit ${mode.name.lowercase(Locale.ROOT)}",
            if (mode == AppMode.Connected) "Sign out safely from this device" else "Close the current ${mode.name.lowercase(Locale.ROOT)} session",
            { showLogoutSheet = true },
            destructive = true
        )
    )

    val quickActions = listOf(
        Triple(RockIcon.Settings.vector(), "Settings", onOpenSettings),
        Triple(RockIcon.AccountCircle.vector(), if (mode == AppMode.Guest) "Switch account" else "Accounts", onOpenAccounts),
        Triple(RockIcon.Favorite.vector(), "Favourites") { activeLibraryRoute = ProfileLibrarySection.Favourites.route },
        Triple(RockIcon.Downloads.vector(), "Downloads", onOpenDownloads),
        Triple(RockIcon.Info.vector(), "App info", onOpenAppInfo)
    )

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    var headerMenuOpen by remember { mutableStateOf(false) }
    val topHeaderPadding = with(density) { headerHeightPx.toDp() }.coerceAtLeast(74.dp)
    val scrollOffsetPx = {
        if (listState.firstVisibleItemIndex > 0) 240f
        else listState.firstVisibleItemScrollOffset.toFloat()
    }

    RockProgressiveBlurHeaderBox(
        scrollOffsetPx = scrollOffsetPx,
        headerContent = {
            RockFloatingHeaderBar(
                title = tr("Profile"),
                eyebrow = tr("GITHUB ROCK"),
                subtitle = tr("Your account, libraries and app preferences"),
                scrollOffsetPx = scrollOffsetPx,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() },
                trailing = {
                    Box {
                        FilledTonalIconButton(onClick = { headerMenuOpen = !headerMenuOpen }) {
                            Icon(RockIcon.Settings.vector(), contentDescription = tr("Profile actions"))
                        }
                        RockOriginMenu(
                            expanded = headerMenuOpen,
                            onDismissRequest = { headerMenuOpen = false },
                            origin = TransformOrigin(0.92f, 0f),
                        ) {
                            RockOriginMenuItem(
                                text = tr("Settings"),
                                leadingIcon = RockIcon.Settings.vector(),
                                onClick = { headerMenuOpen = false; onOpenSettings() },
                            )
                            RockOriginMenuItem(
                                text = tr("Accounts"),
                                leadingIcon = RockIcon.AccountCircle.vector(),
                                onClick = { headerMenuOpen = false; onOpenAccounts() },
                            )
                            RockOriginMenuItem(
                                text = tr("Downloads"),
                                leadingIcon = RockIcon.Downloads.vector(),
                                onClick = { headerMenuOpen = false; onOpenDownloads() },
                            )
                            RockOriginMenuItem(
                                text = tr("About"),
                                leadingIcon = RockIcon.Info.vector(),
                                onClick = { headerMenuOpen = false; onOpenAppInfo() },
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
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.lg)
                ) {
                    item {
                        RockReveal(1) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                items(quickActions) { (icon, label, action) ->
                                    Surface(
                                        onClick = action,
                                        shape = CircleShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                            Text(
                                                tr(label),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    item { RockReveal(1) { ProfileHeroCard(displayedProfile, mode, openFullProfile, onOpenRepositories, onOpenFollowers, onOpenFollowing) } }
                    if (explorerState.loading) {
                        item { RockReveal(2) { AppLoadingIndicator(compact = true) } }
                    }
                    explorerState.error?.let { message ->
                        item { RockReveal(2) { Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) { Text(message, Modifier.padding(RockSpacing.md), color = MaterialTheme.colorScheme.onErrorContainer) } } }
                    }
                    item { RockReveal(2) { ProfileMenuGroup("Library", libraryItems, accentOffset = 0) } }
                    item { RockReveal(3) { ProfileMenuGroup("Updates", updateItems, accentOffset = 1) } }
                    item { RockReveal(4) { ProfileMenuGroup("App", appItems, accentOffset = 2) } }
                    item { RockReveal(5) { ProfileMenuGroup("Account", accountItems, accentOffset = 0) } }
                }
            }
        }
    )

    if (showLogoutSheet) {
        LogoutConfirmationSheet(
            displayName = displayedProfile?.name,
            login = displayedProfile?.login,
            avatarUrl = displayedProfile?.avatarUrl,
            connected = mode == AppMode.Connected,
            onDismiss = { showLogoutSheet = false },
            onConfirm = {
                showLogoutSheet = false
                onLogout()
            }
        )
    }
}

@Composable
private fun ProfileHeader(onOpenSettings: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Text(
                    tr("GITHUB ROCK"),
                    modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                tr("Profile"),
                style = MaterialTheme.typography.displaySmall,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                tr("Your account, libraries and app preferences."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        FilledTonalIconButton(onClick = onOpenSettings) {
            Icon(RockIcon.Settings.vector(), contentDescription = tr("Open settings"))
        }
    }
}

@Composable
private fun ProfileHeroCard(
    profile: GitHubUser?,
    mode: AppMode,
    onClick: (() -> Unit)?,
    onOpenRepositories: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit
) {
    RockExpressiveHeroCard(
        contentPadding = PaddingValues(RockSpacing.lg),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Surface(
                modifier = Modifier.size(100.dp),
                shape = M3OrganicShape(M3OrganicStyle.Cookie8),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                if (!profile?.avatarUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = profile?.avatarUrl,
                        contentDescription = "${profile?.login} avatar",
                        modifier = Modifier.size(92.dp).clip(M3OrganicShape(M3OrganicStyle.Cookie8))
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            profile?.login?.take(2)?.uppercase(Locale.ROOT) ?: "GR",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.secondaryContainer) {
                Text(
                    mode.name.uppercase(Locale.ROOT),
                    modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    profile?.name ?: profile?.login ?: "GitHub Rock",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Text(
                    profile?.login?.let { "@$it" } ?: mode.name,
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
            profile?.bio?.takeIf(String::isNotBlank)?.let { bio ->
                Text(
                    bio,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center
                )
            }
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RockShapes.smallCardShape(),
                color = MaterialTheme.colorScheme.surface.copy(alpha = .74f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(vertical = RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ProfileMetric(profile?.publicRepos ?: 0, "Repos", Modifier.weight(1f), onOpenRepositories)
                    ProfileMetricDivider()
                    ProfileMetric(profile?.followers ?: 0, "Followers", Modifier.weight(1f), onOpenFollowers)
                    ProfileMetricDivider()
                    ProfileMetric(profile?.following ?: 0, "Following", Modifier.weight(1f), onOpenFollowing)
                }
            }
        }
    }
}

@Composable
private fun ProfileMetricDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(40.dp)
            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
    )
}

@Composable
private fun ProfileMetric(value: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Surface(
        onClick = onClick,
        modifier = modifier.rockPressScale(),
        shape = RockShapes.smallCardShape(),
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier.padding(vertical = RockSpacing.sm, horizontal = RockSpacing.xxs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.titleLarge.tabular,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ProfileMenuGroup(title: String, items: List<ProfileMenuItem>, accentOffset: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = RockSpacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                Text(
                    items.size.toString(),
                    modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RockShapes.cardShape(),
            color = rockSurfaceColor(RockSurfaceRole.Card),
            border = rockSurfaceBorder(RockSurfaceRole.Card)
        ) {
            Column {
                items.forEachIndexed { index, item ->
                    ProfileMenuRow(item, accentIndex = accentOffset + index)
                    if (index != items.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 80.dp, end = RockSpacing.md),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(item: ProfileMenuItem, accentIndex: Int) {
    val accent = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconTint = when {
        item.destructive -> MaterialTheme.colorScheme.error
        accentIndex % 3 == 1 -> MaterialTheme.colorScheme.onSecondaryContainer
        accentIndex % 3 == 2 -> MaterialTheme.colorScheme.onTertiaryContainer
        else -> MaterialTheme.colorScheme.onPrimaryContainer
    }
    val iconBackground = when {
        item.destructive -> MaterialTheme.colorScheme.errorContainer
        accentIndex % 3 == 1 -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
        accentIndex % 3 == 2 -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
        else -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 76.dp)
            .clickable(onClick = item.onClick)
            .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.md),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(Modifier.size(48.dp), shape = RoundedCornerShape(RockRadius.md), color = iconBackground) {
            Box(contentAlignment = Alignment.Center) {
                Icon(item.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(23.dp))
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                item.title,
                color = accent,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                item.subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Icon(
            RockIcon.ChevronRight.vector(),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(22.dp)
        )
    }
}
