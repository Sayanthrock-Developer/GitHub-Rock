package com.sayanthrock.githubrock.ui.screens

import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sort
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.data.local.TrackedAppEntity

private data class InstalledLauncherApp(
    val label: String,
    val packageName: String,
    val versionName: String?
)

@Composable
fun TrackedAppsScreen(
    onBack: () -> Unit,
    viewModel: TrackedAppsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val packageManager = context.packageManager
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busyIds by viewModel.busyIds.collectAsStateWithLifecycle()
    var sourceUrl by rememberSaveable { mutableStateOf("") }
    var packageName by rememberSaveable { mutableStateOf("") }
    var installedVersion by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var sort by rememberSaveable { mutableStateOf("Recently added") }
    var showInstalledPicker by rememberSaveable { mutableStateOf(false) }
    var installedSearch by rememberSaveable { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showLibraryMenu by remember { mutableStateOf(false) }
    var obtainiumExport by remember { mutableStateOf(false) }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(if (obtainiumExport) viewModel.exportObtainiumLibrary() else viewModel.exportLibrary()) }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) runCatching {
            context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { viewModel.importLibrary(it.readText()) }
        }
    }

    val installedApps = remember(packageManager, showInstalledPicker) {
        if (!showInstalledPicker) emptyList() else runCatching {
            val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
                .mapNotNull { resolve ->
                    val pkg = resolve.activityInfo?.packageName ?: return@mapNotNull null
                    val label = resolve.loadLabel(packageManager)?.toString()?.takeIf(String::isNotBlank) ?: pkg
                    val version = runCatching {
                        @Suppress("DEPRECATION")
                        packageManager.getPackageInfo(pkg, 0).versionName
                    }.getOrNull()
                    InstalledLauncherApp(label, pkg, version)
                }
                .distinctBy { it.packageName }
                .sortedBy { it.label.lowercase() }
        }.getOrDefault(emptyList())
    }

    val visibleApps = remember(apps, search, filter, sort) {
        apps.filter { app ->
            val matchesSearch = search.isBlank() ||
                app.repository.contains(search, true) ||
                app.owner.contains(search, true) ||
                app.packageName.orEmpty().contains(search, true)
            val hasUpdate = app.latestVersionName != null &&
                app.installedVersionName != null &&
                app.latestVersionName != app.installedVersionName
            matchesSearch && when (filter) {
                "Updates" -> hasUpdate
                "Up to date" -> !hasUpdate
                else -> true
            }
        }.let { list ->
            when (sort) {
                "Name" -> list.sortedBy { it.repository.lowercase() }
                "Recently checked" -> list.sortedByDescending { it.lastCheckedAt ?: 0L }
                else -> list.sortedByDescending { it.createdAt }
            }
        }
    }

    Column(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(Modifier.weight(1f)) {
                Text("App updates", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Manage apps linked to GitHub releases", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = viewModel::checkAll, enabled = apps.isNotEmpty() && busyIds.isEmpty()) {
                Icon(Icons.Default.Refresh, contentDescription = "Check all apps")
            }
            IconButton(onClick = { showLibraryMenu = true }) {
                Icon(Icons.Default.MoreVert, contentDescription = "Library actions")
            }
            DropdownMenu(expanded = showLibraryMenu, onDismissRequest = { showLibraryMenu = false }) {
                DropdownMenuItem(text = { Text("Export library") }, onClick = {
                    showLibraryMenu = false
                    obtainiumExport = false
                    exportLauncher.launch("github-rock-app-library.json")
                })
                DropdownMenuItem(text = { Text("Export for Obtainium") }, onClick = {
                    showLibraryMenu = false
                    obtainiumExport = true
                    exportLauncher.launch("obtainium-export.json")
                })
                DropdownMenuItem(text = { Text("Import from file") }, onClick = {
                    showLibraryMenu = false
                    importLauncher.launch(arrayOf("application/json", "text/*"))
                })
                DropdownMenuItem(text = { Text("Scan for GitHub apps") }, onClick = {
                    showLibraryMenu = false
                    viewModel.scanGitHubApps()
                })
                DropdownMenuItem(text = { Text("Add from starred") }, onClick = {
                    showLibraryMenu = false
                    viewModel.addFromStarred()
                })
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
            Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("Link app to repository", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Text("Choose an installed app, then add its public GitHub repository.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { showInstalledPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Android, contentDescription = null)
                    Text(if (packageName.isBlank()) "Scan installed apps" else "Selected: $packageName")
                }
                OutlinedTextField(
                    value = sourceUrl,
                    onValueChange = { sourceUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("GitHub repository URL") },
                    placeholder = { Text("https://github.com/owner/repository") }
                )
                if (installedVersion.isNotBlank()) {
                    Text("Installed version: $installedVersion", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = {
                        viewModel.addRepository(sourceUrl, packageName, installedVersion)
                        sourceUrl = ""
                    },
                    enabled = sourceUrl.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Link and check releases") }
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            placeholder = { Text("Search apps…") }
        )

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("All", "Updates", "Up to date").forEach { option ->
                FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option) })
            }
            androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
            IconButton(onClick = { showSortMenu = true }) { Icon(Icons.Default.Sort, contentDescription = "Sort apps") }
            DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                listOf("Recently added", "Recently checked", "Name").forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; showSortMenu = false })
                }
            }
        }

        Text("Last checked: " + (apps.mapNotNull { it.lastCheckedAt }.maxOrNull()?.let { timestamp ->
            android.text.format.DateUtils.getRelativeTimeSpanString(timestamp, System.currentTimeMillis(), android.text.format.DateUtils.MINUTE_IN_MILLIS).toString()
        } ?: "not yet"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        if (visibleApps.isEmpty()) {
            Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)) {
                Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.Android, contentDescription = null)
                    Text(if (apps.isEmpty()) "No linked apps yet" else "No matching apps", style = MaterialTheme.typography.titleMedium)
                    Text(if (apps.isEmpty()) "Scan installed apps and link a GitHub repository to begin." else "Change the search or filter to see more apps.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visibleApps, key = { it.id }) { app ->
                    TrackedAppCard(
                        app = app,
                        busy = app.id in busyIds,
                        onCheck = { viewModel.check(app) },
                        onDownload = { viewModel.download(app) },
                        onRemove = { viewModel.remove(app) },
                        onOpen = {
                            app.packageName?.let { pkg ->
                                packageManager.getLaunchIntentForPackage(pkg)?.let { launchIntent -> context.startActivity(launchIntent) }
                            }
                        },
                        onUninstall = {
                            app.packageName?.let { pkg ->
                                context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))
                            }
                        }
                    )
                }
            }
        }
    }

    if (showInstalledPicker) {
        AlertDialog(
            onDismissRequest = { showInstalledPicker = false },
            title = { Text("Link installed app") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = installedSearch,
                        onValueChange = { installedSearch = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        placeholder = { Text("Search apps…") }
                    )
                    LazyColumn(Modifier.heightIn(max = 440.dp)) {
                        items(installedApps.filter { it.label.contains(installedSearch, true) || it.packageName.contains(installedSearch, true) }, key = { it.packageName }) { item ->
                            TextButton(
                                onClick = {
                                    packageName = item.packageName
                                    installedVersion = item.versionName.orEmpty()
                                    showInstalledPicker = false
                                    installedSearch = ""
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(item.label, fontWeight = FontWeight.SemiBold)
                                    Text("Installed · ${item.packageName} · ${item.versionName ?: "unknown"}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showInstalledPicker = false }) { Text("Close") } }
        )
    }

    message?.let { text ->
        AlertDialog(
            onDismissRequest = viewModel::dismissMessage,
            title = { Text("App updates") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = viewModel::dismissMessage) { Text("OK") } }
        )
    }
}

@Composable
private fun TrackedAppCard(
    app: TrackedAppEntity,
    busy: Boolean,
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
    onUninstall: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(app.repository, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(app.owner, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (busy) CircularProgressIndicator()
                else IconButton(onClick = onCheck) { Icon(Icons.Default.Refresh, contentDescription = "Check updates") }
            }
            Text(
                when {
                    app.latestVersionName == null -> "Not checked yet"
                    app.installedVersionName.isNullOrBlank() -> "Latest release: ${app.latestVersionName}"
                    app.latestVersionName == app.installedVersionName -> "Up to date · ${app.latestVersionName}"
                    else -> "Release available · ${app.latestVersionName} (installed ${app.installedVersionName})"
                },
                style = MaterialTheme.typography.bodyMedium
            )
            app.packageName?.let { Text("Linked package: $it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (app.latestApkUrl == null && app.latestVersionName != null) {
                Text("No APK asset found in the latest stable release.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = onDownload, enabled = app.latestApkUrl != null) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Text("Download")
                }
                if (app.packageName != null) {
                    TextButton(onClick = onOpen) { Text("Open") }
                    TextButton(onClick = onUninstall) { Text("Uninstall") }
                }
                TextButton(onClick = onRemove) { Text("Unlink") }
            }
        }
    }
}
