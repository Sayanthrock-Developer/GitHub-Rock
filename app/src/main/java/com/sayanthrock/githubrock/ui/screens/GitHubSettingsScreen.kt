package com.sayanthrock.githubrock.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.auth.GitHubAppConfig
import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockDropSwitch
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset
import com.sayanthrock.githubrock.ui.theme.LocalObsidianBlueprint
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import java.util.Locale
import kotlinx.coroutines.launch

private data class SettingsEntry(
    val moduleCode: String,
    val moduleTitle: String,
    val icon: RockIcon,
    val title: String,
    val subtitle: String,
    val keywords: String = "",
    val badge: String? = null,
    val onClick: () -> Unit
)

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
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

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
    fun showUndoSnackbar(label: String, onUndo: () -> Unit) {
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = label,
                actionLabel = tr("Undo"),
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                onUndo()
            }
        }
    }

    var showBuildSettings by remember { mutableStateOf(false) }
    var showEnterpriseInstallations by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    // Modules 01 and 02 stay expanded by default so account and App customization
    // are immediately reachable without hiding primary controls behind taps.
    var identityExpanded by rememberSaveable { mutableStateOf(true) }
    var opticsExpanded by rememberSaveable { mutableStateOf(true) }
    var signalsExpanded by rememberSaveable { mutableStateOf(false) }
    var runtimeExpanded by rememberSaveable { mutableStateOf(false) }
    var securityExpanded by rememberSaveable { mutableStateOf(false) }

    if (showEnterpriseInstallations) {
        EnterpriseInstallationsScreen(
            onBack = { showEnterpriseInstallations = false },
            onOpenGitHubUrl = onOpenGitHubUrl
        )
        return
    }

    val batteryUnrestricted = remember(notificationState) {
        NotificationPermission.isIgnoringBatteryOptimizations(context)
    }

    val identityEntries = listOf(
        SettingsEntry("01", "Identity & Forges", RockIcon.Person, "Profile", profile?.let { "${it.name ?: it.login} · @${it.login}" } ?: "Sign in to load your GitHub profile", "profile user name") {
            profile?.login?.let(onOpenProfile) ?: onOpenAccounts()
        },
        SettingsEntry("01", "Identity & Forges", RockIcon.AccountCircle, "Profile fields", profileSummary(profile), "bio location website social fields") {
            profile?.htmlUrl?.takeIf(String::isNotBlank)?.let(onOpenGitHubUrl) ?: onOpenAccounts()
        },
        SettingsEntry("01", "Identity & Forges", RockIcon.Person, "Email", profile?.email ?: "Manage email addresses on GitHub", "email address commit", badge = "WEB") {
            onOpenGitHubUrl("https://github.com/settings/emails")
        },
        SettingsEntry("01", "Identity & Forges", RockIcon.AccountCircle, "Connected GitHub accounts", "Add, switch, and remove signed-in identities", "accounts multiple switch login sign out") {
            onOpenAccounts()
        },
        SettingsEntry("01", "Identity & Forges", RockIcon.AccountCircle, "Forge Connections", "Codeberg, Gitea and Forgejo tokens, per host", "forge codeberg gitea forgejo token host") {
            onOpenForgeConnections()
        },
        SettingsEntry("01", "Identity & Forges", RockIcon.Repositories, "Custom properties", "Organization repository metadata: properties, values and search", "organization org metadata properties") {
            onOpenCustomProperties()
        },
        SettingsEntry("01", "Identity & Forges", RockIcon.PrivacyTip, "GitHub privacy settings", "Open supported GitHub privacy controls", "privacy visibility", badge = "WEB") {
            onOpenGitHubUrl("https://github.com/settings/profile")
        }
    )

    val opticsEntries = listOf(
        SettingsEntry("02", "Surface & Optics", RockIcon.Palette, "App customization", "Theme, Obsidian Blueprint, Liquid Glass, accents, fonts & scaling", "theme obsidian blueprint liquid glass accent color font scale dark light") {
            onOpenAppearance()
        },
        SettingsEntry("02", "Surface & Optics", RockIcon.ViewCompact, "Navigation bar", "Customize the floating navigation bar style and presentation", "navigation bar capsule tab bar") {
            onOpenNavigationBar()
        }
    )

    val signalsEntries = listOf(
        SettingsEntry("03", "Signals & Workflows", RockIcon.Notifications, "GitHub notifications", "Manage inbox, alerts, and notification preferences in-app", "notifications alerts inbox preferences") {
            onOpenNotifications()
        },
        SettingsEntry("03", "Signals & Workflows", RockIcon.Builds, "Builds & Actions", "Workflow preview, job details, status colors, controls, and repository selection", "builds actions workflow ci jobs graph") {
            showBuildSettings = true
        }
    )

    val runtimeEntries = listOf(
        SettingsEntry("04", "Runtime & Storage", RockIcon.Tune, "Translator", "Free translation model, target language and auto-translate", "translator translate language auto") {
            onOpenTranslator()
        },
        SettingsEntry("04", "Runtime & Storage", RockIcon.Downloads, "Advanced Installer", "Standard, Shizuku, Sui or third-party installation", "installer shizuku sui apk root") {
            onOpenAdvancedInstaller()
        },
        SettingsEntry("04", "Runtime & Storage", RockIcon.CloudDownload, "Downloads & library", "Downloaded releases, artifacts, and APKs", "downloads library apk files storage") {
            onOpenDownloads()
        }
    )

    val securityEntries = buildList {
        add(SettingsEntry("05", "Security, Backup & About", RockIcon.Security, "Authentication & sessions", "Manage GitHub sessions and authorized access", "security 2fa sessions auth", badge = "WEB") {
            onOpenGitHubUrl("https://github.com/settings/security")
        })
        GitHubAppConfig.reviewAccessUrl?.let { reviewUrl ->
            add(SettingsEntry("05", "Security, Backup & About", RockIcon.Security, "Review app access", "Review or revoke GitHub Rock access on GitHub", "oauth revoke permissions review access", badge = "WEB") {
                onOpenGitHubUrl(reviewUrl)
            })
        }
        add(SettingsEntry("05", "Security, Backup & About", RockIcon.Security, "Organization access", "Grant organization access on GitHub", "organization grant access", badge = "WEB") {
            onOpenGitHubUrl(GitHubAppConfig.organizationAccessUrl)
        })
        add(SettingsEntry("05", "Security, Backup & About", RockIcon.Security, "Install app on organizations", "Install or manage Sayanth Rock Mobile on your account and organizations", "install app github app org", badge = "WEB") {
            onOpenGitHubUrl(GitHubAppConfig.installUrl)
        })
        add(SettingsEntry("05", "Security, Backup & About", RockIcon.Security, "Enterprise & app installations", "Your installations and repositories, plus a read-only enterprise check", "enterprise installations") {
            showEnterpriseInstallations = true
        })
        add(SettingsEntry("05", "Security, Backup & About", RockIcon.Lock, "Re-authentication", "Manage two-factor authentication and sessions on GitHub", "2fa password passkey re-authentication", badge = "WEB") {
            onOpenGitHubUrl("https://github.com/settings/security")
        })
        add(SettingsEntry("05", "Security, Backup & About", RockIcon.Info, "GitHub Rock", "Version, clear cache, logs, bug reports, and licenses", "about version cache logs licenses backup json") {
            onOpenAbout()
        })
    }

    val allEntries = identityEntries + opticsEntries + signalsEntries + runtimeEntries + securityEntries
    val query = searchQuery.trim().lowercase(Locale.ROOT)
    val matchingEntries = if (query.isEmpty()) emptyList() else {
        allEntries.filter { entry ->
            "${entry.moduleTitle} ${entry.title} ${entry.subtitle} ${entry.keywords}"
                .lowercase(Locale.ROOT)
                .contains(query)
        }
    }
    val matchesSeparateSwitch = query.length >= 2 &&
        listOf("separate", "my", "public", "repositories", "home", "feed", "split", "owned")
            .any { it.contains(query) || query.contains(it) }
    val matchesNotifSwitch = query.length >= 2 &&
        listOf("notification", "notifications", "alerts", "notify", "battery", "quiet")
            .any { it.contains(query) || query.contains(it) }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    val topHeaderPadding = with(density) { headerHeightPx.toDp() }.coerceAtLeast(74.dp)
    val bottomInset = LocalNavigationBottomInset.current
    val scrollOffsetPx = {
        if (listState.firstVisibleItemIndex > 0) 240f
        else listState.firstVisibleItemScrollOffset.toFloat()
    }

    val notifBlocked = appNotificationsEnabled && notificationState != NotificationPermission.State.ALLOWED

    Box(Modifier.fillMaxSize()) {
        RockProgressiveBlurHeaderBox(
            scrollOffsetPx = scrollOffsetPx,
            headerContent = {
                RockFloatingHeaderBar(
                    title = tr("Settings"),
                    eyebrow = tr("COMMAND INDEX · 01–05"),
                    subtitle = tr("Account settings"),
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
                            bottom = RockSpacing.md + bottomInset + 56.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                    ) {
                        // Intent-aware command / search bar
                        item {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(RockRadius.pill),
                                leadingIcon = {
                                    Icon(
                                        RockIcon.Search.vector(),
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                },
                                trailingIcon = {
                                    if (searchQuery.isNotEmpty()) {
                                        IconButton(onClick = { searchQuery = "" }) {
                                            Icon(RockIcon.Close.vector(), contentDescription = tr("Clear search"), modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                placeholder = {
                                    Text(
                                        tr("Search settings (obsidian, shizuku, forge, backup…)"),
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                )
                            )
                        }

                        if (query.isNotEmpty()) {
                            // Live filtered command results with inline toggles
                            item {
                                Text(
                                    "${matchingEntries.size + (if (matchesSeparateSwitch) 1 else 0) + (if (matchesNotifSwitch) 1 else 0)} RESULTS",
                                    modifier = Modifier.padding(horizontal = RockSpacing.xxs),
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (matchingEntries.isEmpty() && !matchesSeparateSwitch && !matchesNotifSwitch) {
                                item {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(RockRadius.lg),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = settingsCardBorder()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(RockSpacing.lg),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                                        ) {
                                            Text(tr("No matching settings"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                tr("Try keywords like obsidian, shizuku, forge, battery, or backup."),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            TextButton(onClick = { searchQuery = "" }) {
                                                Text(tr("Clear search"))
                                            }
                                        }
                                    }
                                }
                            } else {
                                item {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(RockRadius.lg),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = settingsCardBorder()
                                    ) {
                                        Column {
                                            var renderedAny = false
                                            if (matchesSeparateSwitch) {
                                                SettingsToggleRow(
                                                    title = tr("Separate My and Public repositories"),
                                                    subtitle = tr("On: My shows only your repositories and Public shows only other people's."),
                                                    checked = separateMyPublic,
                                                    onCheckedChange = { next ->
                                                        val prev = separateMyPublic
                                                        homeScopeViewModel.setSeparateMyPublic(next)
                                                        showUndoSnackbar(tr(if (next) "My & Public separated" else "Combined repository list")) {
                                                            homeScopeViewModel.setSeparateMyPublic(prev)
                                                        }
                                                    }
                                                )
                                                renderedAny = true
                                            }
                                            if (matchesNotifSwitch) {
                                                if (renderedAny) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                SettingsToggleRow(
                                                    title = tr("App notifications"),
                                                    subtitle = tr("Notify this device about new GitHub notifications (~15m checks)"),
                                                    checked = appNotificationsEnabled && !notifBlocked,
                                                    onCheckedChange = { enabled ->
                                                        if (!enabled) {
                                                            pendingNotificationEnable = false
                                                            notificationSettingsViewModel.setEnabled(false)
                                                            showUndoSnackbar(tr("App notifications paused")) {
                                                                if (notificationState == NotificationPermission.State.ALLOWED) {
                                                                    notificationSettingsViewModel.setEnabled(true)
                                                                }
                                                            }
                                                        } else if (notificationState == NotificationPermission.State.ALLOWED) {
                                                            notificationSettingsViewModel.setEnabled(true)
                                                        } else {
                                                            requestNotifications()
                                                        }
                                                    }
                                                )
                                                renderedAny = true
                                            }
                                            matchingEntries.forEachIndexed { index, entry ->
                                                if (renderedAny || index > 0) {
                                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                                }
                                                DirectorySettingRow(entry = entry, showModuleTag = true)
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            // Honest System Trust & Sync Strip
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                                ) {
                                    TrustStatusTile(
                                        label = tr("Alerts"),
                                        value = when {
                                            notifBlocked -> tr("Blocked")
                                            appNotificationsEnabled -> tr("Active")
                                            else -> tr("Paused")
                                        },
                                        dotColor = when {
                                            notifBlocked -> MaterialTheme.colorScheme.error
                                            appNotificationsEnabled -> MaterialTheme.colorScheme.tertiary
                                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.weight(1f),
                                        onClick = onOpenNotifications
                                    )
                                    TrustStatusTile(
                                        label = tr("Sync"),
                                        value = if (batteryUnrestricted) tr("~15m OK") else tr("Battery opt."),
                                        dotColor = if (batteryUnrestricted) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.weight(1f),
                                        onClick = { NotificationPermission.openBatterySettings(context) }
                                    )
                                    TrustStatusTile(
                                        label = tr("Account"),
                                        value = profile?.login?.let { "@$it" } ?: tr("Guest"),
                                        dotColor = if (profile != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f),
                                        onClick = onOpenAccounts
                                    )
                                }
                            }

                            // Real Android permission warning when blocked
                            if (notifBlocked) {
                                item {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(RockRadius.md),
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                                        ) {
                                            Text(
                                                tr("Android is blocking notifications for GitHub Rock, so none will arrive."),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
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
                                                    ),
                                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Quick Controls Bento Matrix (thumb-level reversible switches)
                            item {
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(RockRadius.lg),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = settingsCardBorder()
                                ) {
                                    Column {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = RockSpacing.md, vertical = RockSpacing.xs),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                tr("QUICK CONTROLS"),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                tr("UNDO-SAFE"),
                                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        SettingsToggleRow(
                                            title = tr("Separate My and Public repositories"),
                                            subtitle = tr("On: My shows only your repositories and Public shows only other people's. Off: one combined list."),
                                            checked = separateMyPublic,
                                            onCheckedChange = { next ->
                                                val prev = separateMyPublic
                                                homeScopeViewModel.setSeparateMyPublic(next)
                                                showUndoSnackbar(tr(if (next) "My & Public separated" else "Combined repository list")) {
                                                    homeScopeViewModel.setSeparateMyPublic(prev)
                                                }
                                            }
                                        )
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        SettingsToggleRow(
                                            title = tr("App notifications"),
                                            subtitle = tr("Notify this device about new GitHub notifications"),
                                            checked = appNotificationsEnabled && !notifBlocked,
                                            onCheckedChange = { enabled ->
                                                if (!enabled) {
                                                    pendingNotificationEnable = false
                                                    notificationSettingsViewModel.setEnabled(false)
                                                    showUndoSnackbar(tr("App notifications paused")) {
                                                        if (notificationState == NotificationPermission.State.ALLOWED) {
                                                            notificationSettingsViewModel.setEnabled(true)
                                                        }
                                                    }
                                                } else if (notificationState == NotificationPermission.State.ALLOWED) {
                                                    notificationSettingsViewModel.setEnabled(true)
                                                } else {
                                                    requestNotifications()
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            // Module 01: Identity & Forges
                            item {
                                SettingsModuleCard(
                                    code = "01",
                                    title = tr("Identity & Forges"),
                                    subtitle = tr("Profile, emails, connected accounts, Forgejo & privacy"),
                                    count = identityEntries.size,
                                    expanded = identityExpanded,
                                    onToggle = { identityExpanded = !identityExpanded }
                                ) {
                                    identityEntries.forEachIndexed { index, entry ->
                                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        DirectorySettingRow(entry)
                                    }
                                }
                            }

                            // Module 02: Surface & Optics (expanded by default)
                            item {
                                SettingsModuleCard(
                                    code = "02",
                                    title = tr("Surface & Optics"),
                                    subtitle = tr("Design styles, Obsidian Blueprint, Liquid Glass & nav bar"),
                                    count = opticsEntries.size,
                                    expanded = opticsExpanded,
                                    onToggle = { opticsExpanded = !opticsExpanded }
                                ) {
                                    opticsEntries.forEachIndexed { index, entry ->
                                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        DirectorySettingRow(entry)
                                    }
                                }
                            }

                            // Module 03: Signals & Workflows
                            item {
                                SettingsModuleCard(
                                    code = "03",
                                    title = tr("Signals & Workflows"),
                                    subtitle = tr("Notification inbox, 15m sync & Builds/Actions"),
                                    count = signalsEntries.size,
                                    expanded = signalsExpanded,
                                    onToggle = { signalsExpanded = !signalsExpanded }
                                ) {
                                    signalsEntries.forEachIndexed { index, entry ->
                                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        DirectorySettingRow(entry)
                                    }
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(tr("Background checks"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            tr("GitHub Rock checks about every 15 minutes in the background (Android minimum). It is not instant push: Android battery saving can delay it. GitHub notification checks use your signed-in account and its API limits."),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (batteryUnrestricted) {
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

                            // Module 04: Runtime & Storage
                            item {
                                SettingsModuleCard(
                                    code = "04",
                                    title = tr("Runtime & Storage"),
                                    subtitle = tr("Translator, Shizuku/Sui installer & downloads"),
                                    count = runtimeEntries.size,
                                    expanded = runtimeExpanded,
                                    onToggle = { runtimeExpanded = !runtimeExpanded }
                                ) {
                                    runtimeEntries.forEachIndexed { index, entry ->
                                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        DirectorySettingRow(entry)
                                    }
                                }
                            }

                            // Module 05: Security, Backup & About
                            item {
                                SettingsModuleCard(
                                    code = "05",
                                    title = tr("Security, Backup & About"),
                                    subtitle = tr("Sessions, 2FA, OAuth access, JSON backup & app info"),
                                    count = securityEntries.size + 2,
                                    expanded = securityExpanded,
                                    onToggle = { securityExpanded = !securityExpanded }
                                ) {
                                    securityEntries.forEachIndexed { index, entry ->
                                        if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                                        DirectorySettingRow(entry)
                                    }
                                    SettingsBackupRows()
                                }
                            }

                            // Selected account footer card (honest multi-account sign-out note)
                            item {
                                Surface(
                                    onClick = onOpenAccounts,
                                    modifier = Modifier.fillMaxWidth().rockPressScale(),
                                    shape = RoundedCornerShape(RockRadius.lg),
                                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                                    border = settingsCardBorder()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(RockSpacing.md),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                            Text(tr("Selected account"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                profile?.let { "@${it.login}" } ?: tr("No authenticated account"),
                                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Text(
                                                tr("Account sign-out is managed from the account switcher so other connected accounts can remain signed in."),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(RockRadius.pill),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                tr("Accounts"),
                                                modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = 6.dp),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        )

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = RockSpacing.md, vertical = bottomInset + RockSpacing.xs)
        )
    }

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
private fun settingsCardBorder(): BorderStroke {
    val isBlueprint = LocalObsidianBlueprint.current
    val alpha = if (isBlueprint) 0.85f else 0.45f
    return BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = alpha))
}

@Composable
private fun TrustStatusTile(
    label: String,
    value: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 58.dp).rockPressScale(),
        shape = RoundedCornerShape(RockRadius.md),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = settingsCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(Modifier.size(7.dp).clip(CircleShape).background(dotColor))
                Text(
                    label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                value,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RockDropSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun SettingsModuleCard(
    code: String,
    title: String,
    subtitle: String,
    count: Int,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = settingsCardBorder()
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
            ) {
                Text(
                    code,
                    modifier = Modifier.width(24.dp),
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    "%02d".format(Locale.ROOT, count),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Icon(
                    if (expanded) RockIcon.ExpandLess.vector() else RockIcon.ExpandMore.vector(),
                    contentDescription = tr(if (expanded) "Collapse $title" else "Expand $title"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
                    content()
                }
            }
        }
    }
}

@Composable
private fun DirectorySettingRow(
    entry: SettingsEntry,
    showModuleTag: Boolean = false
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clickable(role = Role.Button, onClick = entry.onClick)
            .padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            modifier = Modifier.size(34.dp),
            shape = RoundedCornerShape(RockRadius.sm),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    entry.icon.vector(),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tr(entry.title), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(
                if (showModuleTag) "${entry.moduleCode} · ${tr(entry.subtitle)}" else tr(entry.subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        val badge = entry.badge
        if (badge != null) {
            Surface(
                shape = RoundedCornerShape(RockRadius.pill),
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) {
                Text(
                    badge,
                    modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = 2.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.primary
                )
            }
        } else {
            Icon(
                RockIcon.ChevronRight.vector(),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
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
            Text(tr(title), fontWeight = FontWeight.SemiBold)
            Text(tr(subtitle), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        RockDropSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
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
