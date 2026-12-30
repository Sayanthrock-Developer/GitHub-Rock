package com.sayanthrock.githubrock.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.feature.automatch.AutoMatchScreen
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import java.util.Locale

private enum class DownloadsSubPage {
    Main, AppUpdates, InstalledApps, UpdateHistory, IgnoredUpdates, AutoMatch
}

/**
 * Downloads workspace redesigned in the Modern App-Store Bento style.
 * Handles app updates, installed apps, APK inspection, installs, uninstalls,
 * update history, and ignored updates directly inside GitHub Rock with zero
 * external companion apps.
 */
@Composable
fun DownloadsHubScreen(
    onOpenProfile: (String) -> Unit,
    onOpenRepository: (String, String) -> Unit = { _, _ -> },
    openTrackedApps: Boolean = false,
    viewModel: DownloadsViewModel = hiltViewModel(),
    badgeViewModel: PendingUpdatesBadgeViewModel = hiltViewModel(),
    trackedAppsViewModel: TrackedAppsViewModel = hiltViewModel()
) {
    var subPageName by rememberSaveable { mutableStateOf(DownloadsSubPage.Main.name) }
    var prefillPackageName by rememberSaveable { mutableStateOf<String?>(null) }
    var prefillVersionName by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingUpdates by badgeViewModel.pendingBadgeCount.collectAsStateWithLifecycle()
    val updateSession by trackedAppsViewModel.updateSession.collectAsStateWithLifecycle()
    val trackedDownloadRows by trackedAppsViewModel.downloadRows.collectAsStateWithLifecycle()
    val trackedApps by trackedAppsViewModel.apps.collectAsStateWithLifecycle()
    val trackedMessage by trackedAppsViewModel.message.collectAsStateWithLifecycle()
    var updatePopupFeedback by remember { mutableStateOf<String?>(null) }
    val subPage = DownloadsSubPage.entries.firstOrNull { it.name == subPageName } ?: DownloadsSubPage.Main

    val trackedRepoKeys = remember(trackedApps) {
        trackedApps.map { "${it.owner}/${it.repository}".lowercase(Locale.ROOT) }.toSet()
    }

    // Update-notification deep link (githubrock://downloads + open_tracked_apps extra).
    LaunchedEffect(openTrackedApps) {
        if (openTrackedApps) subPageName = DownloadsSubPage.AppUpdates.name
    }

    // Automatically check linked GitHub apps only when the user opens Downloads.
    LaunchedEffect(subPage) {
        if (subPage == DownloadsSubPage.Main) {
            trackedAppsViewModel.checkUpdatesSilently()
        }
    }

    LaunchedEffect(trackedMessage) {
        val msg = trackedMessage
        if (subPage == DownloadsSubPage.Main && !msg.isNullOrBlank()) {
            updatePopupFeedback = msg
            trackedAppsViewModel.dismissMessage()
        }
    }

    BackHandler(enabled = subPage != DownloadsSubPage.Main) {
        prefillPackageName = null
        prefillVersionName = null
        subPageName = DownloadsSubPage.Main.name
    }

    when (subPage) {
        DownloadsSubPage.AppUpdates -> TrackedAppsScreen(
            onBack = {
                prefillPackageName = null
                prefillVersionName = null
                subPageName = DownloadsSubPage.Main.name
            },
            initialPackageName = prefillPackageName,
            initialInstalledVersion = prefillVersionName,
            onOpenIgnoredUpdates = { subPageName = DownloadsSubPage.IgnoredUpdates.name },
            onOpenUpdateHistory = { subPageName = DownloadsSubPage.UpdateHistory.name },
            onManageAllApps = { subPageName = DownloadsSubPage.InstalledApps.name },
            onScanPhoneApps = { subPageName = DownloadsSubPage.AutoMatch.name }
        )
        DownloadsSubPage.InstalledApps -> InstalledAppsScreen(
            onBack = { subPageName = DownloadsSubPage.Main.name },
            onTrackApp = { pkg, version ->
                prefillPackageName = pkg
                prefillVersionName = version
                subPageName = DownloadsSubPage.AppUpdates.name
            }
        )
        DownloadsSubPage.UpdateHistory -> UpdateHistoryScreen(
            onBack = { subPageName = DownloadsSubPage.Main.name }
        )
        DownloadsSubPage.IgnoredUpdates -> IgnoredAppsScreen(
            onBack = { subPageName = DownloadsSubPage.Main.name }
        )
        DownloadsSubPage.AutoMatch -> AutoMatchScreen(
            onBack = { subPageName = DownloadsSubPage.Main.name },
            onManageAllApps = { subPageName = DownloadsSubPage.InstalledApps.name }
        )
        DownloadsSubPage.Main -> {
            DownloadsRedesignScreen(
                viewModel = viewModel,
                onOpenProfile = onOpenProfile,
                onOpenRepository = onOpenRepository,
                pendingUpdatesCount = pendingUpdates,
                onOpenAppUpdates = {
                    prefillPackageName = null
                    prefillVersionName = null
                    subPageName = DownloadsSubPage.AppUpdates.name
                },
                trackedRepoKeys = trackedRepoKeys,
                onTrackDownload = { item, apkState ->
                    val repo = item.repositoryFullName?.trim().orEmpty()
                    if (repo.isBlank() || '/' !in repo) {
                        updatePopupFeedback = "No GitHub repository is linked to this download."
                    } else {
                        val pkg = apkState?.packageName ?: item.packageName.orEmpty()
                        val installedVersion = apkState?.installedVersionName ?: item.versionName.orEmpty()
                        trackedAppsViewModel.addRepository("https://github.com/$repo", pkg, installedVersion)
                    }
                },
                quickToolsHeader = {
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                        // Unified built-in App Updater Bento command card
                        val currentApp = trackedApps.firstOrNull { it.id == updateSession.currentAppId }
                        val currentRow = currentApp?.let { app ->
                            trackedDownloadRows.firstOrNull { TrackedAppsViewModel.matchesApp(it, app) }
                        }
                        val percent = currentRow?.let { row ->
                            if (row.totalBytes > 0) ((row.downloadedBytes * 100) / row.totalBytes).toInt().coerceIn(0, 100) else null
                        }
                        val hasUpdates = pendingUpdates > 0
                        BentoSurface(
                            containerColor = if (hasUpdates) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            borderColor = if (hasUpdates) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            },
                            radius = RockRadius.lg,
                            contentPadding = PaddingValues(RockSpacing.md),
                            onClick = {
                                prefillPackageName = null
                                prefillVersionName = null
                                subPageName = DownloadsSubPage.AppUpdates.name
                            }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(RoundedCornerShape(RockRadius.sm))
                                            .background(
                                                if (hasUpdates) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surfaceContainerHighest
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                updateSession.running || hasUpdates -> Icons.Default.SystemUpdate
                                                else -> Icons.Default.CheckCircle
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(22.dp),
                                            tint = if (hasUpdates) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = when {
                                                    updateSession.checking -> tr("Checking for updates…")
                                                    updateSession.running -> "Updating ${updateSession.currentIndex} of ${updateSession.total}"
                                                    hasUpdates -> "$pendingUpdates ${if (pendingUpdates == 1) tr("update ready") else tr("updates ready")}"
                                                    else -> tr("All linked apps up to date")
                                                },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (hasUpdates) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        Text(
                                            text = when {
                                                updateSession.running -> listOfNotNull(
                                                    updateSession.currentName,
                                                    percent?.let { "$it%" }
                                                ).joinToString(" · ").ifBlank { tr("Downloading & preparing installer") }
                                                updateSession.checking -> tr("Checking linked GitHub & forge releases…")
                                                else -> tr("Built-in updater · ${trackedApps.size} linked")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (hasUpdates) {
                                                MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (updateSession.running) {
                                    if (percent != null) {
                                        LinearProgressIndicator(
                                            progress = { percent / 100f },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(RockRadius.pill))
                                        )
                                    } else {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(RockRadius.pill))
                                        )
                                    }
                                    currentRow?.let { row ->
                                        Text(
                                            downloadProgressText(row),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BentoActionButton(
                                        label = tr("Cancel batch update"),
                                        icon = Icons.Default.Close,
                                        onClick = trackedAppsViewModel::cancelUpdateAll,
                                        tone = BentoButtonTone.Destructive,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                } else if (!updateSession.checking) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                                    ) {
                                        if (hasUpdates) {
                                            BentoActionButton(
                                                label = if (pendingUpdates > 1) tr("Update all") else tr("Update now"),
                                                icon = Icons.Default.SystemUpdate,
                                                onClick = trackedAppsViewModel::updateAll,
                                                tone = BentoButtonTone.Primary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            BentoActionButton(
                                                label = tr("Review"),
                                                icon = Icons.Default.Tune,
                                                onClick = { subPageName = DownloadsSubPage.AppUpdates.name },
                                                tone = BentoButtonTone.Outlined,
                                                modifier = Modifier.weight(1f)
                                            )
                                        } else {
                                            BentoActionButton(
                                                label = tr("Check now"),
                                                icon = Icons.Default.Refresh,
                                                onClick = trackedAppsViewModel::checkAll,
                                                tone = BentoButtonTone.Primary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            BentoActionButton(
                                                label = tr("Manage apps"),
                                                icon = Icons.Default.Tune,
                                                onClick = { subPageName = DownloadsSubPage.AppUpdates.name },
                                                tone = BentoButtonTone.Secondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 2x2 Quick Workspace Bento Grid (zero label truncation)
                        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                            ) {
                                BentoQuickTile(
                                    title = tr("Installed apps"),
                                    subtitle = tr("Inspect & uninstall"),
                                    icon = Icons.Default.Android,
                                    onClick = { subPageName = DownloadsSubPage.InstalledApps.name },
                                    modifier = Modifier.weight(1f)
                                )
                                BentoQuickTile(
                                    title = tr("Update history"),
                                    subtitle = tr("Past installs"),
                                    icon = Icons.Default.History,
                                    onClick = { subPageName = DownloadsSubPage.UpdateHistory.name },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                            ) {
                                BentoQuickTile(
                                    title = tr("Scan & import"),
                                    subtitle = tr("Match phone apps"),
                                    icon = Icons.Default.AutoAwesome,
                                    onClick = { subPageName = DownloadsSubPage.AutoMatch.name },
                                    modifier = Modifier.weight(1f)
                                )
                                BentoQuickTile(
                                    title = tr("Ignored"),
                                    subtitle = tr("Skipped versions"),
                                    icon = Icons.Default.VisibilityOff,
                                    onClick = { subPageName = DownloadsSubPage.IgnoredUpdates.name },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            )
            updatePopupFeedback?.let { message ->
                AlertDialog(
                    onDismissRequest = { updatePopupFeedback = null },
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(RockRadius.lg),
                    title = { Text(tr("App updates"), fontWeight = FontWeight.Bold) },
                    text = { Text(message) },
                    confirmButton = {
                        TextButton(onClick = { updatePopupFeedback = null }) { Text(tr("OK")) }
                    }
                )
            }
        }
    }
}
