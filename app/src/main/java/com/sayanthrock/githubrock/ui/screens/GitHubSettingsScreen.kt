package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.notifications.NotificationPermission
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.data.auth.GitHubAppConfig
import java.util.Locale
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardSectionHeader
import com.sayanthrock.githubrock.ui.components.StandardSettingsDivider
import com.sayanthrock.githubrock.ui.components.StandardSettingsGroup
import com.sayanthrock.githubrock.ui.components.StandardSettingsRow
import com.sayanthrock.githubrock.ui.components.rockTopAppBarColors
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockDropSwitch
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import com.sayanthrock.githubrock.ui.theme.RockSpacing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GitHubSettingsScreen(
    profile: GitHubUser?,
    onOpenProfile: (String) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenAppearance: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenAbout: () -> Unit,
    onOpenGitHubUrl: (String) -> Unit,
    onBack: () -> Unit,
    onOpenNotifications: () -> Unit = {},
    onOpenForgeConnections: () -> Unit = {},
    onOpenAdvancedInstaller: () -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onOpenDiagnostics: () -> Unit = {},
    onOpenCustomProperties: () -> Unit = {},
    onOpenTranslator: () -> Unit = {},
    onOpenNavigationBar: () -> Unit = onOpenAppearance,
    appearanceViewModel: AppearanceViewModel = hiltViewModel(),
    notificationSettingsViewModel: NotificationSettingsViewModel = hiltViewModel(),
    homeScopeViewModel: HomeRepositoryScopeViewModel = hiltViewModel()
) {
    val separateMyPublic by homeScopeViewModel.separateMyPublic.collectAsStateWithLifecycle()
    val appearance by appearanceViewModel.state.collectAsStateWithLifecycle()
    val appNotificationsEnabled by notificationSettingsViewModel.enabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Real Android state behind the switch: runtime permission plus the
    // app-level system toggle. The saved preference alone must not claim
    // notifications are on while Android blocks every one of them.
    var notificationState by remember { mutableStateOf(NotificationPermission.state(context)) }
    var notificationDeniedInSession by rememberSaveable { mutableStateOf(false) }
    var pendingNotificationEnable by rememberSaveable { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notificationDeniedInSession = true
        notificationState = NotificationPermission.state(context)
        if (granted && notificationState == NotificationPermission.State.ALLOWED) {
            pendingNotificationEnable = false
            notificationSettingsViewModel.setEnabled(true)
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationState = NotificationPermission.state(context)
        if (pendingNotificationEnable && notificationState == NotificationPermission.State.ALLOWED) {
            pendingNotificationEnable = false
            notificationSettingsViewModel.setEnabled(true)
        }
    }
    val notificationAction = NotificationPermission.decideAction(
        state = notificationState,
        deniedInSession = notificationDeniedInSession,
        showRationale = NotificationPermission.showRationale(context)
    )
    fun requestNotifications() {
        pendingNotificationEnable = true
        when (notificationAction) {
            NotificationPermission.Action.REQUEST_PERMISSION ->
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            NotificationPermission.Action.OPEN_SETTINGS ->
                NotificationPermission.openSettings(context)
            NotificationPermission.Action.NONE -> {
                pendingNotificationEnable = false
                notificationSettingsViewModel.setEnabled(true)
            }
        }
    }
    var showBuildSettings by remember { mutableStateOf(false) }
    var showEnterpriseInstallations by remember { mutableStateOf(false) }

    if (showEnterpriseInstallations) {
        EnterpriseInstallationsScreen(
            onBack = { showEnterpriseInstallations = false },
            onOpenGitHubUrl = onOpenGitHubUrl
        )
        return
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
                title = tr("Settings"),
                eyebrow = tr("PREFERENCES · 2027"),
                subtitle = tr("Account, customization, motion & security"),
                scrollOffsetPx = scrollOffsetPx,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() },
                leading = {
                    Surface(
                        onClick = onBack,
                        modifier = Modifier.size(44.dp),
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(RockIcon.Back.vector(), contentDescription = tr("Back"), modifier = Modifier.size(20.dp))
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
                        bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current
                    ),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.md)
                ) {
                    item { ProfileHeader(profile = profile, onOpen = { profile?.login?.let(onOpenProfile) }) }

            item { StandardSectionHeader("Public Profile") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Person, "Profile", profile?.let { "${it.name ?: it.login} · @${it.login}" } ?: "Sign in to load your GitHub profile") {
                        profile?.login?.let(onOpenProfile)
                    }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.AccountCircle, "Profile fields", profileSummary(profile)) {
                        profile?.htmlUrl?.takeIf(String::isNotBlank)?.let(onOpenGitHubUrl)
                    }
                }
            }

            item { StandardSectionHeader("Account") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.AccountCircle, "Username", profile?.let { "@${it.login}" } ?: "Not signed in") { profile?.login?.let(onOpenProfile) }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Person, "Email", profile?.email ?: "Manage email addresses on GitHub") { onOpenGitHubUrl("https://github.com/settings/emails") }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Settings, "Connected GitHub accounts", "Add, switch, and remove accounts") { onOpenAccounts() }
                }
            }

            item { StandardSectionHeader("Home") }
            item {
                StandardSettingsGroup {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tr("Separate My and Public repositories"), fontWeight = FontWeight.SemiBold)
                            Text(
                                tr("On: My shows only your repositories and Public shows only other people's. Off: one combined list."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        RockDropSwitch(
                            checked = separateMyPublic,
                            onCheckedChange = homeScopeViewModel::setSeparateMyPublic
                        )
                    }
                }
            }

            item { StandardSectionHeader("Organization") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Repositories, "Custom properties", "Organization repository metadata: properties, values and search") { onOpenCustomProperties() }
                }
            }

            item { StandardSectionHeader("Accounts") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.AccountCircle, "Multiple GitHub accounts", "Manage signed-in identities and active account") { onOpenAccounts() }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.AccountCircle, "Forge Connections", "Codeberg, Gitea and Forgejo tokens, per host") { onOpenForgeConnections() }
                }
            }

            item { StandardSectionHeader("Builds & Actions") }
            item {
                StandardSettingsGroup {
                    SettingsRow(
                        RockIcon.Builds,
                        "Builds & Actions",
                        "Workflow preview, job details, status colors, controls, and repository selection"
                    ) { showBuildSettings = true }
                }
            }

            item { StandardSectionHeader("Privacy") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.PrivacyTip, "GitHub privacy settings", "Open supported GitHub privacy controls") {
                        onOpenGitHubUrl("https://github.com/settings/profile")
                    }
                }
            }

            item { StandardSectionHeader("Notifications") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Notifications, "GitHub notifications", "Open notifications and notification preferences") {
                        onOpenNotifications()
                    }
                    StandardSettingsDivider()
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(tr("App notifications"), fontWeight = FontWeight.SemiBold)
                            Text(tr("Notify this device about new GitHub notifications"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        RockDropSwitch(checked = appNotificationsEnabled, onCheckedChange = { enabled ->
                            if (!enabled) {
                                pendingNotificationEnable = false
                                notificationSettingsViewModel.setEnabled(false)
                            } else if (notificationState == NotificationPermission.State.ALLOWED) {
                                notificationSettingsViewModel.setEnabled(true)
                            } else {
                                // Do not save "on" yet: Android would block
                                // every notification. Ask first; the result
                                // (or returning from system settings) turns
                                // the preference on for real.
                                requestNotifications()
                            }
                        })
                    }
                    if (appNotificationsEnabled && notificationState != NotificationPermission.State.ALLOWED) {
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                tr("Android is blocking notifications for GitHub Rock, so none will arrive."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { requestNotifications() }) {
                                Text(
                                    tr(
                                        if (notificationAction == NotificationPermission.Action.OPEN_SETTINGS) {
                                            "Open settings"
                                        } else {
                                            "Allow"
                                        }
                                    )
                                )
                            }
                        }
                    }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Notifications, "Notification preferences", "Manage app notifications, alerts, and announcements in-app") {
                        onOpenNotifications()
                    }
                    StandardSettingsDivider()
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(tr("Background checks"), fontWeight = FontWeight.SemiBold)
                        Text(
                            tr("GitHub Rock checks about every 15 minutes in the background (Android minimum). It is not instant push: Android battery saving can delay it. GitHub notification checks use your signed-in account and its API limits."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (NotificationPermission.isIgnoringBatteryOptimizations(context)) {
                            Text(
                                tr("Battery optimisation is off for GitHub Rock, so background checks can run on time."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            TextButton(onClick = { NotificationPermission.openBatterySettings(context) }) {
                                Text(tr("Open battery settings"))
                            }
                        }
                    }
                }
            }

            item { StandardSectionHeader("Security") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Security, "Authentication & sessions", "Manage GitHub sessions and authorized access") {
                        onOpenGitHubUrl("https://github.com/settings/security")
                    }
                    GitHubAppConfig.reviewAccessUrl?.let { reviewUrl ->
                        StandardSettingsDivider()
                        SettingsRow(RockIcon.Security, "Review app access", "Review or revoke GitHub Rock access on GitHub") {
                            onOpenGitHubUrl(reviewUrl)
                        }
                    }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Security, "Organization access", "Grant organization access (for example Sayanthrock-Developer) on GitHub") {
                        onOpenGitHubUrl(GitHubAppConfig.organizationAccessUrl)
                    }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Security, "Install app on organizations", "Install or manage Sayanth Rock Mobile on your account and organizations") {
                        onOpenGitHubUrl(GitHubAppConfig.installUrl)
                    }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Security, "Enterprise & app installations", "Your installations and repositories, plus a read-only enterprise check") {
                        showEnterpriseInstallations = true
                    }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Lock, "Re-authentication", "Manage two-factor authentication and sessions on GitHub") { onOpenGitHubUrl("https://github.com/settings/security") }
                }
            }

            item { StandardSectionHeader("Customization") }
            item {
                StandardSettingsGroup {
                    SettingsRow(
                        RockIcon.Palette,
                        "App customization",
                        "Personalize theme, accent colors, surfaces, shapes, typography, display, and navigation"
                    ) { onOpenAppearance() }
                }
            }

            item { StandardSectionHeader("Translator") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Settings, "Translator", "Free translation model, target language and auto-translate") { onOpenTranslator() }
                }
            }

            item { StandardSectionHeader("Navigation") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.ViewCompact, "Navigation bar", "Customize the navigation bar style and presentation") { onOpenNavigationBar() }
                }
            }

            item { StandardSectionHeader("Data & Storage") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.CloudDownload, "Downloads & library", "Downloaded releases, artifacts, and APKs") { onOpenDownloads() }
                    SettingsBackupRows()
                }
            }

            item { StandardSectionHeader("Installation") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Downloads, "Advanced Installer", "Standard, Shizuku, Sui or third-party installation") { onOpenAdvancedInstaller() }
                }
            }

            item { StandardSectionHeader("About") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Info, "GitHub Rock", "Version, clear cache, logs, bug reports, and licenses") { onOpenAbout() }
                }
            }

            item { StandardSectionHeader("Sign Out") }
            item {
                GlassCard(onClick = onOpenAccounts) {
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                        Text(tr("Selected account"), fontWeight = FontWeight.Bold)
                        Text(profile?.let { "@${it.login}" } ?: "No authenticated account", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(tr("Account sign-out is managed from the account switcher so other connected accounts can remain signed in."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(RockIcon.ChevronRight.vector(), null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.size(RockSpacing.xxs))
                            Text(tr("Open Accounts"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
                }
            }
        }
    )

    if (showBuildSettings) {
        BuildSettingsDialog(
            workflowPreview = appearance.workflowPreview,
            workflowStepDetails = appearance.workflowStepDetails,
            statusColors = appearance.statusColors,
            actionsControls = appearance.actionsControls,
            repositoryManager = appearance.repositoryManager,
            fileTools = appearance.fileTools,
            compactCards = appearance.compactCards,
            onWorkflowPreview = appearanceViewModel::setWorkflowPreview,
            onWorkflowStepDetails = appearanceViewModel::setWorkflowStepDetails,
            onStatusColors = appearanceViewModel::setStatusColors,
            onActionsControls = appearanceViewModel::setActionsControls,
            onRepositoryManager = appearanceViewModel::setRepositoryManager,
            onFileTools = appearanceViewModel::setFileTools,
            onCompactCards = appearanceViewModel::setCompactCards,
            onDismiss = { showBuildSettings = false }
        )
    }
}

@Composable
private fun BuildSettingsDialog(
    workflowPreview: Boolean,
    workflowStepDetails: Boolean,
    statusColors: Boolean,
    actionsControls: Boolean,
    repositoryManager: Boolean,
    fileTools: Boolean,
    compactCards: Boolean,
    onWorkflowPreview: (Boolean) -> Unit,
    onWorkflowStepDetails: (Boolean) -> Unit,
    onStatusColors: (Boolean) -> Unit,
    onActionsControls: (Boolean) -> Unit,
    onRepositoryManager: (Boolean) -> Unit,
    onFileTools: (Boolean) -> Unit,
    onCompactCards: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Builds & Actions")) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                BuildSettingSwitch("Workflow preview", "Show workflow source and health information", workflowPreview, onWorkflowPreview)
                BuildSettingSwitch("Job & step details", "Show jobs and expandable step information", workflowStepDetails, onWorkflowStepDetails)
                BuildSettingSwitch("Status colors", "Use success, failure, and running status accents", statusColors, onStatusColors)
                BuildSettingSwitch("Actions controls", "Allow refresh, dispatch, cancel, and re-run controls", actionsControls, onActionsControls)
                BuildSettingSwitch("Repository manager", "Allow changing the active Builds repository", repositoryManager, onRepositoryManager)
                BuildSettingSwitch("File tools", "Enable workflow file copy and creation tools", fileTools, onFileTools)
                BuildSettingSwitch("Compact build cards", "Reduce spacing in build cards", compactCards, onCompactCards)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Done")) } }
    )
}

@Composable
private fun BuildSettingSwitch(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RockDropSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ProfileHeader(profile: GitHubUser?, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.xl),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
    ) {
        Box(Modifier.background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primaryContainer.copy(alpha = .75f), MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .55f))))) {
            Box(Modifier.align(Alignment.TopEnd).size(130.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary.copy(alpha = .12f)))
            Row(Modifier.fillMaxWidth().padding(RockSpacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Surface(Modifier.size(64.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = .16f), border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = .45f))) {
                    Box(contentAlignment = Alignment.Center) {
                        Text((profile?.login ?: "GR").take(2).uppercase(Locale.ROOT), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Text(tr("ACCOUNT"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(profile?.name ?: "GitHub account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(profile?.let { "@${it.login}" } ?: "Connect a GitHub account", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                    profile?.bio?.takeIf(String::isNotBlank)?.let {
                        Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                Surface(Modifier.size(34.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surface.copy(alpha = .65f)) {
                    Box(contentAlignment = Alignment.Center) { Icon(RockIcon.ChevronRight.vector(), "Open profile", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(19.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SettingsRow(icon: RockIcon, title: String, subtitle: String, onClick: () -> Unit) {
    StandardSettingsRow(icon = icon.vector(), title = title, subtitle = subtitle, onClick = onClick, trailing = {
        Surface(Modifier.size(30.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f)) {
            Box(contentAlignment = Alignment.Center) { Icon(RockIcon.ChevronRight.vector(), "Open $title", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(17.dp)) }
        }
    })
}

private fun profileSummary(profile: GitHubUser?): String = profile?.let {
    listOfNotNull(
        it.name?.takeIf(String::isNotBlank)?.let { value -> "Name: $value" },
        it.bio?.takeIf(String::isNotBlank)?.let { value -> "Bio: $value" },
        it.location?.takeIf(String::isNotBlank)?.let { value -> "Location: $value" },
        it.blog?.takeIf(String::isNotBlank)?.let { value -> "Website: $value" },
        it.twitterUsername?.takeIf(String::isNotBlank)?.let { value -> "X: @$value" }
    ).joinToString(" · ").ifBlank { "No optional profile fields returned" }
} ?: "Sign in to load real GitHub profile data"
