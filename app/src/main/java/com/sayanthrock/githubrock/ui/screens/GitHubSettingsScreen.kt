package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.compose.ui.platform.LocalContext
import com.sayanthrock.githubrock.core.diagnostics.DiagnosticLogStore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardSectionHeader
import com.sayanthrock.githubrock.ui.components.StandardSettingsDivider
import com.sayanthrock.githubrock.ui.components.StandardSettingsGroup
import com.sayanthrock.githubrock.ui.components.StandardSettingsRow
import com.sayanthrock.githubrock.ui.icons.RockIcon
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
    appearanceViewModel: AppearanceViewModel = hiltViewModel()
) {
    val appearance by appearanceViewModel.state.collectAsStateWithLifecycle()
    var showBuildSettings by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Account settings", fontWeight = FontWeight.Bold) },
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

            item { StandardSectionHeader("Accounts") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.AccountCircle, "Multiple GitHub accounts", "Manage signed-in identities and active account") { onOpenAccounts() }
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

            item { StandardSectionHeader("Developer & diagnostics") }
            item {
                StandardSettingsGroup {
                    SettingsRow(RockIcon.Code, "Share diagnostic logs", "Review recent session events and crash details before sharing") {
                        showDiagnostics = true
                    }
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
                        onOpenGitHubUrl("https://github.com/notifications")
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
                    SettingsRow(RockIcon.Storage, "Cache & local data", "Manage app-local cached data and storage") { onOpenDownloads() }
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
                        Text("Selected account", fontWeight = FontWeight.Bold)
                        Text(profile?.let { "@${it.login}" } ?: "No authenticated account", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("Account sign-out is managed from the account switcher so other connected accounts can remain signed in.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(RockIcon.ChevronRight.vector(), null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.size(RockSpacing.xxs))
                            Text("Open Accounts", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (showDiagnostics) {
        val preview = remember(showDiagnostics) { DiagnosticLogStore.preview(context) }
        AlertDialog(
            onDismissRequest = { showDiagnostics = false },
            title = { Text("Share diagnostic logs") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    Text(
                        "Combines recent app session events, crash details, app version, and Android device information.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        "Logs stay on this device. Nothing is uploaded automatically. Crash traces and device details may contain app data, so review the report before sharing.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(preview, style = MaterialTheme.typography.bodySmall, maxLines = 12, overflow = TextOverflow.Ellipsis)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val file = DiagnosticLogStore.createReport(context)
                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_SUBJECT, "GitHub Rock diagnostic logs")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share diagnostic logs"))
                    showDiagnostics = false
                }) { Text("Share") }
            },
            dismissButton = { TextButton(onClick = { showDiagnostics = false }) { Text("Cancel") } }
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
        title = { Text("Builds & Actions") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                BuildSettingSwitch("Workflow preview", "Show workflow source and health information", workflowPreview, onWorkflowPreview)
                BuildSettingSwitch("Job & step details", "Show jobs and expandable step information", workflowStepDetails, onWorkflowStepDetails)
                BuildSettingSwitch("Status colors", "Use success, failure, and running status accents", statusColors, onStatusColors)
                BuildSettingSwitch("Actions controls", "Allow refresh, dispatch, cancel, and re-run controls", actionsControls, onActionsControls)
                BuildSettingSwitch("Repository manager", "Allow changing the active Builds repository", repositoryManager, onRepositoryManager)
                BuildSettingSwitch("File tools", "Enable repository file-related build tools", fileTools, onFileTools)
                BuildSettingSwitch("Compact build cards", "Reduce spacing in build cards", compactCards, onCompactCards)
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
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
    GlassCard(onClick = onOpen) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                Text(profile?.name ?: "GitHub account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(profile?.let { "@${it.login}" } ?: "Connect a GitHub account", color = MaterialTheme.colorScheme.primary)
                profile?.bio?.takeIf(String::isNotBlank)?.let {
                    Text(it, maxLines = 2, overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Icon(RockIcon.ChevronRight.vector(), "Open profile", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
    }
}

@Composable
private fun SettingsRow(icon: RockIcon, title: String, subtitle: String, onClick: () -> Unit) {
    StandardSettingsRow(icon = icon.vector(), title = title, subtitle = subtitle, onClick = onClick, trailing = {
        Icon(RockIcon.ChevronRight.vector(), "Open $title", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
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
