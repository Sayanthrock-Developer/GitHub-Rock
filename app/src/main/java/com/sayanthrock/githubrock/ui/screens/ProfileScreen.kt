package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.navigation.normalizedGitHubLogin
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.ProfileExplorerState
import com.sayanthrock.githubrock.ui.components.LogoutConfirmationSheet
import com.sayanthrock.githubrock.ui.components.StandardScreenHeader
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.ui.motion.rockPressScale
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
    dashboardStateOverride: ConnectedProfileDashboardUiState? = null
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
            onBack = { activeUpdateRoute = null }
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

    val libraryItems = listOf(
        ProfileMenuItem(RockIcon.Star.vector(), "Stars", "Your starred repositories from GitHub", { activeLibraryRoute = ProfileLibrarySection.Stars.route }),
        ProfileMenuItem(RockIcon.Favorite.vector(), "Favourites", "Repositories pinned inside GitHub Rock", { activeLibraryRoute = ProfileLibrarySection.Favourites.route }),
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
            if (mode == AppMode.Connected) "Logout" else "Exit ${mode.name.lowercase()}",
            if (mode == AppMode.Connected) "Sign out safely from this device" else "Close the current ${mode.name.lowercase()} session",
            { showLogoutSheet = true },
            destructive = true
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = RockSpacing.screen,
            end = RockSpacing.screen,
            top = RockSpacing.lg,
            bottom = RockSpacing.xxl + RockSpacing.xxs
        ),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
    ) {
        item {
            RockReveal(0) {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                        Box(Modifier.size(width = 28.dp, height = 6.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)))
                        Text("GITHUB ROCK", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                    Text("Profile", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.ExtraBold)
                    Text("Your account, libraries and app preferences.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        item { RockReveal(1) { CompactProfileCard(displayedProfile, mode, openFullProfile, onOpenRepositories, onOpenFollowers, onOpenFollowing) } }
        if (explorerState.loading) {
            item { RockReveal(2) { Row(Modifier.fillMaxWidth().padding(vertical = RockSpacing.xxs), horizontalArrangement = Arrangement.Center) { CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp) } } }
        }
        explorerState.error?.let { message ->
            item { RockReveal(2) { Surface(Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.errorContainer) { Text(message, Modifier.padding(RockSpacing.md), color = MaterialTheme.colorScheme.onErrorContainer) } } }
        }
        item { RockReveal(2) { ProfileMenuGroup("Library", libraryItems) } }
        item { RockReveal(3) { ProfileMenuGroup("Updates", updateItems) } }
        item { RockReveal(4) { ProfileMenuGroup("App", appItems) } }
        item { RockReveal(5) { ProfileMenuGroup("Account", accountItems) } }
    }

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
private fun CompactProfileCard(
    profile: GitHubUser?,
    mode: AppMode,
    onClick: (() -> Unit)?,
    onOpenRepositories: () -> Unit,
    onOpenFollowers: () -> Unit,
    onOpenFollowing: () -> Unit
) {
    val gradient = Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.secondaryContainer
        )
    )
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(36.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .28f)),
        shadowElevation = 4.dp
    ) {
        Box(Modifier.background(gradient)) {
            Box(
                Modifier.size(150.dp).align(Alignment.TopEnd)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = .14f), CircleShape)
            )
            Box(
                Modifier.size(92.dp).align(Alignment.BottomStart)
                    .background(MaterialTheme.colorScheme.tertiary.copy(alpha = .16f), CircleShape)
            )
            Column(
                Modifier.padding(RockSpacing.lg),
                verticalArrangement = Arrangement.spacedBy(RockSpacing.lg)
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        Modifier.size(96.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(3.dp, MaterialTheme.colorScheme.primary)
                    ) {
                        if (!profile?.avatarUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = profile?.avatarUrl,
                                contentDescription = "${profile?.login} avatar",
                                modifier = Modifier.size(96.dp).clip(CircleShape)
                            )
                        } else {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    profile?.login?.take(2)?.uppercase(Locale.getDefault()) ?: "GR",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary) {
                            Text(
                                mode.name.uppercase(Locale.getDefault()),
                                modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 3.dp),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                        Text(
                            profile?.name ?: profile?.login ?: "GitHub Rock",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            profile?.login?.let { "@$it" } ?: mode.name,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                profile?.bio?.takeIf(String::isNotBlank)?.let { bio ->
                    Text(
                        bio,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    CompactProfileMetric(profile?.publicRepos ?: 0, "Repos", Modifier.weight(1f), onOpenRepositories)
                    CompactProfileMetric(profile?.followers ?: 0, "Followers", Modifier.weight(1f), onOpenFollowers)
                    CompactProfileMetric(profile?.following ?: 0, "Following", Modifier.weight(1f), onOpenFollowing)
                }
            }
        }
    }
}

@Composable
private fun CompactProfileMetric(value: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .72f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = RockSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) {
            Text(value.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun MetricDivider() {
    Box(Modifier.width(1.dp).height(36.dp).background(MaterialTheme.colorScheme.outlineVariant))
}

@Composable
private fun ProfileMenuGroup(title: String, items: List<ProfileMenuItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Box(Modifier.size(width = 5.dp, height = 22.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50)))
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
        }
        items.chunked(2).forEach { rowItems ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                rowItems.forEach { item ->
                    ProfileMenuRow(item, Modifier.weight(1f))
                }
                if (rowItems.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ProfileMenuRow(item: ProfileMenuItem, modifier: Modifier = Modifier) {
    val accent = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    val iconTint = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    val iconBackground = if (item.destructive) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer
    }
    Surface(
        onClick = item.onClick,
        modifier = modifier.height(132.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            1.dp,
            if (item.destructive) MaterialTheme.colorScheme.error.copy(alpha = .35f)
            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f)
        ),
        shadowElevation = 1.dp
    ) {
        Column(
            Modifier.padding(RockSpacing.md),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(46.dp), shape = RoundedCornerShape(16.dp), color = iconBackground) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(item.icon, contentDescription = null, tint = iconTint)
                    }
                }
                if (!item.destructive) {
                    Surface(Modifier.size(28.dp), shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                RockIcon.ChevronRight.vector(),
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                Text(item.title, color = accent, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    item.subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
