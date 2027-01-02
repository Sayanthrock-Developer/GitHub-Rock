package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.navigation.normalizedGitHubLogin
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.ProfileExplorerState
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.LogoutConfirmationSheet
import com.sayanthrock.githubrock.ui.components.M3OrganicShape
import com.sayanthrock.githubrock.ui.components.M3OrganicStyle
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset
import com.sayanthrock.githubrock.ui.theme.LocalObsidianBlueprint
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular
import java.util.Locale

data class ConnectedProfileDashboardUiState(
    val repositories: List<GitHubRepositoryModel> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

private data class ProfileMenuItem(
    val indexCode: String,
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

    // Consolidated workspace rows: removes the old duplicate "Tweaks" entry
    // that pointed to the exact same destination as "GitHub settings".
    val appItems = listOf(
        ProfileMenuItem("01", RockIcon.Settings.vector(), "GitHub settings", "Account, appearance, notifications & security", onOpenSettings),
        ProfileMenuItem("02", RockIcon.AutoAwesome.vector(), "GitHub features", "Native, connected, and roadmap capabilities", onOpenFeatures),
        ProfileMenuItem("03", RockIcon.Downloads.vector(), "Downloads", "Applications, artifacts, files, and APK safety", onOpenDownloads),
        ProfileMenuItem("04", RockIcon.Info.vector(), "About", "Version, Android capabilities, community, and legal", onOpenAppInfo)
    )
    val accountItems = listOf(
        ProfileMenuItem("01", RockIcon.AccountCircle.vector(), "Accounts & organizations", "Connected account, organizations, and public profiles", onOpenAccounts),
        ProfileMenuItem(
            "02",
            RockIcon.Logout.vector(),
            if (mode == AppMode.Connected) "Logout" else "Exit ${mode.name.lowercase(Locale.ROOT)}",
            if (mode == AppMode.Connected) "Sign out safely from this device" else "Close the current ${mode.name.lowercase(Locale.ROOT)} session",
            { showLogoutSheet = true },
            destructive = true
        )
    )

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
                title = tr("Profile"),
                eyebrow = tr("DEVELOPER PASSPORT · 2027"),
                subtitle = displayedProfile?.login?.let { "@$it" } ?: tr("Identity, saved library & app controls"),
                scrollOffsetPx = scrollOffsetPx,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() },
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                        FilledTonalIconButton(
                            onClick = onOpenAccounts,
                            modifier = Modifier.size(44.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                        ) {
                            Icon(RockIcon.AccountCircle.vector(), contentDescription = tr("Accounts"), modifier = Modifier.size(20.dp))
                        }
                        FilledTonalIconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.size(44.dp),
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        ) {
                            Icon(RockIcon.Settings.vector(), contentDescription = tr("Open settings"), modifier = Modifier.size(20.dp))
                        }
                    }
                }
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
                        bottom = RockSpacing.md + LocalNavigationBottomInset.current
                    ),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
                ) {
                    item {
                        RockReveal(1) {
                            PassportHeroCard(
                                profile = displayedProfile,
                                mode = mode,
                                onClick = openFullProfile,
                                onOpenRepositories = onOpenRepositories,
                                onOpenFollowers = onOpenFollowers,
                                onOpenFollowing = onOpenFollowing
                            )
                        }
                    }
                    if (explorerState.loading) {
                        item { RockReveal(2) { AppLoadingIndicator(compact = true) } }
                    }
                    explorerState.error?.let { message ->
                        item {
                            RockReveal(2) {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(RockRadius.lg),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        message,
                                        modifier = Modifier.padding(RockSpacing.md),
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                    item {
                        RockReveal(2) {
                            LibraryBentoSection(
                                bookmarksCount = bookmarksCount,
                                onOpenStars = { activeLibraryRoute = ProfileLibrarySection.Stars.route },
                                onOpenStarLists = { activeLibraryRoute = ProfileLibrarySection.StarLists.route },
                                onOpenFavourites = { activeLibraryRoute = ProfileLibrarySection.Favourites.route },
                                onOpenRecent = { activeLibraryRoute = ProfileLibrarySection.RecentlyViewed.route }
                            )
                        }
                    }
                    item {
                        RockReveal(3) {
                            UpdatesPairSection(
                                onOpenWhatsNew = { activeUpdateRoute = ProfileUpdateSection.WhatsNew.route },
                                onOpenAnnouncements = { activeUpdateRoute = ProfileUpdateSection.Announcements.route }
                            )
                        }
                    }
                    item {
                        RockReveal(4) {
                            PassportDirectoryGroup(
                                title = "App",
                                items = appItems
                            )
                        }
                    }
                    item {
                        RockReveal(5) {
                            PassportDirectoryGroup(
                                title = "Account",
                                items = accountItems
                            )
                        }
                    }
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
private fun passportCardBorder(): BorderStroke? {
    val isBlueprint = LocalObsidianBlueprint.current
    val alpha = if (isBlueprint) 0.85f else 0.45f
    return BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha))
}

@Composable
private fun PassportHeroCard(
    profile: GitHubUser?,
    mode: AppMode,
    onClick: (() -> Unit)?,
    onOpenRepositories: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit
) {
    val isBlueprint = LocalObsidianBlueprint.current
    val avatarShape = if (isBlueprint) RoundedCornerShape(RockRadius.md) else M3OrganicShape(M3OrganicStyle.Cookie8)

    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = Modifier.fillMaxWidth().rockPressScale(),
        shape = RoundedCornerShape(RockRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = passportCardBorder()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(RockRadius.pill),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                mode.name.uppercase(Locale.ROOT),
                                modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        profile?.location?.takeIf(String::isNotBlank)?.let { loc ->
                            Text(
                                loc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Text(
                        profile?.name ?: profile?.login ?: "GitHub Rock",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        profile?.login?.let { "@$it" } ?: mode.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    profile?.bio?.takeIf(String::isNotBlank)?.let { bio ->
                        Text(
                            bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    modifier = Modifier.size(68.dp),
                    shape = avatarShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                ) {
                    if (!profile?.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.avatarUrl,
                            contentDescription = "${profile?.login} avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(avatarShape)
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                profile?.login?.take(2)?.uppercase(Locale.ROOT) ?: "GR",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Tabular 3-cell metric strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                PassportMetricTile(profile?.publicRepos ?: 0, "Repos", Modifier.weight(1f), onOpenRepositories)
                PassportMetricTile(profile?.followers ?: 0, "Followers", Modifier.weight(1f), onOpenFollowers)
                PassportMetricTile(profile?.following ?: 0, "Following", Modifier.weight(1f), onOpenFollowing)
            }
        }
    }
}

@Composable
private fun PassportMetricTile(
    value: Int,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 56.dp).rockPressScale(),
        shape = RoundedCornerShape(RockRadius.md),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.38f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                value.toString(),
                style = MaterialTheme.typography.titleLarge.tabular,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1
            )
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PassportSectionLabel(title: String, meta: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = RockSpacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            tr(title),
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.ExtraBold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            meta,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun LibraryBentoSection(
    bookmarksCount: Int,
    onOpenStars: () -> Unit,
    onOpenStarLists: () -> Unit,
    onOpenFavourites: () -> Unit,
    onOpenRecent: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        PassportSectionLabel(title = "Library", meta = "04 ITEMS")
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            BentoLibraryTile(
                code = "01",
                icon = RockIcon.Star.vector(),
                title = tr("Stars"),
                subtitle = tr("Your starred repositories from GitHub"),
                highlighted = true,
                modifier = Modifier.weight(1.3f).fillMaxHeight(),
                onClick = onOpenStars
            )
            BentoLibraryTile(
                code = "02",
                icon = RockIcon.Favorite.vector(),
                title = tr("Favourites"),
                subtitle = if (bookmarksCount > 0) "$bookmarksCount booked on device" else tr("Pinned inside GitHub Rock"),
                highlighted = false,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenFavourites
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            BentoLibraryTile(
                code = "03",
                icon = RockIcon.Star.vector(selected = true),
                title = tr("Star lists"),
                subtitle = tr("Your GitHub star lists"),
                highlighted = false,
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenStarLists
            )
            BentoLibraryTile(
                code = "04",
                icon = RockIcon.History.vector(),
                title = tr("Recently viewed"),
                subtitle = tr("Repositories you have opened on this device"),
                highlighted = false,
                modifier = Modifier.weight(1.3f).fillMaxHeight(),
                onClick = onOpenRecent
            )
        }
    }
}

@Composable
private fun BentoLibraryTile(
    code: String,
    icon: ImageVector,
    title: String,
    subtitle: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val container = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val contentTint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
    val subTint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.82f) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 108.dp).rockPressScale(),
        shape = RoundedCornerShape(RockRadius.lg),
        color = container,
        border = passportCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(RockSpacing.sm),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    code,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.Bold,
                    color = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary
                )
                Icon(
                    icon,
                    contentDescription = null,
                    tint = if (highlighted) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(
                modifier = Modifier.padding(top = RockSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = contentTint,
                    maxLines = 2
                )
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = subTint
                )
            }
        }
    }
}

