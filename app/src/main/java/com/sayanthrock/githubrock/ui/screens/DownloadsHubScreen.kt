package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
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

/** Downloads workspace with a dedicated third-party app update manager. */
@Composable
fun DownloadsHubScreen(
    onOpenProfile: (String) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    var showAppUpdates by rememberSaveable { mutableStateOf(false) }
    if (showAppUpdates) {
        TrackedAppsScreen(onBack = { showAppUpdates = false })
    } else {
        Column(Modifier.fillMaxSize()) {
            // Keep the updating option prominent at the top of Downloads so it is
            // easy to find: this is where installed apps are linked to their
            // GitHub/forge source and new versions are downloaded and installed.
            Button(
                onClick = { showAppUpdates = true },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 8.dp)
            ) {
                Icon(Icons.Default.SystemUpdate, contentDescription = null)
                Column(Modifier.padding(start = 10.dp)) {
                    Text("App updates", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Check installed apps · download & install new versions",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            DownloadsRedesignScreen(viewModel = viewModel, onOpenProfile = onOpenProfile)
        }
    }
}
