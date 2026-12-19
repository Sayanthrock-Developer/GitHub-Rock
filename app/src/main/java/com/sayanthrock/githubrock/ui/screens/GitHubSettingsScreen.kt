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
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.diagnostics.BugReportHelper
import com.sayanthrock.githubrock.core.model.CreateIssueRequest
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.util.AppCacheManager
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.data.auth.GitHubAppConfig
import java.util.Locale
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardSectionHeader
import com.sayanthrock.githubrock.ui.components.StandardSettingsDivider
import com.sayanthrock.githubrock.ui.components.StandardSettingsGroup
import com.sayanthrock.githubrock.ui.components.StandardSettingsRow
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.RockSpacing

@HiltViewModel
class BugReportViewModel @Inject constructor(
    private val api: GitHubRestApi
) : ViewModel() {
    var submitting by mutableStateOf(false); private set
    var resultMessage by mutableStateOf<String?>(null); private set

    fun submitToGitHub(title: String, body: String) {
        if (title.isBlank()) {
            resultMessage = "Enter a short title for the bug report."
            return
        }
        viewModelScope.launch {
            submitting = true
            runCatching {
                withContext(Dispatchers.IO) {
                    api.createIssue(
                        BugReportHelper.REPOSITORY_OWNER,
                        BugReportHelper.REPOSITORY_NAME,
                        CreateIssueRequest(title = title.trim(), body = body)
                    )
                }
            }.onSuccess { issue ->
                resultMessage = "Submitted GitHub issue #${issue.number}. Thank you!"
            }.onFailure { error ->
                resultMessage = error.message ?: "Could not submit the issue directly. Try opening in browser."
            }
            submitting = false
        }
    }

    fun dismissResult() {
        resultMessage = null
    }
}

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
    onOpenDiagnostics: () -> Unit = {},
    onOpenCustomProperties: () -> Unit = {},
    appearanceViewModel: AppearanceViewModel = hiltViewModel(),
    notificationSettingsViewModel: NotificationSettingsViewModel = hiltViewModel(),
    bugReportViewModel: BugReportViewModel = hiltViewModel()
) {
    val appearance by appearanceViewModel.state.collectAsStateWithLifecycle()
    val appNotificationsEnabled by notificationSettingsViewModel.enabled.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notificationPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) notificationSettingsViewModel.setEnabled(true)
    }
    var showBuildSettings by remember { mutableStateOf(false) }
    var showEnterpriseInstallations by remember { mutableStateOf(false) }
    var showCacheDialog by remember { mutableStateOf(false) }
    var cacheSizeBytes by remember { mutableStateOf(0L) }
    var cacheFeedback by remember { mutableStateOf<String?>(null) }
    var showBugReportDialog by remember { mutableStateOf(false) }
    var bugTitle by remember { mutableStateOf("") }
    var bugDescription by remember { mutableStateOf("") }
    var includeDeviceInfo by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        cacheSizeBytes = withContext(Dispatchers.IO) { AppCacheManager.measure(context).totalBytes }
    }

    if (showEnterpriseInstallations) {
        EnterpriseInstallationsScreen(
            onBack = { showEnterpriseInstallations = false },
            onOpenGitHubUrl = onOpenGitHubUrl
        )
        return
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(tr("Account settings"), fontWeight = FontWeight.Bold) },
                navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(
                start = RockSpacing.screen,
                top = RockSpacing.sm,
                end = RockSpacing.screen,
                bottom = RockSpacing.xxl + RockSpacing.xxs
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
                    SettingsRow(RockIcon.AccountCircle, "Username", profile?.let { "@${it.login}" } ?: "Not signed in") { }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Person, "Email", profile?.email ?: "Not available from the current GitHub response") { }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Settings, "Connected GitHub accounts", "Add, switch, and remove accounts") { onOpenAccounts() }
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
                        Switch(checked = appNotificationsEnabled, onCheckedChange = { enabled ->
                            notificationSettingsViewModel.setEnabled(enabled)
                            if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        })
                    }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Notifications, "Notification preferences", "GitHub controls are managed by GitHub") {
                        onOpenGitHubUrl("https://github.com/settings/notifications")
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
                    SettingsRow(RockIcon.Lock, "Re-authentication", "Sensitive actions continue to use the app's secure authentication flow") { }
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

            item { StandardSectionHeader("Navigation") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.ViewCompact, "Navigation bar", "Customize the navigation bar style and presentation") { onOpenAppearance() }
                }
            }

            item { StandardSectionHeader("Data & Storage") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.CloudDownload, "Downloads & library", "Downloaded releases, artifacts, and APKs") { onOpenDownloads() }
                    StandardSettingsDivider()
                    SettingsRow(
                        RockIcon.Storage,
                        "Clear cache",
                        "Current cache: ${AppCacheManager.formatBytes(cacheSizeBytes)} (keeps login & APKs)"
                    ) {
                        scope.launch {
                            cacheSizeBytes = withContext(Dispatchers.IO) { AppCacheManager.measure(context).totalBytes }
                            showCacheDialog = true
                        }
                    }
                }
            }

            item { StandardSectionHeader("Installation") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Downloads, "Advanced Installer", "Standard, Shizuku, Sui or third-party installation") { onOpenAdvancedInstaller() }
                }
            }

            item { StandardSectionHeader("Developer & Diagnostics") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Security, "Share Diagnostic Logs", "Preview and share redacted logs") { onOpenDiagnostics() }
                    StandardSettingsDivider()
                    SettingsRow(RockIcon.Info, "Report a bug", "Send an issue directly to GitHub Rock") { showBugReportDialog = true }
                }
            }

            item { StandardSectionHeader("About") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Info, "GitHub Rock", "Version, licenses, and open-source information") { onOpenAbout() }
                }
            }

            item { StandardSectionHeader("Sign Out") }
            item {
                GlassCard {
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

    if (showCacheDialog) {
        AlertDialog(
            onDismissRequest = { showCacheDialog = false },
            title = { Text(tr("Clear app cache")) },
            text = {
                Text(
                    "Current cache size is ${AppCacheManager.formatBytes(cacheSizeBytes)}. " +
                        "Clearing cache removes temporary images and cached files without signing you out or deleting downloaded APKs."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showCacheDialog = false
                        scope.launch {
                            val cleared = withContext(Dispatchers.IO) { AppCacheManager.clearCache(context) }
                            cacheSizeBytes = withContext(Dispatchers.IO) { AppCacheManager.measure(context).totalBytes }
                            cacheFeedback = "Cleared ${AppCacheManager.formatBytes(cleared.totalBytes)} of cached data."
                        }
                    }
                ) { Text(tr("Clear cache")) }
            },
            dismissButton = {
                TextButton(onClick = { showCacheDialog = false }) { Text(tr("Cancel")) }
            }
        )
    }

    cacheFeedback?.let { msg ->
        AlertDialog(
            onDismissRequest = { cacheFeedback = null },
            title = { Text(tr("Cache cleared")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = { cacheFeedback = null }) { Text(tr("OK")) } }
        )
    }

    if (showBugReportDialog) {
        AlertDialog(
            onDismissRequest = { if (!bugReportViewModel.submitting) showBugReportDialog = false },
            title = { Text(tr("Report a bug")) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    OutlinedTextField(
                        value = bugTitle,
                        onValueChange = { bugTitle = it },
                        label = { Text(tr("Short title")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !bugReportViewModel.submitting
                    )
                    OutlinedTextField(
                        value = bugDescription,
                        onValueChange = { bugDescription = it },
                        label = { Text(tr("What went wrong?")) },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = !bugReportViewModel.submitting
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = includeDeviceInfo,
                            onCheckedChange = { includeDeviceInfo = it },
                            enabled = !bugReportViewModel.submitting
                        )
                        Text(tr("Include app version & Android device info"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !bugReportViewModel.submitting && bugTitle.isNotBlank() && bugDescription.isNotBlank(),
                    onClick = {
                        val body = BugReportHelper.buildIssueBody(bugDescription, includeDeviceInfo)
                        if (profile != null) {
                            bugReportViewModel.submitToGitHub(bugTitle, body)
                            showBugReportDialog = false
                            bugTitle = ""
                            bugDescription = ""
                        } else {
                            onOpenGitHubUrl(BugReportHelper.newIssueBrowserUrl(bugTitle, body))
                            showBugReportDialog = false
                        }
                    }
                ) {
                    Text(if (bugReportViewModel.submitting) tr("Sending…") else if (profile != null) tr("Submit issue") else tr("Open in GitHub"))
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (profile != null && bugTitle.isNotBlank()) {
                        OutlinedButton(
                            onClick = {
                                val body = BugReportHelper.buildIssueBody(bugDescription, includeDeviceInfo)
                                onOpenGitHubUrl(BugReportHelper.newIssueBrowserUrl(bugTitle, body))
                                showBugReportDialog = false
                            }
                        ) { Text(tr("Browser")) }
                    }
                    TextButton(
                        enabled = !bugReportViewModel.submitting,
                        onClick = { showBugReportDialog = false }
                    ) { Text(tr("Cancel")) }
                }
            }
        )
    }

    bugReportViewModel.resultMessage?.let { msg ->
        AlertDialog(
            onDismissRequest = bugReportViewModel::dismissResult,
            title = { Text(tr("Bug report")) },
            text = { Text(msg) },
            confirmButton = { TextButton(onClick = bugReportViewModel::dismissResult) { Text(tr("OK")) } }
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
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ProfileHeader(profile: GitHubUser?, onOpen: () -> Unit) {
    Surface(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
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