@Composable
private fun UpdatesPairSection(
    onOpenWhatsNew: () -> Unit,
    onOpenAnnouncements: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        PassportSectionLabel(title = "Updates", meta = "02 FEEDS")
        Row(
            modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            CompactUpdateTile(
                icon = RockIcon.AutoAwesome.vector(),
                title = tr("What's new"),
                subtitle = tr("Recent highlights"),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenWhatsNew
            )
            CompactUpdateTile(
                icon = RockIcon.Announcement.vector(),
                title = tr("Announcements"),
                subtitle = tr("Security & notices"),
                modifier = Modifier.weight(1f).fillMaxHeight(),
                onClick = onOpenAnnouncements
            )
        }
    }
}

@Composable
private fun CompactUpdateTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 72.dp).rockPressScale(),
        shape = RoundedCornerShape(RockRadius.md),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = passportCardBorder()
    ) {
        Row(
            modifier = Modifier.padding(RockSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = RoundedCornerShape(RockRadius.sm),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(18.dp))
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun PassportDirectoryGroup(
    title: String,
    items: List<ProfileMenuItem>
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        PassportSectionLabel(title = title, meta = "%02d".format(Locale.ROOT, items.size))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.lg),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = passportCardBorder()
        ) {
            Column {
                items.forEachIndexed { index, item ->
                    PassportDirectoryRow(item)
                    if (index != items.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PassportDirectoryRow(item: ProfileMenuItem) {
    val accent = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val codeTint = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(role = Role.Button, onClick = item.onClick)
            .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            item.indexCode,
            modifier = Modifier.width(24.dp),
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
            fontWeight = FontWeight.Bold,
            color = codeTint
        )
        Surface(
            modifier = Modifier.size(36.dp),
            shape = RoundedCornerShape(RockRadius.sm),
            color = if (item.destructive) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    item.icon,
                    contentDescription = null,
                    tint = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                tr(item.title),
                color = accent,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                tr(item.subtitle),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Icon(
            RockIcon.ChevronRight.vector(),
            contentDescription = null,
            tint = if (item.destructive) MaterialTheme.colorScheme.error.copy(alpha = 0.75f) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}
