package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.feature.automatch.AutoMatchScreen
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.material.icons.filled.AutoAwesome
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockFilterPill
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular

private enum class DownloadsSubPage {
    Main, AppUpdates, InstalledApps, UpdateHistory, IgnoredUpdates, AutoMatch
}

/** Downloads workspace with app updates, installed apps, update history, and ignored updates. */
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
    val pendingUpdateApps by badgeViewModel.pendingUpdateApps.collectAsStateWithLifecycle()
    val updateSession by trackedAppsViewModel.updateSession.collectAsStateWithLifecycle()
    val trackedDownloadRows by trackedAppsViewModel.downloadRows.collectAsStateWithLifecycle()
    val trackedApps by trackedAppsViewModel.apps.collectAsStateWithLifecycle()
    var updatePopupFeedback by remember { mutableStateOf<String?>(null) }
    val subPage = DownloadsSubPage.entries.firstOrNull { it.name == subPageName } ?: DownloadsSubPage.Main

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
                quickToolsHeader = {
                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                        GlassCard(
                            contentPadding = PaddingValues(RockSpacing.md),
                            onClick = {
                                prefillPackageName = null
                                prefillVersionName = null
                                subPageName = DownloadsSubPage.AppUpdates.name
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    modifier = Modifier.size(46.dp),
                                    shape = RoundedCornerShape(RockRadius.md),
                                    color = if (pendingUpdates > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            Icons.Default.SystemUpdate,
                                            contentDescription = null,
                                            tint = if (pendingUpdates > 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                                    ) {
                                        Text(
                                            tr("App updates"),
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (pendingUpdates > 0) {
                                            Surface(
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.errorContainer,
                                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
                                            ) {
                                                Text(
                                                    "$pendingUpdates ${tr("pending")}",
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                                    style = MaterialTheme.typography.labelSmall.tabular,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        tr("Check installed apps · download & install new versions"),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Surface(
                                    modifier = Modifier.size(32.dp).rockPressScale(),
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            RockIcon.ChevronRight.vector(),
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        run {
                            val currentApp = trackedApps.firstOrNull { it.id == updateSession.currentAppId }
                            val currentRow = currentApp?.let { app ->
                                trackedDownloadRows.firstOrNull { TrackedAppsViewModel.matchesApp(it, app) }
                            }
                            val percent = currentRow?.let { row ->
                                if (row.totalBytes > 0) ((row.downloadedBytes * 100) / row.totalBytes).toInt().coerceIn(0, 100) else null
                            }
                            GlassCard(contentPadding = PaddingValues(RockSpacing.md)) {
                                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                    Text(
                                        when {
                                            updateSession.checking -> tr("Checking for updates…")
                                            pendingUpdates == 0 && !updateSession.running -> tr("All linked apps are up to date")
                                            updateSession.running -> "Updating ${updateSession.currentIndex} of ${updateSession.total}" +
                                                (updateSession.currentName?.let { " · Currently: $it" } ?: "") +
                                                (percent?.let { " · $it%" } ?: "")
                                            else -> "$pendingUpdates ${tr("updates available")}"
                                        },
                                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold
                                    )
                                    if (updateSession.running) {
                                        if (percent != null) LinearProgressIndicator(progress = { percent / 100f }, modifier = Modifier.fillMaxWidth())
                                        else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                        currentRow?.let { row ->
                                            Text(
                                                downloadProgressText(row),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        OutlinedButton(onClick = trackedAppsViewModel::cancelUpdateAll,
                                            modifier = Modifier.fillMaxWidth()) { Text(tr("Cancel")) }
                                    } else if (!updateSession.checking && pendingUpdates == 0) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                            Button(onClick = trackedAppsViewModel::checkAll,
                                                modifier = Modifier.weight(1f)) {
                                                Text(tr("Check now"))
                                            }
                                            OutlinedButton(onClick = { subPageName = DownloadsSubPage.AppUpdates.name },
                                                modifier = Modifier.weight(1f)) { Text(tr("App updates")) }
                                        }
                                    } else if (!updateSession.checking) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                            Button(onClick = trackedAppsViewModel::updateAll,
                                                modifier = Modifier.weight(1f)) {
                                                Text(if (pendingUpdates > 1) tr("Update all") else tr("Update now"))
                                            }
                                            OutlinedButton(onClick = { subPageName = DownloadsSubPage.AppUpdates.name },
                                                modifier = Modifier.weight(1f)) { Text(tr("Review")) }
                                        }
                                    }
                                }
                            }
                        }
                        LazyRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                        ) {
                            item {
                                RockFilterPill(
                                    selected = false,
                                    label = tr("Installed apps"),
                                    onClick = { subPageName = DownloadsSubPage.InstalledApps.name },
                                    leadingIcon = Icons.Default.Android
                                )
                            }
                            item {
                                RockFilterPill(
                                    selected = false,
                                    label = tr("Update history"),
                                    onClick = { subPageName = DownloadsSubPage.UpdateHistory.name },
                                    leadingIcon = Icons.Default.History
                                )
                            }
                            item {
                                RockFilterPill(
                                    selected = false,
                                    label = tr("Import installed apps"),
                                    onClick = { subPageName = DownloadsSubPage.AutoMatch.name },
                                    leadingIcon = Icons.Default.AutoAwesome
                                )
                            }
                            item {
                                RockFilterPill(
                                    selected = false,
                                    label = tr("Ignored updates"),
                                    onClick = { subPageName = DownloadsSubPage.IgnoredUpdates.name },
                                    leadingIcon = Icons.Default.VisibilityOff
                                )
                            }
                        }
                    }
                }
            )
            updatePopupFeedback?.let { message ->
                AlertDialog(
                    onDismissRequest = { updatePopupFeedback = null },
                    title = { Text(tr("App updates")) },
                    text = { Text(message) },
                    confirmButton = { TextButton(onClick = { updatePopupFeedback = null }) { Text(tr("OK")) } }
                )
            }
        }
    }
}
