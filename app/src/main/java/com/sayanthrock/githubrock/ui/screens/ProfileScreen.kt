package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.sayanthrock.githubrock.core.security.StoredAccount
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.ProfileExplorerState
import com.sayanthrock.githubrock.ui.components.LogoutConfirmationSheet
import com.sayanthrock.githubrock.ui.components.RockExpressiveHeroCard
import com.sayanthrock.githubrock.ui.components.RockScreenHeroHeader
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.components.StandardSectionHeader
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
    savedAccounts: List<StoredAccount> = emptyList(),
    onQuickSwitchAccount: (String) -> Unit = {},
    onSwitchToGuest: () -> Unit = {}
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
            if (mode == AppMode.Connected) "Logout" else "Exit ${mode.name.lowercase(Locale.ROOT)}",
            if (mode == AppMode.Connected) "Sign out safely from this device" else "Close the current ${mode.name.lowercase(Locale.ROOT)} session",
            { showLogoutSheet = true },
            destructive = true
        )
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = StandardScreenPadding,
        verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
    ) {
        item {
            RockReveal(0) {
                RockScreenHeroHeader(
                    title = tr("Profile"),
                    eyebrow = tr("GITHUB ROCK"),
                    subtitle = tr("Your account, libraries and app preferences.")
                )
            }
        }
        item { RockReveal(1) { CompactProfileCard(displayedProfile, mode, openFullProfile, onOpenRepositories, onOpenFollowers, onOpenFollowing) } }
        val otherSavedAccounts = if (mode == AppMode.Connected) {
            savedAccounts.filterNot { account ->
                displayedProfile?.login != null && account.login.equals(displayedProfile.login, ignoreCase = true)
            }
        } else {
            savedAccounts
        }
        if (otherSavedAccounts.isNotEmpty()) {
            item {
                RockReveal(1) {
                    QuickAccountSwitchCard(
                        guestMode = mode == AppMode.Guest,
                        accounts = otherSavedAccounts,
                        onSelectAccount = onQuickSwitchAccount,
                        onManageAccounts = onOpenAccounts
                    )
                }
            }
        }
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
        val otherCount = savedAccounts.count { account ->
            displayedProfile?.login == null || !account.login.equals(displayedProfile.login, ignoreCase = true)
        }
        LogoutConfirmationSheet(
            displayName = displayedProfile?.name,
            login = displayedProfile?.login,
            avatarUrl = displayedProfile?.avatarUrl,
            connected = mode == AppMode.Connected,
            onDismiss = { showLogoutSheet = false },
            onConfirm = {
                showLogoutSheet = false
                onLogout()
            },
            onSwitchToGuest = if (mode == AppMode.Connected) {
                {
                    showLogoutSheet = false
                    onSwitchToGuest()
                }
            } else null,
            otherSavedAccountsCount = otherCount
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
    RockExpressiveHeroCard(
        contentPadding = PaddingValues(RockSpacing.lg),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.md),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    modifier = Modifier.size(78.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(2.5.dp, MaterialTheme.colorScheme.primary)
                ) {
                    if (!profile?.avatarUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = profile?.avatarUrl,
                            contentDescription = "${profile?.login} avatar",
                            modifier = Modifier.size(78.dp).clip(CircleShape)
                        )
                    } else {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                profile?.login?.take(2)?.uppercase(Locale.ROOT) ?: "GR",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary) {
                        Text(
                            mode.name.uppercase(Locale.ROOT),
                            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            profile?.name ?: profile?.login ?: "GitHub Rock",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            profile?.login?.let { "@$it" } ?: mode.name,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                CompactProfileMetric(profile?.publicRepos ?: 0, "Repos", Modifier.weight(1f), onOpenRepositories)
                CompactProfileMetric(profile?.followers ?: 0, "Followers", Modifier.weight(1f), onOpenFollowers)
                CompactProfileMetric(profile?.following ?: 0, "Following", Modifier.weight(1f), onOpenFollowing)
            }
        }
    }
}

@Composable
private fun CompactProfileMetric(value: Int, label: String, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    Surface(
        onClick = onClick,
        modifier = modifier.rockPressScale(),
        shape = RockShapes.smallCardShape(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = .74f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))
    ) {
        Column(
            modifier = Modifier.padding(vertical = RockSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value.toString(), style = MaterialTheme.typography.titleLarge.tabular, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ProfileMenuGroup(title: String, items: List<ProfileMenuItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        StandardSectionHeader(title = title)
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
    val iconTint = if (item.destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer
    val iconBackground = if (item.destructive) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
    }
    Surface(
        onClick = item.onClick,
        modifier = modifier.heightIn(min = 122.dp).rockPressScale(),
        shape = RockShapes.cardShape(),
        color = rockSurfaceColor(RockSurfaceRole.Card),
        border = if (item.destructive) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = .35f))
        } else {
            rockSurfaceBorder(RockSurfaceRole.Card)
        }
    ) {
        Column(
            Modifier.padding(RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(44.dp), shape = RoundedCornerShape(15.dp), color = iconBackground) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(item.icon, contentDescription = null, tint = iconTint, modifier = Modifier.size(21.dp))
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
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, color = accent, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

@Composable
private fun QuickAccountSwitchCard(
    guestMode: Boolean,
    accounts: List<StoredAccount>,
    onSelectAccount: (String) -> Unit,
    onManageAccounts: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RockShapes.cardShape(),
        color = rockSurfaceColor(RockSurfaceRole.Card),
        border = rockSurfaceBorder(RockSurfaceRole.Card)
    ) {
        Column(
            modifier = Modifier.padding(RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        tr(if (guestMode) "Saved accounts · 1-tap sign in" else "Quick switch account"),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        tr(if (guestMode) "Jump straight back into a saved GitHub session." else "Switch to another signed-in account in one tap."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onManageAccounts) {
                    Text(tr("Manage"))
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                items(accounts, key = { it.id }) { account ->
                    val handle = account.login?.takeIf { it.isNotBlank() } ?: account.id
                    Surface(
                        onClick = { onSelectAccount(account.id) },
                        modifier = Modifier.rockPressScale(),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (!account.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = account.avatarUrl,
                                    contentDescription = "@$handle avatar",
                                    modifier = Modifier.size(24.dp).clip(CircleShape)
                                )
                            } else {
                                Surface(
                                    modifier = Modifier.size(24.dp),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            handle.take(2).uppercase(Locale.ROOT),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                            Text(
                                "@$handle",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
}
