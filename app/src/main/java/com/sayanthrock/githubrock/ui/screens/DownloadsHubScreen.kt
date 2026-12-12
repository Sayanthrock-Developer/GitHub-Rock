package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.translation.tr

private enum class DownloadsSubPage {
    Main, AppUpdates, InstalledApps, UpdateHistory, IgnoredUpdates
}

/** Downloads workspace with app updates, installed apps, update history, and ignored updates. */
@Composable
fun DownloadsHubScreen(
    onOpenProfile: (String) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel(),
    badgeViewModel: PendingUpdatesBadgeViewModel = hiltViewModel()
) {
    var subPageName by rememberSaveable { mutableStateOf(DownloadsSubPage.Main.name) }
    var prefillPackageName by rememberSaveable { mutableStateOf<String?>(null) }
    var prefillVersionName by rememberSaveable { mutableStateOf<String?>(null) }
    val pendingUpdates by badgeViewModel.pendingBadgeCount.collectAsStateWithLifecycle()
    val subPage = DownloadsSubPage.entries.firstOrNull { it.name == subPageName } ?: DownloadsSubPage.Main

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
            onOpenUpdateHistory = { subPageName = DownloadsSubPage.UpdateHistory.name }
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
        DownloadsSubPage.Main -> {
            Column(Modifier.fillMaxSize()) {
                Button(
                    onClick = {
                        prefillPackageName = null
                        prefillVersionName = null
                        subPageName = DownloadsSubPage.AppUpdates.name
                    },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null)
                    Column(Modifier.padding(start = 10.dp)) {
                        Text(
                            if (pendingUpdates > 0) "App updates ($pendingUpdates pending)" else tr("App updates"),
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            tr("Check installed apps · download & install new versions"),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                LazyRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { subPageName = DownloadsSubPage.InstalledApps.name },
                            label = { Text(tr("Installed apps")) },
                            leadingIcon = { Icon(Icons.Default.Android, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { subPageName = DownloadsSubPage.UpdateHistory.name },
                            label = { Text(tr("Update history")) },
                            leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = false,
                            onClick = { subPageName = DownloadsSubPage.IgnoredUpdates.name },
                            label = { Text(tr("Ignored updates")) },
                            leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null, modifier = Modifier.size(16.dp)) }
                        )
                    }
                }
                DownloadsRedesignScreen(viewModel = viewModel, onOpenProfile = onOpenProfile)
            }
        }
    }
}
