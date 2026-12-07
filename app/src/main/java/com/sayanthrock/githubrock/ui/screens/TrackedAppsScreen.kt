package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

private enum class TrackedAppsFilter { ALL, APK_AVAILABLE, NEEDS_PACKAGE }
private enum class TrackedAppsSort { RECENTLY_ADDED, NAME, RECENTLY_CHECKED }

@Composable
fun TrackedAppsScreen(
    onBack: () -> Unit,
    viewModel: TrackedAppsViewModel = hiltViewModel()
) {
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busyIds by viewModel.busyIds.collectAsStateWithLifecycle()
    val refreshingAll by viewModel.refreshingAll.collectAsStateWithLifecycle()
    var sourceUrl by rememberSaveable { mutableStateOf("") }
    var packageName by rememberSaveable { mutableStateOf("") }
    var installedVersion by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(TrackedAppsFilter.ALL) }
    var sort by rememberSaveable { mutableStateOf(TrackedAppsSort.RECENTLY_ADDED) }
    var sortMenu by remember { mutableStateOf(false) }

    val visibleApps = remember(apps, search, filter, sort) {
        apps.filter { app ->
            val matchesSearch = search.isBlank() ||
                "${app.repository} ${app.owner} ${app.packageName.orEmpty()}".contains(search, ignoreCase = true)
            val matchesFilter = when (filter) {
                TrackedAppsFilter.ALL -> true
                TrackedAppsFilter.APK_AVAILABLE -> app.latestApkUrl != null
                TrackedAppsFilter.NEEDS_PACKAGE -> app.packageName.isNullOrBlank()
            }
            matchesSearch && matchesFilter
        }.let { filtered ->
            when (sort) {
                TrackedAppsSort.RECENTLY_ADDED -> filtered.sortedByDescending { it.createdAt }
                TrackedAppsSort.NAME -> filtered.sortedBy { it.repository.lowercase() }
                TrackedAppsSort.RECENTLY_CHECKED -> filtered.sortedByDescending { it.lastCheckedAt ?: 0L }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") }
            Column(Modifier.weight(1f)) {
                Text("App updates", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("${apps.size} tracked apps · GitHub Releases", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            if (refreshingAll) CircularProgressIndicator()
            else IconButton(onClick = viewModel::checkAll, enabled = apps.isNotEmpty()) {
                Icon(Icons.Default.Refresh, contentDescription = "Check all apps")
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Add an app source", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(value = sourceUrl, onValueChange = { sourceUrl = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("GitHub repository URL") }, placeholder = { Text("https://github.com/owner/repository") })
                OutlinedTextField(value = packageName, onValueChange = { packageName = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Installed package name (optional)") })
                OutlinedTextField(value = installedVersion, onValueChange = { installedVersion = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Installed version (optional)") })
                Button(onClick = { viewModel.addRepository(sourceUrl, packageName, installedVersion); sourceUrl = "" }, enabled = sourceUrl.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text("Add and check releases")
                }
                Text("This version checks stable GitHub Releases. APK installation always requires Android's installer confirmation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search apps or repositories") }
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            FilterChip(selected = filter == TrackedAppsFilter.ALL, onClick = { filter = TrackedAppsFilter.ALL }, label = { Text("All") })
            FilterChip(selected = filter == TrackedAppsFilter.APK_AVAILABLE, onClick = { filter = TrackedAppsFilter.APK_AVAILABLE }, label = { Text("APK available") })
            FilterChip(selected = filter == TrackedAppsFilter.NEEDS_PACKAGE, onClick = { filter = TrackedAppsFilter.NEEDS_PACKAGE }, label = { Text("Link needed") })
            Column {
                IconButton(onClick = { sortMenu = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Sort apps") }
                DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                    DropdownMenuItem(text = { Text("Recently added") }, onClick = { sort = TrackedAppsSort.RECENTLY_ADDED; sortMenu = false })
                    DropdownMenuItem(text = { Text("Recently checked") }, onClick = { sort = TrackedAppsSort.RECENTLY_CHECKED; sortMenu = false })
                    DropdownMenuItem(text = { Text("Name") }, onClick = { sort = TrackedAppsSort.NAME; sortMenu = false })
                }
            }
        }

        if (visibleApps.isEmpty()) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Android, contentDescription = null)
                    Text(if (apps.isEmpty()) "No tracked apps yet" else "No matching apps", style = MaterialTheme.typography.titleMedium)
                    Text(if (apps.isEmpty()) "Add a GitHub repository to start tracking its APK releases." else "Try another search or filter.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Text("Tracked apps · ${visibleApps.size}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visibleApps, key = { it.id }) { app ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(app.repository, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    Text(app.owner, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (app.id in busyIds) CircularProgressIndicator()
                                else IconButton(onClick = { viewModel.check(app) }) { Icon(Icons.Default.Refresh, contentDescription = "Check updates") }
                            }
                            Text("Installed: ${app.installedVersionName ?: "Not linked"}", style = MaterialTheme.typography.bodySmall)
                            Text("Latest release: ${app.latestVersionName ?: "Not checked"}", style = MaterialTheme.typography.bodySmall)
                            Text("Last checked: ${app.lastCheckedAt?.let { java.text.DateFormat.getDateTimeInstance().format(java.util.Date(it)) } ?: "Never"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (app.latestApkUrl == null && app.latestVersionName != null) {
                                Text("No APK asset found in the latest release.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { viewModel.download(app) }, enabled = app.latestApkUrl != null) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Text("Download APK")
                                }
                                TextButton(onClick = { viewModel.remove(app) }) { Text("Remove source") }
                            }
                        }
                    }
                }
            }
        }
    }
    message?.let { text ->
        AlertDialog(onDismissRequest = viewModel::dismissMessage, title = { Text("App updates") }, text = { Text(text) }, confirmButton = { TextButton(onClick = viewModel::dismissMessage) { Text("OK") } })
    }
}
