package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import android.content.Intent
import android.net.Uri
import android.content.pm.PackageManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.util.ExternalActionResult
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.ui.components.ExternalActionPrompt
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.local.state
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import com.sayanthrock.githubrock.data.repository.isInstallableDownload
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockExpressiveHeroCard
import com.sayanthrock.githubrock.ui.components.RockFilterPill
import com.sayanthrock.githubrock.ui.components.RockSearchBar
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.updates.ApkBadge
import com.sayanthrock.githubrock.updates.ExodusPrivacy
import com.sayanthrock.githubrock.updates.StarredPicker
import com.sayanthrock.githubrock.updates.StarredPickerFilter
import com.sayanthrock.githubrock.updates.StarredPickerItem
import com.sayanthrock.githubrock.updates.UpdateHealth
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private data class InstalledLauncherApp(
    val label: String,
    val packageName: String,
    val versionName: String?
)

@Composable
fun TrackedAppsScreen(
    onBack: () -> Unit,
    initialPackageName: String? = null,
    initialInstalledVersion: String? = null,
    onOpenIgnoredUpdates: () -> Unit = {},
    onOpenUpdateHistory: () -> Unit = {},
    onManageAllApps: () -> Unit = {},
    onScanPhoneApps: () -> Unit = {},
    viewModel: TrackedAppsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val packageManager = context.packageManager
    val apps by viewModel.apps.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val busyIds by viewModel.busyIds.collectAsStateWithLifecycle()
    val olderVersions by viewModel.olderVersions.collectAsStateWithLifecycle()
    val downgrade by viewModel.downgrade.collectAsStateWithLifecycle()
    val starredPicker by viewModel.starredPicker.collectAsStateWithLifecycle()
    var starredQuery by rememberSaveable { mutableStateOf("") }
    var starredFilter by rememberSaveable { mutableStateOf(StarredPickerFilter.ALL.name) }
    val hideNonInstalled by viewModel.hideNonInstalledApps.collectAsStateWithLifecycle()
    val downloadRows by viewModel.downloadRows.collectAsStateWithLifecycle()
    val updateSession by viewModel.updateSession.collectAsStateWithLifecycle()
    var sourceUrl by rememberSaveable { mutableStateOf("") }
    var packageName by rememberSaveable(initialPackageName) { mutableStateOf(initialPackageName.orEmpty()) }
    var installedVersion by rememberSaveable(initialInstalledVersion) { mutableStateOf(initialInstalledVersion.orEmpty()) }
    var search by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var sort by rememberSaveable { mutableStateOf("Recently added") }
    var showInstalledPicker by rememberSaveable { mutableStateOf(false) }
    var installedSearch by rememberSaveable { mutableStateOf("") }
    var showSortMenu by remember { mutableStateOf(false) }
    var showLinkForm by rememberSaveable(initialPackageName) { mutableStateOf(!initialPackageName.isNullOrBlank()) }
    var showLibraryMenu by remember { mutableStateOf(false) }
    var externalActionMessage by remember { mutableStateOf<String?>(null) }
    var obtainiumExport by remember { mutableStateOf(false) }
    var versionChannelFilter by rememberSaveable { mutableStateOf("All") }
    val scope = rememberCoroutineScope()
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) {
            val useObtainium = obtainiumExport
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val payload = if (useObtainium) viewModel.exportObtainiumLibrary() else viewModel.exportLibrary()
                    context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(payload) }
                }
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                runCatching {
                    val json = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    if (!json.isNullOrBlank()) viewModel.importLibrary(json)
                }
            }
        }
    }

    // Refresh real installed versions whenever this screen opens, so apps
    // installed/updated since the last visit show the correct state.
    LaunchedEffect(Unit) { viewModel.refreshInstalled() }

    olderVersions?.let { state ->
        AlertDialog(
            onDismissRequest = viewModel::dismissOlderVersions,
            title = { Text("All versions · ${state.app.repository}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Real releases from ${state.app.owner}/${state.app.repository}. " +
                            "Installing an older version is a downgrade: Android may refuse it, " +
                            "and uninstalling first can delete app data.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("All", "Stable", "Beta").forEach { channel ->
                            RockFilterPill(selected = versionChannelFilter == channel,
                                label = channel, onClick = { versionChannelFilter = channel })
                        }
                    }
                    Text("Stable = normal release. Beta = prerelease. Tap any version to download that exact version.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    when {
                        state.loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(22.dp))
                            Text("Loading releases…")
                        }
                        state.error != null -> Text(state.error)
                        else -> LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(state.options.filter { option -> when (versionChannelFilter) { "Stable" -> !option.prerelease; "Beta" -> option.prerelease; else -> true } }.withIndex().toList(), key = { (index, option) -> index.toString() + "|" + option.tag + "|" + option.assetName }) { (_, option) ->
                                TextButton(
                                    onClick = { viewModel.downloadOlderVersion(state.app, option) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(
                                            option.tag +
                                                (if (option.prerelease) " · Beta" else " · Stable") +
                                                (releaseDateLabel(option.publishedAt)?.let { " · $it" } ?: ""),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            option.assetName + " · " +
                                                GitHubAppUpdateRepository.formatAssetSize(option.assetSize) +
                                                (if (option.isDowngradeOrSame) " · downgrade/same as installed" else ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissOlderVersions) { Text("Close") }
            }
        )
    }

    downgrade?.let { state ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDowngrade,
            title = { Text("Downgrade · ${state.app.repository}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Installed version: ${state.app.installedVersionName ?: "unknown"}. " +
                            "Only older releases are listed. This is separate from updates: " +
                            "nothing here is installed automatically. Versions are compared " +
                            "by release tag; the real version code is verified after download.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        state.loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(22.dp))
                            Text("Loading older releases…")
                        }
                        state.error != null -> Text(state.error)
                        else -> LazyColumn(
                            Modifier.fillMaxWidth().heightIn(max = 420.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            items(state.options.withIndex().toList(), key = { (index, option) -> "downgrade-" + index.toString() + "|" + option.tag + "|" + option.assetName }) { (_, option) ->
                                TextButton(
                                    onClick = { viewModel.requestDowngrade(option) },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(Modifier.fillMaxWidth()) {
                                        Text(
                                            option.tag +
                                                (if (option.prerelease) " · prerelease" else "") +
                                                (releaseDateLabel(option.publishedAt)?.let { " · $it" } ?: ""),
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            option.assetName + " · " +
                                                GitHubAppUpdateRepository.formatAssetSize(option.assetSize) +
                                                " · downgrade",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::dismissDowngrade) { Text("Close") }
            }
        )
        state.pendingConfirmation?.let { option ->
            AlertDialog(
                onDismissRequest = viewModel::cancelDowngradeConfirmation,
                title = { Text("Downgrade to ${option.tag}?") },
                text = {
                    Text(
                        "Android does not allow installing an older version over a newer one. " +
                            "After the download, approve the downgrade review in Downloads, " +
                            "uninstall the newer app first, then install this APK. " +
                            "Uninstalling usually deletes the app's data. The APK must have " +
                            "the same signing certificate as the installed app, and its real " +
                            "version code is verified after download. GitHub Rock will not " +
                            "uninstall anything for you."
                    )
                },
                confirmButton = {
                    TextButton(onClick = viewModel::confirmDowngrade) { Text("Download downgrade") }
                },
                dismissButton = {
                    TextButton(onClick = viewModel::cancelDowngradeConfirmation) { Text("Cancel") }
                }
            )
        }
    }

    starredPicker?.let { state ->
        val filter = runCatching { StarredPickerFilter.valueOf(starredFilter) }
            .getOrDefault(StarredPickerFilter.ALL)
        val visibleStarred = remember(state.items, starredQuery, filter) {
            StarredPicker.filter(state.items, starredQuery, filter)
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissStarredPicker,
            title = { Text("Add from starred") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Choose starred repositories to track for app updates. " +
                            "The APK badge means the latest release really has an .apk file; " +
                            "badges are checked ${StarredPicker.BADGE_BATCH_SIZE} at a time " +
                            "to protect the GitHub rate limit.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        state.loading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(Modifier.size(22.dp))
                            Text("Loading all starred repositories…")
                        }
                        state.error != null -> Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(state.error)
                            OutlinedButton(onClick = viewModel::reloadStarredPicker) {
                                Text("Try again")
                            }
                        }
                        state.items.isEmpty() -> Text(
                            "No starred repositories found. Star an app repository on " +
                                "GitHub, then open this again."
                        )
                        else -> {
                            RockSearchBar(
                                query = starredQuery,
                                onQueryChange = { starredQuery = it },
                                placeholder = "Search starred…"
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                RockFilterPill(
                                    selected = filter == StarredPickerFilter.ALL,
                                    label = "All (${state.items.size})",
                                    onClick = { starredFilter = StarredPickerFilter.ALL.name }
                                )
                                RockFilterPill(
                                    selected = filter == StarredPickerFilter.APK_ONLY,
                                    label = "APK (${state.items.count { it.badge == ApkBadge.HAS_APK }})",
                                    onClick = { starredFilter = StarredPickerFilter.APK_ONLY.name }
                                )
                                RockFilterPill(
                                    selected = filter == StarredPickerFilter.NOT_TRACKED,
                                    label = "Not tracked",
                                    onClick = { starredFilter = StarredPickerFilter.NOT_TRACKED.name }
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TextButton(
                                    onClick = { viewModel.selectVisibleStarred(visibleStarred) },
                                    enabled = !state.adding &&
                                        visibleStarred.any { !it.alreadyTracked }
                                ) { Text("Select shown") }
                                TextButton(
                                    onClick = viewModel::clearStarredSelection,
                                    enabled = !state.adding && state.selectedIds.isNotEmpty()
                                ) { Text("Clear") }
                                TextButton(onClick = viewModel::reloadStarredPicker, enabled = !state.adding) {
                                    Text("Reload")
                                }
                            }
                            if (state.unknownBadgeCount > 0) {
                                OutlinedButton(
                                    onClick = {
                                        viewModel.checkStarredBadges(
                                            visibleStarred.map { it.repository.id }
                                        )
                                    },
                                    enabled = !state.checkingBadges && !state.adding,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        if (state.checkingBadges) {
                                            "Checking APK badges…"
                                        } else {
                                            "Check APK for next " +
                                                "${minOf(StarredPicker.BADGE_BATCH_SIZE, state.unknownBadgeCount)}" +
                                                " (${state.unknownBadgeCount} not checked)"
                                        }
                                    )
                                }
                            } else if (state.checkingBadges) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(Modifier.size(20.dp))
                                    Text("Checking APK badges…")
                                }
                            }
                            state.notice?.let { notice ->
                                Text(
                                    notice,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (visibleStarred.isEmpty()) {
                                Text(
                                    if (filter == StarredPickerFilter.APK_ONLY &&
                                        state.unknownBadgeCount > 0
                                    ) {
                                        "No APK badge proven yet for this search. " +
                                            "Tap Check APK above to check the next batch."
                                    } else {
                                        "Nothing matches this search/filter."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                LazyColumn(
                                    Modifier.fillMaxWidth().heightIn(max = 380.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    items(
                                        visibleStarred,
                                        key = { it.repository.id }
                                    ) { item ->
                                        StarredPickerRow(
                                            item = item,
                                            selected = item.repository.id in state.selectedIds,
                                            checking = state.checkingBadges,
                                            enabled = !state.adding,
                                            onToggle = { viewModel.toggleStarredSelection(item) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::addSelectedStarred,
                    enabled = !state.loading && !state.adding && state.selectedIds.isNotEmpty()
                ) {
                    Text(
                        if (state.adding) {
                            "Adding…"
                        } else {
                            "Add selected (${state.selectedIds.size})"
                        }
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissStarredPicker,
                    enabled = !state.adding
                ) { Text("Close") }
            }
        )
    }

    externalActionMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { externalActionMessage = null },
            title = { Text("Action unavailable") },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { externalActionMessage = null }) { Text("Close") } }
        )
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
                .sortedBy { it.label.lowercase(Locale.ROOT) }
        }.getOrDefault(emptyList())
    }

    val visibleApps = remember(apps, search, filter, sort, hideNonInstalled) {
        (if (filter == "Install") apps else UpdateHealth.visible(apps, hideNonInstalled)).filter { app ->
            val matchesSearch = search.isBlank() ||
                app.repository.contains(search, true) ||
                app.owner.contains(search, true) ||
                app.packageName.orEmpty().contains(search, true)
            val hasUpdate = hasPendingAppUpdate(app)
            matchesSearch && when (filter) {
                "Updates" -> hasUpdate
                "Install" -> isInstallableDownload(app)
                "Up to date" -> !hasUpdate && !isInstallableDownload(app)
                else -> true
            }
        }.let { list ->
            when (sort) {
                "Name" -> list.sortedBy { it.repository.lowercase(Locale.ROOT) }
                "Recently checked" -> list.sortedByDescending { it.lastCheckedAt ?: 0L }
                else -> list.sortedByDescending { it.createdAt }
            }
        }
    }

    val health = remember(apps) { UpdateHealth.summarize(apps) }
    val updateCount = apps.count(::hasPendingAppUpdate)
    // Hoisted out of the LazyColumn item below so the filter row keeps its
    // horizontal scroll position when the item leaves composition.
    val filterScrollState = rememberScrollState()
    // Single scrolling list for the whole App updates screen: header, link
    // form, actions, search/filters, health/update cards and the app cards
    // all scroll together. Previously a fixed Column held every control and
    // only the inner app list (weight) could scroll, so on smaller phones /
    // large font scales the controls filled the screen and the list and
    // lower buttons were clipped and unreachable.
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = RockSpacing.screen),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(top = RockSpacing.sm, bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        item(key = "app-updates-header") {
        // Compact glass header: title stays on one line at any DPI/font scale,
        // actions sit in one pill so they never squeeze the title.
        // MIUI-style floating pill header: back, title and actions in one
        // soft translucent capsule, as in HyperOS app lists.
        Surface(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.xl),
            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .82f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
        ) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onBack,
                    modifier = Modifier.size(44.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .85f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", modifier = Modifier.size(20.dp))
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = .14f)) {
                        Text(
                            "RELEASES",
                            Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                    Text(
                        "App updates",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        "Checked " + lastCheckedLabel(apps.mapNotNull { it.lastCheckedAt }.maxOrNull()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { showLinkForm = !showLinkForm }) {
                            Icon(Icons.Default.Add, contentDescription = "Add app for updates")
                        }
                        IconButton(onClick = viewModel::checkAll, enabled = apps.isNotEmpty() && busyIds.isEmpty()) {
                            Icon(Icons.Default.Refresh, contentDescription = "Check all apps")
                        }
                        Box {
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
                                    viewModel.openStarredPicker()
                                })
                                DropdownMenuItem(text = { Text("Ignored updates") }, onClick = {
                                    showLibraryMenu = false
                                    onOpenIgnoredUpdates()
                                })
                                DropdownMenuItem(text = { Text("Update history") }, onClick = {
                                    showLibraryMenu = false
                                    onOpenUpdateHistory()
                                })
                            }
                        }
                    }
                }
            }
        }

        }
        item(key = "app-updates-link-form") {
        if (showLinkForm || apps.isEmpty()) {
        RockExpressiveHeroCard(contentPadding = androidx.compose.foundation.layout.PaddingValues(RockSpacing.md)) {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(Modifier.size(42.dp), shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.primaryContainer) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Android, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer) }
                    }
                    Text("Link app to repository", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text("Choose an installed app, then add its public GitHub, GitLab, Codeberg, Forgejo or Gitea repository, its F-Droid or IzzyOnDroid package page, or a direct HTTPS APK link.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { showInstalledPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Android, contentDescription = null)
                    Text(if (packageName.isBlank()) "Scan installed apps" else "Selected: $packageName")
                }
                OutlinedButton(onClick = viewModel::openStarredPicker, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.Search, contentDescription = null)
                    Text("Add from starred repositories")
                }
                OutlinedTextField(
                    value = sourceUrl,
                    onValueChange = { sourceUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Source URL (GitHub / GitLab / Codeberg / F-Droid / IzzyOnDroid / direct APK)") },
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
        }
        }
        item(key = "app-updates-search") {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        RockSearchBar(
            query = search,
            onQueryChange = { search = it },
            placeholder = "Search apps…"
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            Row(
                Modifier.weight(1f).horizontalScroll(filterScrollState),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val updatesTotal = apps.count(::hasPendingAppUpdate)
                listOf(
                    "All" to apps.size,
                    "Updates" to updatesTotal,
                    "Install" to apps.count(::isInstallableDownload),
                    "Up to date" to (apps.size - updatesTotal - apps.count(::isInstallableDownload)).coerceAtLeast(0)
                ).forEach { (option, count) ->
                    RockFilterPill(
                        selected = filter == option,
                        label = "$option · $count",
                        onClick = { filter = option }
                    )
                }
            }
            Box {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = .8f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
                ) {
                    IconButton(onClick = { showSortMenu = true }) { Icon(Icons.Default.Sort, contentDescription = "Sort apps") }
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    listOf("Recently added", "Recently checked", "Name").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { sort = option; showSortMenu = false })
                    }
                }
            }
        }
        }
        }
        item(key = "app-updates-health") {
        if (apps.isNotEmpty()) {
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.xl),
                color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = .72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Update health", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        "${health.healthy} of ${health.total} healthy" +
                            (if (health.notInstalled > 0) " · ${health.notInstalled} not installed" else "") +
                            (if (health.notLinked > 0) " · ${health.notLinked} not linked to an installed app" +
                                (if (apps.any { it.packageName.isNullOrBlank() && isInstallableDownload(it) }) " (tap Install filter to download)" else "") else "") +
                            (if (health.noCertificateHash > 0) " · ${health.noCertificateHash} without a trusted certificate hash" else "") +
                            (if (health.multipleSources > 0) " · ${health.multipleSources} with several sources for one package" else ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            "Hide non-installed apps",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Switch(
                            checked = hideNonInstalled,
                            onCheckedChange = viewModel::setHideNonInstalledApps
                        )
                    }
                }
            }
        }

        }
        item(key = "app-updates-update-all") {
        val upToDateCount = apps.count { !hasPendingAppUpdate(it) }
        val currentRow = updateSession.currentAppId?.let { id ->
            apps.firstOrNull { it.id == id }?.let { app ->
                downloadRows.firstOrNull { TrackedAppsViewModel.matchesApp(it, app) }
            }
        }
        val currentPercent = currentRow?.let { row ->
            if (row.totalBytes > 0) ((row.downloadedBytes * 100) / row.totalBytes).toInt().coerceIn(0, 100) else null
        }
        Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.xl),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = .5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .35f))
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    when {
                        updateSession.checking -> "Checking for updates…"
                        updateCount > 0 -> "$updateCount update${if (updateCount == 1) "" else "s"} available"
                        apps.isEmpty() -> "No linked apps yet"
                        else -> "All linked apps are up to date"
                    },
                    style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold
                )
                Text("Checked " + lastCheckedLabel(apps.mapNotNull { it.lastCheckedAt }.maxOrNull()) +
                    " · Review or update everything at once",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (updateSession.running && updateSession.total > 0) {
                    Text("Updating ${updateSession.currentIndex} of ${updateSession.total}" +
                        (updateSession.currentName?.let { " · Currently: $it" } ?: "") +
                        (currentPercent?.let { " · $it%" } ?: ""),
                        fontWeight = FontWeight.Bold)
                    if (currentPercent != null) {
                        LinearProgressIndicator(progress = { currentPercent / 100f },
                            modifier = Modifier.fillMaxWidth())
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                    OutlinedButton(onClick = viewModel::cancelUpdateAll,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50)) { Text("Cancel") }
                } else if (updateCount > 0) {
                    Button(onClick = viewModel::updateAll, enabled = busyIds.isEmpty() && !updateSession.checking,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50)) { Text("Update all") }
                } else if (apps.isNotEmpty()) {
                    OutlinedButton(onClick = viewModel::checkAll, enabled = busyIds.isEmpty() && !updateSession.checking,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50)) { Text("Check again") }
                }
                if (apps.isNotEmpty()) {
                    Text("$upToDateCount other app${if (upToDateCount == 1) " is" else "s are"} up to date",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        }
        item(key = "app-updates-scope") {
        Surface(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.xl),
            color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = .72f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
        ) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Update detection scope", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "Updates are checked for apps installed on this phone and linked to a GitHub, GitLab, Codeberg, Forgejo or Gitea repository, F-Droid, IzzyOnDroid, or a direct APK link. " +
                    "Choose Stable or Beta on each app. Downloads show the same progress here and on the Downloads page. " +
                    "Android installs are completed by the system installer after your confirmation.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(onClick = onManageAllApps, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50)) { Text("Manage all apps", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    Button(onClick = onScanPhoneApps, modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                        shape = RoundedCornerShape(50)) { Text("Scan phone apps", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                }
            }
        }
        }
        if (visibleApps.isEmpty()) {
            item(key = "app-updates-empty") {
            RockEmptyStateCard(
                icon = Icons.Default.Android,
                title = if (apps.isEmpty()) "No linked apps yet" else "No matching apps",
                subtitle = if (apps.isEmpty()) "Tap Add installed app, choose an installed app, then paste its GitHub, GitLab, Codeberg, Forgejo or Gitea repository URL, its F-Droid or IzzyOnDroid package page, or a direct HTTPS APK link, and tap Link and check releases. New versions will then appear here with Download and Install." else "Change the search or filter to see more apps.",
                actionLabel = if (apps.isEmpty()) "Add installed app" else null,
                onAction = if (apps.isEmpty()) { { showInstalledPicker = true } } else null
            )
            }
        } else {
            val updateApps = visibleApps.filter(::hasPendingAppUpdate)
            val otherApps = visibleApps - updateApps.toSet()
            if (updateApps.isNotEmpty()) {
                item(key = "updates-header") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Updates available", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.primary.copy(alpha = .15f)) {
                            Text(
                                "${updateApps.size}",
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
            run {
                items(updateApps, key = { "update-" + it.id }) { app ->
                    TrackedAppCard(
                        app = app,
                        busy = app.id in busyIds,
                        download = downloadRows.firstOrNull { TrackedAppsViewModel.matchesApp(it, app) },
                        onCancelDownload = { viewModel.cancelDownload(app) },
                        onCheck = { viewModel.check(app) },
                        onDownload = { viewModel.download(app) },
                        onIgnoreUpdate = { viewModel.ignoreUpdate(app) },
                        onSkipRebuilt = { viewModel.skipRebuilt(app) },
                        onUnignoreUpdate = { viewModel.unignoreUpdate(app) },
                        onIgnorePermanently = { viewModel.ignorePermanently(app) },
                        onUnignorePermanently = { viewModel.unignorePermanently(app) },
                        onRemove = { viewModel.remove(app) },
                        onSetChannel = { pre, pattern -> viewModel.setUpdateChannel(app, pre, pattern) },
                        onAddAnotherApp = { pattern -> viewModel.addAnotherApp(app, pattern) },
                        onSetPinnedVariant = { pinned -> viewModel.setPinnedVariant(app, pinned) },
                        onSetChecksEnabled = { enabled -> viewModel.setChecksEnabled(app, enabled) },
                        onOlderVersions = { viewModel.loadOlderVersions(app) },
                        onDowngrade = { viewModel.loadDowngrades(app) },
                        onOpen = {
                            val pkg = app.packageName
                            val launchIntent = pkg?.let { packageManager.getLaunchIntentForPackage(it) }
                            if (launchIntent == null) {
                                externalActionMessage = "This app cannot be opened from here. It may not be installed, or it has no launcher screen."
                            } else {
                                runCatching { context.startActivity(launchIntent) }
                                    .onFailure { externalActionMessage = "Could not open this app: " + (it.message ?: it.javaClass.simpleName) }
                            }
                        },
                        onUninstall = {
                            val pkg = app.packageName
                            if (pkg.isNullOrBlank()) {
                                externalActionMessage = "Link the installed app first, then uninstall can open."
                            } else {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))
                                }.onFailure {
                                    externalActionMessage = "Uninstall could not open: " + (it.message ?: it.javaClass.simpleName)
                                }
                            }
                        }
                    )
                }
            }
            if (otherApps.isNotEmpty()) {
                item(key = "up-to-date-header") {
                    Row(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(if (filter == "Install") "Install" else "Up to date", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .7f)) {
                            Text(
                                "${otherApps.size}",
                                Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                items(otherApps, key = { "other-" + it.id }) { app ->
                    TrackedAppCard(
                        app = app,
                        busy = app.id in busyIds,
                        download = downloadRows.firstOrNull { TrackedAppsViewModel.matchesApp(it, app) },
                        onCancelDownload = { viewModel.cancelDownload(app) },
                        onCheck = { viewModel.check(app) },
                        onDownload = { viewModel.download(app) },
                        onIgnoreUpdate = { viewModel.ignoreUpdate(app) },
                        onSkipRebuilt = { viewModel.skipRebuilt(app) },
                        onUnignoreUpdate = { viewModel.unignoreUpdate(app) },
                        onIgnorePermanently = { viewModel.ignorePermanently(app) },
                        onUnignorePermanently = { viewModel.unignorePermanently(app) },
                        onRemove = { viewModel.remove(app) },
                        onSetChannel = { pre, pattern -> viewModel.setUpdateChannel(app, pre, pattern) },
                        onAddAnotherApp = { pattern -> viewModel.addAnotherApp(app, pattern) },
                        onSetPinnedVariant = { pinned -> viewModel.setPinnedVariant(app, pinned) },
                        onSetChecksEnabled = { enabled -> viewModel.setChecksEnabled(app, enabled) },
                        onOlderVersions = { viewModel.loadOlderVersions(app) },
                        onDowngrade = { viewModel.loadDowngrades(app) },
                        onOpen = {
                            val pkg = app.packageName
                            val launchIntent = pkg?.let { packageManager.getLaunchIntentForPackage(it) }
                            if (launchIntent == null) {
                                externalActionMessage = "This app cannot be opened from here. It may not be installed, or it has no launcher screen."
                            } else {
                                runCatching { context.startActivity(launchIntent) }
                                    .onFailure { externalActionMessage = "Could not open this app: " + (it.message ?: it.javaClass.simpleName) }
                            }
                        },
                        onUninstall = {
                            val pkg = app.packageName
                            if (pkg.isNullOrBlank()) {
                                externalActionMessage = "Link the installed app first, then uninstall can open."
                            } else {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:$pkg")))
                                }.onFailure {
                                    externalActionMessage = "Uninstall could not open: " + (it.message ?: it.javaClass.simpleName)
                                }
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
                    LazyColumn(
                        Modifier.heightIn(max = 440.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(installedApps.filter { it.label.contains(installedSearch, true) || it.packageName.contains(installedSearch, true) }, key = { it.packageName }) { item ->
                            // Same MIUI app-row style as the tracked list:
                            // rounded icon, bold name, muted package/version.
                            Surface(
                                onClick = {
                                    packageName = item.packageName
                                    installedVersion = item.versionName.orEmpty()
                                    showInstalledPicker = false
                                    showLinkForm = true
                                    installedSearch = ""
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(RockRadius.xl),
                                color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .82f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    InstalledAppIcon(item.packageName)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                        Text(item.label, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(item.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        val linked = apps.any { it.packageName == item.packageName }
                                        Text(
                                            "Version ${item.versionName ?: "unknown"} · " +
                                                if (linked) "already linked for updates"
                                                else "not linked yet — tap to add its update source",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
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
private fun InstalledAppIcon(packageName: String) {
    val context = LocalContext.current
    val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(packageName)
                val width = drawable.intrinsicWidth.coerceIn(1, 192)
                val height = drawable.intrinsicHeight.coerceIn(1, 192)
                val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                val canvas = android.graphics.Canvas(bitmap)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
                bitmap.asImageBitmap()
            }.getOrNull()
        }
    }
    Surface(Modifier.size(48.dp), shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)) {
        Box(contentAlignment = Alignment.Center) {
            val loaded = icon
            if (loaded != null) {
                Image(loaded, contentDescription = null, modifier = Modifier.size(40.dp))
            } else {
                Icon(Icons.Default.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(26.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TrackedAppCard(
    app: TrackedAppEntity,
    busy: Boolean,
    download: DownloadEntity? = null,
    onCancelDownload: () -> Unit = {},
    onCheck: () -> Unit,
    onDownload: () -> Unit,
    onIgnoreUpdate: () -> Unit,
    onSkipRebuilt: () -> Unit,
    onUnignoreUpdate: () -> Unit,
    onIgnorePermanently: () -> Unit,
    onUnignorePermanently: () -> Unit,
    onRemove: () -> Unit,
    onOpen: () -> Unit,
    onUninstall: () -> Unit,
    onSetChannel: (Boolean, String?) -> Unit = { _, _ -> },
    onAddAnotherApp: (String) -> Unit = {},
    onSetPinnedVariant: (Boolean) -> Unit = {},
    onSetChecksEnabled: (Boolean) -> Unit = {},
    onOlderVersions: () -> Unit = {},
    onDowngrade: () -> Unit = {}
) {
    val hasUpdate = hasPendingAppUpdate(app)
    val context = LocalContext.current
    var showCardMenu by remember { mutableStateOf(false) }
    var externalPrompt by remember { mutableStateOf<ExternalActionResult?>(null) }
    fun handleExternal(result: ExternalActionResult) {
        if (result !is ExternalActionResult.Started) externalPrompt = result
    }
    var showAssetFilter by remember { mutableStateOf(false) }
    var showAddAnotherApp by remember { mutableStateOf(false) }
    var anotherAppFilterText by remember(app.id) { mutableStateOf("") }
    var assetFilterText by remember(app.id, app.assetPattern) { mutableStateOf(app.assetPattern.orEmpty()) }
    val appLabel = remember(app.packageName, app.repository) {
        app.packageName?.let { pkg ->
            runCatching {
                @Suppress("DEPRECATION")
                val info = context.packageManager.getApplicationInfo(pkg, 0)
                context.packageManager.getApplicationLabel(info).toString()
            }.getOrNull()
        }?.takeIf(String::isNotBlank) ?: app.repository
    }
    val appIcon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            app.packageName?.let { pkg ->
                runCatching {
                    val drawable = context.packageManager.getApplicationIcon(pkg)
                    val width = drawable.intrinsicWidth.coerceIn(1, 192)
                    val height = drawable.intrinsicHeight.coerceIn(1, 192)
                    val bitmap = android.graphics.Bitmap.createBitmap(width, height, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bitmap)
                    drawable.setBounds(0, 0, width, height)
                    drawable.draw(canvas)
                    bitmap.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    if (showAssetFilter) {
        AlertDialog(
            onDismissRequest = { showAssetFilter = false },
            title = { Text("APK file filter") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Only APK files matching this are downloaded for ${app.repository}. Use plain text like arm64, or * as a wildcard like *universal*.apk. Leave empty for automatic choice.")
                    OutlinedTextField(
                        value = assetFilterText,
                        onValueChange = { assetFilterText = it },
                        label = { Text("File name filter") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showAssetFilter = false
                    onSetChannel(app.includePrereleases, assetFilterText.trim().ifBlank { null })
                }) { Text("Save and check") }
            },
            dismissButton = {
                TextButton(onClick = { showAssetFilter = false }) { Text("Cancel") }
            }
        )
    }
    if (showAddAnotherApp) {
        AlertDialog(
            onDismissRequest = { showAddAnotherApp = false },
            title = { Text("Add another app") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${app.repository} may publish more than one app. Enter the APK file filter for the other app, for example photos or *photos*.apk. It is tracked and updated separately from this app.")
                    OutlinedTextField(
                        value = anotherAppFilterText,
                        onValueChange = { anotherAppFilterText = it },
                        label = { Text("APK file filter") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = anotherAppFilterText.isNotBlank(),
                    onClick = {
                        showAddAnotherApp = false
                        onAddAnotherApp(anotherAppFilterText.trim())
                        anotherAppFilterText = ""
                    }
                ) { Text("Add and check") }
            },
            dismissButton = {
                TextButton(onClick = { showAddAnotherApp = false }) { Text("Cancel") }
            }
        )
    }
    ExternalActionPrompt(externalPrompt) { externalPrompt = null }
    val clipboard = LocalClipboardManager.current
    // MIUI/HyperOS app-row style: one soft translucent card per app, a large
    // rounded-square icon, bold name over muted package / version / signature
    // lines, and small plain action icons stacked on the right. Every action
    // below the header row is unchanged.
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.xl), color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = .82f), border = BorderStroke(1.dp, if (hasUpdate) MaterialTheme.colorScheme.primary.copy(alpha = .45f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .35f))) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(Modifier.size(56.dp), shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)) {
                    Box(contentAlignment = Alignment.Center) {
                        val loadedIcon = appIcon
                        if (loadedIcon != null) {
                            Image(loadedIcon, contentDescription = null, modifier = Modifier.size(48.dp))
                        } else {
                            Icon(Icons.Default.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(30.dp))
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(appLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(app.packageName ?: "${app.owner} · ${app.repository}" + (app.assetPattern?.takeIf(String::isNotBlank)?.let { " · APK filter: $it" } ?: ""), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        "Version " + (app.installedVersionName?.takeIf(String::isNotBlank) ?: "not linked") +
                            (app.latestVersionName?.takeIf(String::isNotBlank)?.let { " → $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (app.packageName != null) {
                        Text("${app.owner} · ${app.repository}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (busy) CircularProgressIndicator(Modifier.size(22.dp).padding(4.dp))
                else IconButton(onClick = onCheck) {
                    Icon(Icons.Default.Refresh, contentDescription = "Check updates", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Box {
                    IconButton(onClick = { showCardMenu = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "More actions for $appLabel", modifier = Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    DropdownMenu(expanded = showCardMenu, onDismissRequest = { showCardMenu = false }) {
                        DropdownMenuItem(text = { Text("Check for updates") }, onClick = { showCardMenu = false; onCheck() })
                        if (app.packageName != null) {
                            DropdownMenuItem(text = { Text("Open app") }, onClick = { showCardMenu = false; onOpen() })
                            DropdownMenuItem(text = { Text("Uninstall") }, onClick = { showCardMenu = false; onUninstall() })
                        }
                        if (app.rebuiltUpdateAvailable && hasUpdate) {
                            DropdownMenuItem(text = { Text("Skip this rebuilt file") }, onClick = { showCardMenu = false; onSkipRebuilt() })
                        }
                        DropdownMenuItem(
                            text = { Text(if (app.enabled) "Pause update checks" else "Resume update checks") },
                            onClick = { showCardMenu = false; onSetChecksEnabled(!app.enabled) }
                        )
                        if (hasUpdate) {
                            DropdownMenuItem(text = { Text("Skip this version") }, onClick = { showCardMenu = false; onIgnoreUpdate() })
                        }
                        if (app.permanentlyIgnored) {
                            DropdownMenuItem(text = { Text("Restore updates") }, onClick = { showCardMenu = false; onUnignorePermanently() })
                        } else {
                            DropdownMenuItem(text = { Text("Ignore permanently") }, onClick = { showCardMenu = false; onIgnorePermanently() })
                        }
                        DropdownMenuItem(
                            text = { Text(if (app.includePrereleases) "Channel: Beta (tap for Stable)" else "Channel: Stable (tap for Beta)") },
                            onClick = { showCardMenu = false; onSetChannel(!app.includePrereleases, app.assetPattern) }
                        )
                        DropdownMenuItem(
                            text = { Text(if (app.assetPattern.isNullOrBlank()) "Set APK file filter…" else "APK filter: ${app.assetPattern}") },
                            onClick = { showCardMenu = false; showAssetFilter = true }
                        )
                        if (app.pinnedAssetVariant.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text("Pin this APK variant") },
                                onClick = { showCardMenu = false; onSetPinnedVariant(true) }
                            )
                        } else {
                            DropdownMenuItem(
                                text = { Text("Pinned: ${GitHubAppUpdateRepository.assetVariantLabel(app.pinnedAssetVariant)} (tap to unpin)") },
                                onClick = { showCardMenu = false; onSetPinnedVariant(false) }
                            )
                        }
                        DropdownMenuItem(text = { Text("Add another app from this repository…") }, onClick = { showCardMenu = false; showAddAnotherApp = true })
                        DropdownMenuItem(text = { Text("All versions (Stable / Beta)…") }, onClick = { showCardMenu = false; onOlderVersions() })
                        if (!app.installedVersionName.isNullOrBlank() && !app.packageName.isNullOrBlank()) {
                            DropdownMenuItem(text = { Text("Downgrade…") }, onClick = { showCardMenu = false; onDowngrade() })
                        }
                        DropdownMenuItem(text = { Text("Unlink update source") }, onClick = { showCardMenu = false; onRemove() })
                    }
                }
                }
            }
            Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(50), color = if (hasUpdate) MaterialTheme.colorScheme.primary.copy(alpha = .14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .55f)) {
                Text(
                    when {
                        app.permanentlyIgnored -> "Permanently ignored"
                        !app.enabled -> "Update checks paused — manual check still works"
                        app.latestVersionName == null -> "Not checked yet — tap the refresh icon"
                        app.packageName.isNullOrBlank() && app.latestApkUrl != null ->
                            "Latest ${app.latestVersionName} · not linked — tap Download to install"
                        app.packageName.isNullOrBlank() ->
                            "Latest ${app.latestVersionName} · not linked — link the installed app"
                        app.installedVersionName.isNullOrBlank() ->
                            "Latest ${app.latestVersionName} · app not installed on this phone"
                        app.rebuiltUpdateAvailable && hasUpdate -> "Rebuilt release available · same version ${app.latestVersionName}"
                        hasUpdate -> "Update available · ${app.installedVersionName} → ${app.latestVersionName}"
                        else -> "Up to date · installed ${app.installedVersionName}"
                    },
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (hasUpdate) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!app.latestVersionName.isNullOrBlank()) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        Modifier.weight(1f),
                        shape = RoundedCornerShape(RockRadius.lg),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .5f)
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("INSTALLED", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            Text(
                                app.installedVersionName?.takeIf(String::isNotBlank) ?: "Not linked",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        Modifier.weight(1f),
                        shape = RoundedCornerShape(RockRadius.lg),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = .12f)
                    ) {
                        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text("LATEST", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                            Text(
                                app.latestVersionName + (releaseDateLabel(app.latestReleasePublishedAt)?.let { " · $it" } ?: ""),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            if (app.rebuiltUpdateAvailable) {
                Text(
                    "Release file rebuilt under the same version · " +
                        com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository.formatAssetSize(app.latestAssetSize) +
                        " · " + com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository.verificationLabel(app.latestAssetDigest),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            app.lastCheckedAt?.let { checkedAt ->
                Text(
                    "Last checked " + java.time.format.DateTimeFormatter
                        .ofPattern("dd MMM yyyy · h:mm a 'IST'", java.util.Locale.ENGLISH)
                        .withZone(java.time.ZoneId.of("Asia/Kolkata"))
                        .format(java.time.Instant.ofEpochMilli(checkedAt)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            app.releaseNotes?.takeIf(String::isNotBlank)?.let { notes ->
                var expanded by rememberSaveable(app.id) { mutableStateOf(false) }
                OutlinedButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Text(if (expanded) "Hide what's new" else "What's new", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (expanded) {
                    Text(
                        notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        overflow = TextOverflow.Visible
                    )
                }
            }
            if (app.latestApkUrl == null && app.latestVersionName != null) {
                Text("No APK asset found in the latest stable release.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Channel", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                RockFilterPill(selected = !app.includePrereleases, label = "Stable",
                    onClick = { if (app.includePrereleases) onSetChannel(false, app.assetPattern) })
                RockFilterPill(selected = app.includePrereleases, label = "Beta",
                    onClick = { if (!app.includePrereleases) onSetChannel(true, app.assetPattern) })
                Text(if (app.latestIsPrerelease) "Latest: Beta" else "Latest: Stable",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            download?.takeIf { it.state in TrackedAppsViewModel.ACTIVE_DOWNLOAD_STATES }?.let { row ->
                val percent = if (row.totalBytes > 0)
                    ((row.downloadedBytes * 100) / row.totalBytes).toInt().coerceIn(0, 100) else null
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(if (percent != null) "Downloading $percent%" else "Downloading…",
                        fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = onCancelDownload) { Text("Cancel") }
                }
                if (percent != null) LinearProgressIndicator(progress = { percent / 100f },
                    modifier = Modifier.fillMaxWidth())
                else LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onDownload,
                    enabled = app.latestApkUrl != null,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null)
                    Spacer(Modifier.size(6.dp))
                    Text(if (hasUpdate) "Download update" else if (isInstallableDownload(app)) "Download & install" else "Download", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onRemove,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                    shape = RoundedCornerShape(50)
                ) { Text("Unlink", maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            if (app.packageName != null) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = onOpen, modifier = Modifier.weight(1f)) { Text("Open") }
                    TextButton(onClick = onUninstall, modifier = Modifier.weight(1f)) { Text("Uninstall") }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                app.latestReleaseUrl?.takeIf(String::isNotBlank)?.let { url ->
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            .onFailure { handleExternal(ExternalActionResult.Failed("No browser could open the release notes.")) }
                    }) {
                        Text("Release notes")
                    }
                }
                TextButton(onClick = onOlderVersions) { Text("All versions (Stable / Beta)") }
                ExodusPrivacy.reportUrl(app.packageName)?.let { url ->
                    TextButton(onClick = {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            .onFailure { handleExternal(ExternalActionResult.Failed("No browser could open the tracker check.")) }
                    }) {
                        Text("Tracker check (Exodus)")
                    }
                }
                if (app.permanentlyIgnored) {
                    TextButton(onClick = onUnignorePermanently) { Text("Restore updates") }
                } else if (hasUpdate) {
                    if (app.rebuiltUpdateAvailable) {
                        TextButton(onClick = onSkipRebuilt) { Text("Skip this rebuilt file") }
                    }
                    TextButton(onClick = onIgnoreUpdate) { Text("Skip this version") }
                    TextButton(onClick = onIgnorePermanently) { Text("Ignore permanently") }
                } else if (app.ignoredVersion != null && app.ignoredVersion == app.latestVersionName) {
                    TextButton(onClick = onUnignoreUpdate) { Text("Show ignored update") }
                }
            }
        }
    }
}


private fun lastCheckedLabel(timestamp: Long?): String {
    if (timestamp == null) return "not yet"
    val elapsed = System.currentTimeMillis() - timestamp
    return when {
        elapsed < 60_000 -> "just now"
        elapsed < 3_600_000 -> "${elapsed / 60_000} min ago"
        elapsed < 86_400_000 -> "${elapsed / 3_600_000} h ago"
        else -> android.text.format.DateUtils.getRelativeTimeSpanString(
            timestamp, System.currentTimeMillis(), android.text.format.DateUtils.DAY_IN_MILLIS
        ).toString()
    }
}

private fun releaseDateLabel(publishedAt: String?): String? {
    if (publishedAt.isNullOrBlank()) return null
    return runCatching {
        java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
            .withZone(java.time.ZoneId.of("Asia/Kolkata"))
            .format(java.time.Instant.parse(publishedAt))
    }.getOrNull()
}

/** One starred repository row: select box, name, meta and proven APK badge. */
@Composable
private fun StarredPickerRow(
    item: StarredPickerItem,
    selected: Boolean,
    checking: Boolean,
    enabled: Boolean,
    onToggle: () -> Unit
) {
    val repository = item.repository
    Surface(
        onClick = onToggle,
        enabled = enabled && !item.alreadyTracked,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.md),
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        border = BorderStroke(
            1.dp,
            if (selected) {
                MaterialTheme.colorScheme.primary.copy(alpha = .55f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f)
            }
        )
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Checkbox(
                checked = selected || item.alreadyTracked,
                onCheckedChange = { onToggle() },
                enabled = enabled && !item.alreadyTracked
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    item.fullName,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                repository.description?.takeIf(String::isNotBlank)?.let { description ->
                    Text(
                        description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    buildString {
                        append("★ ${repository.stars}")
                        repository.language?.takeIf(String::isNotBlank)?.let { append(" · $it") }
                        item.latestTag?.takeIf(String::isNotBlank)?.let { append(" · $it") }
                        if (repository.archived) append(" · Archived")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.alreadyTracked) {
                    StarredBadgePill("Tracked", tracked = true)
                }
                when (item.badge) {
                    ApkBadge.HAS_APK -> StarredBadgePill("APK", tracked = false)
                    ApkBadge.NO_APK -> StarredBadgePill("No APK", tracked = false, muted = true)
                    ApkBadge.NO_RELEASE -> StarredBadgePill("No release", tracked = false, muted = true)
                    ApkBadge.FAILED -> StarredBadgePill("Check failed", tracked = false, muted = true)
                    ApkBadge.UNKNOWN -> StarredBadgePill(
                        if (checking) "Checking…" else "APK?",
                        tracked = false,
                        muted = true
                    )
                }
            }
        }
    }
}

@Composable
private fun StarredBadgePill(label: String, tracked: Boolean, muted: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(50),
        color = when {
            tracked -> MaterialTheme.colorScheme.secondaryContainer
            muted -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.primary
        }
    ) {
        Text(
            label,
            Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = when {
                tracked -> MaterialTheme.colorScheme.onSecondaryContainer
                muted -> MaterialTheme.colorScheme.onSurfaceVariant
                else -> MaterialTheme.colorScheme.onPrimary
            },
            maxLines = 1
        )
    }
}
