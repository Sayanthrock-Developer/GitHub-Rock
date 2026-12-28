package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.graphicsLayer
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.util.ApkInspection
import com.sayanthrock.githubrock.core.util.ExternalActionResult
import com.sayanthrock.githubrock.core.util.ExternalAppActions
import com.sayanthrock.githubrock.ui.components.ExternalActionPrompt
import com.sayanthrock.githubrock.core.util.InstalledApkState
import com.sayanthrock.githubrock.core.util.InstalledApkStateResolver
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.state
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockExpressiveHeroCard
import com.sayanthrock.githubrock.ui.components.RockEyebrowLabel
import com.sayanthrock.githubrock.ui.components.RockFilterPill
import com.sayanthrock.githubrock.ui.components.RockSearchBar
import com.sayanthrock.githubrock.ui.components.RockStatTile
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

internal enum class DownloadListFilter(val label: String) {
    All("All"), Active("Active"), Completed("Completed"), Failed("Failed"), Paused("Paused"), Queued("Queued"), Applications("Apps"), Files("Files")
}

internal fun filterDownloads(downloads: List<DownloadEntity>, filter: DownloadListFilter): List<DownloadEntity> = when (filter) {
    DownloadListFilter.All -> downloads
    DownloadListFilter.Active -> downloads.filter { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.RETRYING }
    DownloadListFilter.Completed -> downloads.filter { it.state == DownloadState.COMPLETED || it.state == DownloadState.INSTALLABLE }
    DownloadListFilter.Failed -> downloads.filter { it.state == DownloadState.FAILED || it.state == DownloadState.CANCELLED }
    DownloadListFilter.Paused -> downloads.filter { it.state == DownloadState.PAUSED }
    DownloadListFilter.Queued -> downloads.filter { it.state == DownloadState.QUEUED }
    DownloadListFilter.Applications -> downloads.filter { it.isApkDownload() }
    DownloadListFilter.Files -> downloads.filterNot { it.isApkDownload() }
}

internal enum class DownloadSort(val label: String) {
    Newest("Newest"), Oldest("Oldest"), Largest("Largest"), Name("Name")
}

internal fun searchAndSortDownloads(
    downloads: List<DownloadEntity>, query: String, sort: DownloadSort
): List<DownloadEntity> {
    val filtered = if (query.isBlank()) downloads else downloads.filter { item ->
        item.fileName.contains(query, ignoreCase = true) ||
            item.repositoryFullName.orEmpty().contains(query, ignoreCase = true) ||
            item.releaseName.orEmpty().contains(query, ignoreCase = true)
    }
    return when (sort) {
        DownloadSort.Newest -> filtered.sortedByDescending { it.createdAt }
        DownloadSort.Oldest -> filtered.sortedBy { it.createdAt }
        DownloadSort.Largest -> filtered.sortedByDescending { maxOf(it.totalBytes, it.downloadedBytes) }
        DownloadSort.Name -> filtered.sortedBy { it.fileName.lowercase(Locale.ROOT) }
    }
}

internal fun preferredApplicationName(fileName: String, extractedLabel: String?): String =
    extractedLabel?.trim()?.takeIf(String::isNotBlank)
        ?: fileName.substringBeforeLast('.').replace('-', ' ').replace('_', ' ').trim().ifBlank { fileName }

internal fun downloadRepositoryOwner(repositoryFullName: String): String? =
    repositoryFullName.substringBefore('/', missingDelimiterValue = "").trim().takeIf { it.isNotBlank() }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsRedesignScreen(
    viewModel: DownloadsViewModel = hiltViewModel(),
    onOpenProfile: (String) -> Unit,
    onOpenRepository: (String, String) -> Unit = { _, _ -> },
    quickToolsHeader: (@Composable () -> Unit)? = null
) {
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var resumeTick by remember { mutableStateOf(0) }
    var appStates by remember { mutableStateOf<Map<Long, InstalledApkState>>(emptyMap()) }
    var selectedFilterName by rememberSaveable { mutableStateOf(DownloadListFilter.All.name) }
    val selectedFilter = DownloadListFilter.entries.firstOrNull { it.name == selectedFilterName } ?: DownloadListFilter.All
    var actionTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val actionTarget = actionTargetId?.let { id -> downloads.firstOrNull { it.id == id } }
    var cancelTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val cancelTarget = cancelTargetId?.let { id -> downloads.firstOrNull { it.id == id } }
    var deleteTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    val deleteTarget = deleteTargetId?.let { id -> downloads.firstOrNull { it.id == id } }
    var inspection by remember { mutableStateOf<ApkInspection?>(null) }
    var inspectionLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var externalPrompt by remember { mutableStateOf<ExternalActionResult?>(null) }
    fun handleExternal(result: ExternalActionResult) {
        if (result !is ExternalActionResult.Started) externalPrompt = result
    }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var confirmClearCompleted by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(downloads, resumeTick) {
        val apkItems = downloads.filter {
            it.isApkDownload() &&
                (it.state == DownloadState.COMPLETED || it.state == DownloadState.INSTALLABLE) &&
                it.localPath != null
        }
        appStates = withContext(Dispatchers.IO) {
            apkItems.mapNotNull { item ->
                val file = item.localPath?.let(::File)?.takeIf(File::isFile) ?: return@mapNotNull null
                InstalledApkStateResolver.resolve(context, file)?.let { item.id to it }
            }.toMap()
        }
    }

    DownloadsRedesignContent(
        downloads = downloads,
        selectedFilter = selectedFilter,
        onSelectFilter = { selectedFilterName = it.name },
        onPrimaryAction = { item ->
            val apkState = appStates[item.id]
            when (item.state) {
                DownloadState.DOWNLOADING, DownloadState.QUEUED, DownloadState.RETRYING -> viewModel.pause(item)
                DownloadState.PAUSED -> viewModel.resume(item)
                DownloadState.FAILED, DownloadState.CANCELLED -> viewModel.retry(item)
                DownloadState.INSTALLABLE -> viewModel.installDownload(item) { errorMessage = it }
                DownloadState.COMPLETED -> if (item.isApkDownload()) {
                    if (apkState == null || !apkState.installed || apkState.isUpdateAvailable) {
                        viewModel.installDownload(item) { errorMessage = it }
                    } else {
                        openInstalledApplication(context, item).onFailure { errorMessage = it.message }
                    }
                } else {
                    shareDownloadedFile(context, item).onFailure { errorMessage = it.message }
                }
                DownloadState.VERIFYING -> Unit
            }
        },
        onOpenActions = { actionTargetId = it.id },
        onOpenProfile = onOpenProfile,
        onOpenRepository = onOpenRepository,
        onPauseAll = { viewModel.pauseAll(downloads) },
        onResumeAll = { viewModel.resumeAll(downloads) },
        onRetryFailed = { viewModel.retryFailed(downloads) },
        onClearCompleted = { confirmClearCompleted = true },
        quickToolsHeader = quickToolsHeader,
        appStates = appStates
    )
    if (confirmClearCompleted) {
        val completedCount = downloads.count { it.state == DownloadState.COMPLETED || it.state == DownloadState.INSTALLABLE }
        AlertDialog(
            onDismissRequest = { confirmClearCompleted = false },
            title = { Text(tr("Clear completed downloads?")) },
            text = { Text("This deletes $completedCount completed download${if (completedCount == 1) "" else "s"} and their local files to free storage. This cannot be undone.") },
            confirmButton = { TextButton(onClick = { viewModel.clearCompleted(downloads); confirmClearCompleted = false }) { Text(tr("Clear completed")) } },
            dismissButton = { TextButton(onClick = { confirmClearCompleted = false }) { Text(tr("Keep")) } }
        )
    }

    actionTarget?.let { item ->
        val apkState = appStates[item.id]
        val uninstallPackage = apkState?.takeIf { it.installed && it.packageName != context.packageName }?.packageName
        ModalBottomSheet(onDismissRequest = { actionTargetId = null }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.surfaceContainer) {
            DownloadActionsSheet(
                item = item,
                apkState = apkState,
                canUninstall = uninstallPackage != null,
                onPause = { viewModel.pause(item); actionTargetId = null },
                onResume = { viewModel.resume(item); actionTargetId = null },
                onRetry = { viewModel.retry(item); actionTargetId = null },
                onCancel = { actionTargetId = null; cancelTargetId = item.id },
                onInstall = { viewModel.installDownload(item) { errorMessage = it }; actionTargetId = null },
                onCheckUpdate = {
                    actionTargetId = null
                    viewModel.checkForDownloadUpdate(item, apkState?.installedVersionName) { msg ->
                        infoMessage = msg
                    }
                },
                onUninstall = {
                    actionTargetId = null
                    uninstallPackage?.let { pkg ->
                        uninstallInstalledApplication(context, pkg).onFailure { errorMessage = it.message }
                    }
                },
                onApproveSigningChange = { viewModel.approveSigningChange(item) },
                onOpen = { openInstalledApplication(context, item).onFailure { errorMessage = it.message }; actionTargetId = null },
                onInspect = {
                    val file = item.localPath?.let(::File)?.takeIf(File::exists)
                    actionTargetId = null
                    if (file == null) errorMessage = "The downloaded APK file is no longer available. Download it again."
                    else {
                        inspectionLoading = true
                        viewModel.inspectApk(file) { result ->
                            inspectionLoading = false
                            inspection = result.getOrNull()
                            errorMessage = result.exceptionOrNull()?.message
                        }
                    }
                },
                onShare = { shareDownloadedFile(context, item).onFailure { errorMessage = it.message }; actionTargetId = null },
                onSaveToDownloads = {
                    val file = item.localPath?.let(::File)?.takeIf(File::isFile)
                    actionTargetId = null
                    if (file == null) errorMessage = "The downloaded file is no longer available. Download it again."
                    else {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                com.sayanthrock.githubrock.core.util.PublicDownloadExporter
                                    .exportToDownloads(context, file, item.fileName)
                            }
                                .onSuccess { infoMessage = "Saved ${item.fileName} to Download/${com.sayanthrock.githubrock.core.util.PublicDownloadExporter.SUBFOLDER}." }
                                .onFailure { errorMessage = it.message }
                        }
                    }
                },
                onOpenInObtainium = {
                    actionTargetId = null
                    val repo = item.repositoryFullName?.trim().orEmpty()
                    if (repo.isBlank()) errorMessage = "This download has no repository link to give Obtainium."
                    else handleExternal(ExternalAppActions.openInObtainium(context, "https://github.com/" + repo))
                },
                onInspectWithAppManager = {
                    actionTargetId = null
                    handleExternal(ExternalAppActions.inspectWithAppManager(context, apkState?.packageName))
                },
                onOpenExternalInstaller = {
                    actionTargetId = null
                    handleExternal(
                        ExternalAppActions.openWithExternalInstaller(
                            context, item.localPath?.let(::File)
                        )
                    )
                },
                onViewRelease = { viewRelease(context, item).onFailure { errorMessage = it.message }; actionTargetId = null },
                onDelete = { actionTargetId = null; deleteTargetId = item.id }
            )
        }
    }
    if (inspectionLoading) AlertDialog(onDismissRequest = {}, icon = { AppLoadingIndicator(compact = true) }, title = { Text(tr("Inspecting APK")) }, text = { Text(tr("Reading the application identity, SDK, signature, hash, and permissions.")) }, confirmButton = {})
    inspection?.let { apk -> ApkSummaryDialog(apk = apk, onDismiss = { inspection = null }) }
    cancelTarget?.let { item ->
        AlertDialog(onDismissRequest = { cancelTargetId = null }, title = { Text(tr("Cancel download?")) }, text = { Text(tr("The partial file will be removed. You can restart this download later.")) }, confirmButton = { TextButton(onClick = { viewModel.cancel(item); cancelTargetId = null }) { Text(tr("Cancel download")) } }, dismissButton = { TextButton(onClick = { cancelTargetId = null }) { Text(tr("Keep downloading")) } })
    }
    deleteTarget?.let { item ->
        AlertDialog(onDismissRequest = { deleteTargetId = null }, title = { Text(tr("Delete download?")) }, text = { Text(tr("This removes the local file and its download history. This cannot be undone.")) }, confirmButton = { TextButton(onClick = { viewModel.delete(item); deleteTargetId = null }) { Text(tr("Delete")) } }, dismissButton = { TextButton(onClick = { deleteTargetId = null }) { Text(tr("Keep")) } })
    }
    ExternalActionPrompt(externalPrompt) { externalPrompt = null }
    errorMessage?.takeIf(String::isNotBlank)?.let { message ->
        AlertDialog(onDismissRequest = { errorMessage = null }, icon = { Icon(Icons.Default.ErrorOutline, contentDescription = null) }, title = { Text(tr("Action unavailable")) }, text = { Text(message) }, confirmButton = { TextButton(onClick = { errorMessage = null }) { Text(tr("Close")) } })
    }
    infoMessage?.takeIf(String::isNotBlank)?.let { message ->
        AlertDialog(onDismissRequest = { infoMessage = null }, icon = { Icon(Icons.Default.CheckCircle, contentDescription = null) }, title = { Text(tr("Downloads")) }, text = { Text(message) }, confirmButton = { TextButton(onClick = { infoMessage = null }) { Text(tr("OK")) } })
    }
}

@Composable
internal fun DownloadsRedesignContent(
    downloads: List<DownloadEntity>, selectedFilter: DownloadListFilter, onSelectFilter: (DownloadListFilter) -> Unit,
    onPrimaryAction: (DownloadEntity) -> Unit, onOpenActions: (DownloadEntity) -> Unit, onOpenProfile: (String) -> Unit,
    onOpenRepository: (String, String) -> Unit = { _, _ -> },
    onPauseAll: () -> Unit = {}, onResumeAll: () -> Unit = {},
    onRetryFailed: () -> Unit = {}, onClearCompleted: () -> Unit = {},
    quickToolsHeader: (@Composable () -> Unit)? = null,
    appStates: Map<Long, InstalledApkState> = emptyMap()
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(DownloadSort.Newest.name) }
    val sort = DownloadSort.entries.firstOrNull { it.name == sortName } ?: DownloadSort.Newest
    val visibleDownloads = remember(downloads, selectedFilter, searchQuery, sort) {
        searchAndSortDownloads(filterDownloads(downloads, selectedFilter), searchQuery, sort)
    }
    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = StandardScreenPadding, verticalArrangement = Arrangement.spacedBy(RockSpacing.md)) {
        item { RockReveal(0) { DownloadsHeader(downloads = downloads, visibleCount = visibleDownloads.size, selectedFilter = selectedFilter) } }
        if (quickToolsHeader != null) {
            item { RockReveal(1) { quickToolsHeader() } }
        }
        item { RockReveal(1) { DownloadFilterRow(selected = selectedFilter, downloads = downloads, onSelect = onSelectFilter) } }
        if (downloads.isNotEmpty()) item {
            RockReveal(2) {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    RockSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = tr("Search downloads…")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        items(DownloadSort.entries, key = { it.name }) { option ->
                            RockFilterPill(
                                selected = option == sort,
                                label = option.label,
                                onClick = { sortName = option.name }
                            )
                        }
                    }
                }
            }
        }
        if (downloads.isNotEmpty()) item {
            RockReveal(2) {
                DownloadBulkActionsRow(
                    downloads = downloads,
                    onPauseAll = onPauseAll, onResumeAll = onResumeAll,
                    onRetryFailed = onRetryFailed, onClearCompleted = onClearCompleted
                )
            }
        }
        item {
            RockReveal(2) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(selectedFilter.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${visibleDownloads.size} item${if (visibleDownloads.size == 1) "" else "s"}", style = MaterialTheme.typography.labelLarge.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (visibleDownloads.isEmpty()) item { RockReveal(3) { EmptyDownloadsCard(selectedFilter) } }
        itemsIndexed(visibleDownloads, key = { _, item -> item.id }) { index, item -> RockReveal(index + 3) { DownloadListCard(item, { onPrimaryAction(item) }, { onOpenActions(item) }, onOpenProfile, onOpenRepository, appStates[item.id]) } }
        item { Spacer(Modifier.height(RockSpacing.xs)) }
    }
}

@Composable
private fun DownloadsHeader(downloads: List<DownloadEntity>, visibleCount: Int, selectedFilter: DownloadListFilter) {
    val active = downloads.count { it.state == DownloadState.DOWNLOADING || it.state == DownloadState.RETRYING || it.state == DownloadState.QUEUED }
    val completed = downloads.count { it.state == DownloadState.COMPLETED || it.state == DownloadState.INSTALLABLE }
    RockExpressiveHeroCard(contentPadding = PaddingValues(RockSpacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    RockEyebrowLabel(tr("LIBRARY"))
                    Text(tr("Downloads"), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                    Text(
                        if (selectedFilter == DownloadListFilter.All) "Files from GitHub, ready when you are." else selectedFilter.label + " downloads",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    Modifier.size(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                RockStatTile(tr("Total"), downloads.size.toString(), Modifier.weight(1f))
                RockStatTile(tr("Active"), active.toString(), Modifier.weight(1f), accent = MaterialTheme.colorScheme.tertiary)
                RockStatTile(tr("Ready"), completed.toString(), Modifier.weight(1f))
                RockStatTile(tr("Shown"), visibleCount.toString(), Modifier.weight(1f))
            }
            Text(
                "Storage used: ${formatDownloadBytes(downloadStorageBytes(downloads))}",
                style = MaterialTheme.typography.labelMedium.tabular,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun DownloadFilterRow(selected: DownloadListFilter, downloads: List<DownloadEntity>, onSelect: (DownloadListFilter) -> Unit) {
    val counts = remember(downloads) {
        DownloadListFilter.entries.associateWith { filterDownloads(downloads, it).size }
    }
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        items(DownloadListFilter.entries, key = { it.name }) { filter ->
            val count = counts[filter] ?: 0
            val label = if (filter == DownloadListFilter.All && downloads.isEmpty()) filter.label else "${filter.label} · $count"
            RockFilterPill(
                selected = filter == selected,
                label = label,
                onClick = { onSelect(filter) }
            )
        }
    }
}

@Composable
private fun DownloadBulkActionsRow(
    downloads: List<DownloadEntity>,
    onPauseAll: () -> Unit, onResumeAll: () -> Unit,
    onRetryFailed: () -> Unit, onClearCompleted: () -> Unit
) {
    val (active, paused, failed, completed) = remember(downloads) {
        var activeCount = 0
        var pausedCount = 0
        var failedCount = 0
        var completedCount = 0
        downloads.forEach { entry ->
            when (entry.state) {
                DownloadState.DOWNLOADING, DownloadState.QUEUED, DownloadState.RETRYING -> activeCount++
                DownloadState.PAUSED -> pausedCount++
                DownloadState.FAILED, DownloadState.CANCELLED -> failedCount++
                DownloadState.COMPLETED, DownloadState.INSTALLABLE -> completedCount++
                else -> Unit
            }
        }
        listOf(activeCount, pausedCount, failedCount, completedCount)
    }
    if (active == 0 && paused == 0 && failed == 0 && completed == 0) return
    GlassCard(contentPadding = PaddingValues(RockSpacing.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            Text(tr("Manage downloads"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                if (active > 0) item { RockFilterPill(selected = false, label = "Pause all ($active)", onClick = onPauseAll, leadingIcon = Icons.Default.Pause) }
                if (paused > 0) item { RockFilterPill(selected = false, label = "Resume all ($paused)", onClick = onResumeAll, leadingIcon = Icons.Default.PlayArrow) }
                if (failed > 0) item { RockFilterPill(selected = false, label = "Retry failed ($failed)", onClick = onRetryFailed, leadingIcon = Icons.Default.Refresh) }
                if (completed > 0) item { RockFilterPill(selected = false, label = "Clear completed ($completed)", onClick = onClearCompleted, leadingIcon = Icons.Default.Delete) }
            }
        }
    }
}

@Composable
private fun EmptyDownloadsCard(filter: DownloadListFilter) {
    RockEmptyStateCard(
        icon = Icons.Default.Folder,
        title = if (filter == DownloadListFilter.All) "No downloads yet" else "No ${filter.label.lowercase(Locale.ROOT)} downloads",
        subtitle = if (filter == DownloadListFilter.All) "Repository files, release assets, APKs, and build artifacts will appear here automatically." else "Downloads matching this filter will appear here automatically."
    )
}

@Composable
private fun DownloadListCard(
    item: DownloadEntity,
    onPrimaryAction: () -> Unit,
    onOpenActions: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenRepository: (String, String) -> Unit,
    apkState: InstalledApkState? = null
) {
    val state = item.state
    val progress = downloadProgressPercent(item)
    val accent = downloadStatusColor(state)
    val isTerminal = state == DownloadState.COMPLETED || state == DownloadState.INSTALLABLE
    val isTransferActive = state == DownloadState.DOWNLOADING || state == DownloadState.QUEUED || state == DownloadState.RETRYING || state == DownloadState.VERIFYING
    val localFileExists = item.localPath?.let(::File)?.isFile == true
    val reduceMotion = LocalRockMotion.current.reduceMotion
    val appIcon = apkState?.icon
    val appIconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = appIcon) {
        value = if (appIcon == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                runCatching {
                    val targetDrawable = appIcon.constantState?.newDrawable()?.mutate() ?: appIcon
                    val width = targetDrawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(192) ?: 192
                    val height = targetDrawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(192) ?: 192
                    targetDrawable.toBitmap(width = width, height = height).asImageBitmap()
                }.getOrNull()
            }
        }
    }
    val repoFullName = item.repositoryFullName?.trim().orEmpty()
    val repoOwner = repoFullName.substringBefore('/', "").trim()
    val repoName = repoFullName.substringAfter('/', "").trim()
    val canOpenRepo = repoOwner.isNotBlank() && repoName.isNotBlank()
    val iconFloatOffsetState = if (isTransferActive && !reduceMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "downloadCardMotion")
        infiniteTransition.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "downloadIconFloat"
        )
    } else {
        null
    }
    GlassCard(contentPadding = PaddingValues(RockSpacing.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(48.dp), shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)) {
                    Box(contentAlignment = Alignment.Center) {
                        val iconBitmap = appIconBitmap
                        if (iconBitmap != null && !isTransferActive) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = preferredApplicationName(item.fileName, apkState?.label),
                                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                if (isTransferActive) Icons.Default.Download else if (item.isApkDownload()) Icons.Default.Android else Icons.Default.InsertDriveFile,
                                null,
                                Modifier.size(24.dp).graphicsLayer {
                                    if (iconFloatOffsetState != null) translationY = iconFloatOffsetState.value
                                },
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Text(
                        preferredApplicationName(item.fileName, apkState?.label),
                        modifier = if (canOpenRepo) Modifier.clickable { onOpenRepository(repoOwner, repoName) } else Modifier,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (repoFullName.isNotBlank()) {
                        val owner = downloadRepositoryOwner(repoFullName)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (owner != null) {
                                Text(owner, modifier = Modifier.clickable { onOpenProfile(owner) }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    repoFullName.removePrefix(owner),
                                    modifier = if (canOpenRepo) Modifier.clickable { onOpenRepository(repoOwner, repoName) } else Modifier,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else Text(repoFullName, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    val release = item.releaseName?.takeIf { it.isNotBlank() }
                    Text(listOfNotNull(release, "${downloadTypeLabel(item.fileName)} · ${item.fileName.substringAfterLast('.', "FILE").uppercase(Locale.ROOT)}").joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                StatusBadge(downloadStatusLabel(state), accent)
            }
            if (isTerminal && item.isApkDownload() && apkState != null) {
                val appStatusText = when {
                    apkState.isUpdateAvailable -> "Update ready · ${apkState.installedVersionName ?: apkState.installedVersionCode} → ${apkState.downloadedVersionName ?: item.releaseName ?: apkState.downloadedVersionCode}"
                    apkState.installed -> "Installed · ${apkState.installedVersionName ?: apkState.installedVersionCode ?: "current"}"
                    else -> "Ready to install · ${apkState.downloadedVersionName ?: item.releaseName ?: "APK"}"
                }
                Text(
                    appStatusText,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (apkState.isUpdateAvailable) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state in setOf(DownloadState.QUEUED, DownloadState.DOWNLOADING, DownloadState.RETRYING, DownloadState.PAUSED, DownloadState.VERIFYING) || item.downloadedBytes > 0) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(if (item.totalBytes > 0) "${formatDownloadBytes(item.downloadedBytes)} of ${formatDownloadBytes(item.totalBytes)}" else formatDownloadBytes(item.downloadedBytes), style = MaterialTheme.typography.labelMedium.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(if (state == DownloadState.VERIFYING) "Verifying" else if (item.totalBytes <= 0L) downloadStatusLabel(state) else "$progress%", color = accent, style = MaterialTheme.typography.labelMedium.tabular, fontWeight = FontWeight.Bold)
                }
                val targetProgress = if (state == DownloadState.VERIFYING) 1f else progress / 100f
                val animatedProgress by animateFloatAsState(
                    targetValue = targetProgress,
                    animationSpec = tween(durationMillis = if (reduceMotion) 0 else 350),
                    label = "downloadProgress"
                )
                AnimatedMovingDownloadBar(
                    progress = animatedProgress,
                    indeterminate = isTransferActive && item.totalBytes <= 0L && state != DownloadState.VERIFYING,
                    active = isTransferActive,
                    accent = accent,
                    reduceMotion = reduceMotion
                )
            }
            if (state == DownloadState.DOWNLOADING || state == DownloadState.RETRYING || state == DownloadState.PAUSED) TransferMeta(item)
            // A calculated hash alone is not verification: only a matched trusted digest is "Verified".
            if (isTerminal && item.checksumVerificationStatus == "verified") Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs), verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.CheckCircle, null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary); Text(tr("Verified ✓"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary) }
            else if (isTerminal && item.isApkDownload() && item.checksumVerificationStatus == "unavailable") Text(tr("Unverified"), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant)
            item.downloadSource?.takeIf { it.isNotBlank() }?.let { source -> Text(tr("Source: ") + source, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            if (state == DownloadState.FAILED && !item.errorMessage.isNullOrBlank()) Text(item.errorMessage.orEmpty(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (isTerminal && item.isApkDownload() && !localFileExists) Text(tr("APK file is missing. Retry to download it again."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onPrimaryAction,
                    modifier = Modifier.weight(1f).heightIn(min = 46.dp).rockPressScale(),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    contentPadding = PaddingValues(horizontal = RockSpacing.md, vertical = RockSpacing.xs),
                    colors = ButtonDefaults.buttonColors(containerColor = accent),
                    enabled = state != DownloadState.VERIFYING
                ) {
                    Icon(primaryActionIcon(item, apkState), null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(RockSpacing.xs))
                    Text(primaryActionLabel(item, apkState), fontWeight = FontWeight.Bold)
                }
                Surface(
                    onClick = onOpenActions,
                    modifier = Modifier.size(46.dp),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Default.MoreHoriz, "More actions for ${item.fileName}")
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Schedule, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Added ${formatDownloadTimestamp(item.createdAt)}", style = MaterialTheme.typography.labelSmall.tabular, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AnimatedMovingDownloadBar(
    progress: Float,
    indeterminate: Boolean,
    active: Boolean,
    accent: Color,
    reduceMotion: Boolean
) {
    val sweepState = if (active && !reduceMotion) {
        val infiniteTransition = rememberInfiniteTransition(label = "movingDownloadBar")
        infiniteTransition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shimmerSweep"
        )
    } else {
        null
    }
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(9.dp)
            .clip(androidx.compose.foundation.shape.CircleShape)
            .drawWithCache {
                val trackColor = accent.copy(alpha = 0.16f)
                val fillFraction = progress.coerceIn(0f, 1f)
                val corner = androidx.compose.ui.geometry.CornerRadius(size.height / 2f, size.height / 2f)
                val indeterminateWidth = size.width * 0.5f
                val indeterminateBrush = if (indeterminateWidth > 0f) {
                    Brush.horizontalGradient(
                        colors = listOf(accent.copy(alpha = 0f), accent, accent.copy(alpha = 0f)),
                        startX = 0f,
                        endX = indeterminateWidth
                    )
                } else {
                    null
                }
                val shimmerHighlight = Color.White.copy(alpha = 0.45f)
                val fillWidth = size.width * fillFraction
                val determinateWidth = fillWidth * 0.44f
                val determinateBrush = if (determinateWidth > 0f) {
                    Brush.horizontalGradient(
                        colors = listOf(shimmerHighlight.copy(alpha = 0f), shimmerHighlight, shimmerHighlight.copy(alpha = 0f)),
                        startX = 0f,
                        endX = determinateWidth
                    )
                } else {
                    null
                }
                onDrawBehind {
                    drawRect(color = trackColor)
                    if (active && !reduceMotion && indeterminate) {
                        val sweep = sweepState?.value ?: 0f
                        if (indeterminateBrush != null) {
                            val startX = (sweep - 0.25f) * size.width
                            translate(left = startX) {
                                drawRect(
                                    brush = indeterminateBrush,
                                    size = Size(indeterminateWidth, size.height)
                                )
                            }
                        }
                    } else if (fillFraction > 0f) {
                        drawRoundRect(
                            color = accent,
                            size = Size(fillWidth, size.height),
                            cornerRadius = corner
                        )
                        if (active && !reduceMotion && determinateBrush != null && sweepState != null) {
                            clipRect(right = fillWidth) {
                                val startX = (sweepState.value - 0.22f) * fillWidth
                                translate(left = startX) {
                                    drawRect(
                                        brush = determinateBrush,
                                        size = Size(determinateWidth, size.height)
                                    )
                                }
                            }
                        }
                    }
                }
            }
    )
}

@Composable private fun TransferMeta(item: DownloadEntity) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { val speed = item.speedBytesPerSecond; Text(if (speed > 0) "${formatDownloadBytes(speed)}/s" else "Speed unavailable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); val eta = item.etaSeconds; Text(if (eta != null && eta >= 0) "${formatEta(eta)} left" else "Time left unavailable", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
@Composable private fun StatusBadge(label: String, accent: Color) { Surface(shape = MaterialTheme.shapes.large, color = accent.copy(alpha = .12f), border = BorderStroke(1.dp, accent.copy(alpha = .28f))) { Text(label, Modifier.padding(horizontal = RockSpacing.xs, vertical = RockSpacing.xxs), color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) } }

@Composable
private fun DownloadActionsSheet(
    item: DownloadEntity,
    apkState: InstalledApkState? = null,
    canUninstall: Boolean = false,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onUninstall: () -> Unit = {},
    onOpen: () -> Unit,
    onInspect: () -> Unit,
    onShare: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onViewRelease: () -> Unit,
    onOpenInObtainium: () -> Unit = {},
    onInspectWithAppManager: () -> Unit = {},
    onOpenExternalInstaller: () -> Unit = {},
    onDelete: () -> Unit,
    onApproveSigningChange: () -> Unit = {}
) {
    val state = item.state
    val localFileExists = item.localPath?.let(::File)?.isFile == true
    val terminal = state == DownloadState.COMPLETED || state == DownloadState.INSTALLABLE
    Column(Modifier.fillMaxWidth().padding(horizontal = RockSpacing.lg).padding(bottom = RockSpacing.xxl), verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Text(item.fileName, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        item.repositoryFullName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        item.releaseName?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold) }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SecurityVerificationSection(item, onApproveSigningChange = onApproveSigningChange)
        if (state == DownloadState.DOWNLOADING || state == DownloadState.QUEUED || state == DownloadState.RETRYING) ActionRow(Icons.Default.Pause, "Pause download", onPause)
        if (state == DownloadState.PAUSED) ActionRow(Icons.Default.PlayArrow, "Resume download", onResume)
        if (state == DownloadState.FAILED || state == DownloadState.CANCELLED) ActionRow(Icons.Default.Refresh, "Retry download", onRetry)
        if (state == DownloadState.DOWNLOADING || state == DownloadState.QUEUED || state == DownloadState.RETRYING || state == DownloadState.PAUSED) ActionRow(Icons.Default.Cancel, "Cancel download", onCancel, destructive = true)
        if (terminal && item.isApkDownload() && localFileExists) {
            val installTitle = if (apkState?.isUpdateAvailable == true) "Update application" else "Install application"
            ActionRow(Icons.Default.InstallMobile, installTitle, onInstall)
            if (apkState?.installed == true) {
                ActionRow(Icons.Default.OpenInNew, "Open installed application", onOpen)
            }
            ActionRow(Icons.Default.Security, "Inspect APK", onInspect)
            ActionRow(
                Icons.Default.InstallMobile,
                "Open with external installer",
                onOpenExternalInstaller,
                subtitle = "Use a third-party app to install the APK"
            )
        }
        if (!item.repositoryFullName.isNullOrBlank()) {
            ActionRow(
                Icons.Default.SystemUpdate,
                "Open in Obtainium",
                onOpenInObtainium,
                subtitle = "Manage updates automatically"
            )
        }
        if (item.isApkDownload()) {
            ActionRow(
                Icons.Default.Security,
                "Inspect with App Manager",
                onInspectWithAppManager,
                subtitle = "Check permissions, trackers & security"
            )
        }
        if (!item.repositoryFullName.isNullOrBlank() && state != DownloadState.DOWNLOADING && state != DownloadState.QUEUED) {
            ActionRow(Icons.Default.SystemUpdate, "Check for GitHub update", onCheckUpdate)
        }
        if (canUninstall) {
            ActionRow(Icons.Default.Delete, "Uninstall application", onUninstall, destructive = true)
        }
        if (terminal && localFileExists) {
            ActionRow(Icons.Default.Download, "Save to Download folder", onSaveToDownloads)
            ActionRow(Icons.Default.Share, "Share file", onShare)
        }
        if (item.releaseUrl?.isNotBlank() == true) ActionRow(Icons.Default.Link, "View release", onViewRelease)
        if (state != DownloadState.DOWNLOADING && state != DownloadState.QUEUED && state != DownloadState.RETRYING && state != DownloadState.PAUSED && state != DownloadState.VERIFYING) ActionRow(Icons.Default.Delete, "Delete file and history", onDelete, destructive = true)
    }
}

@Composable private fun ActionRow(icon: ImageVector, title: String, onClick: () -> Unit, destructive: Boolean = false, subtitle: String? = null) { val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary; Surface(onClick = onClick, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = MaterialTheme.shapes.extraLarge, color = tint.copy(alpha = .08f), border = BorderStroke(1.dp, tint.copy(alpha = .20f))) { Row(Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm), verticalAlignment = Alignment.CenterVertically) { Icon(icon, null, tint = tint); Column(Modifier.weight(1f)) { Text(title, color = tint, fontWeight = FontWeight.Bold); subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } } } } }
@Composable private fun ApkSummaryDialog(apk: ApkInspection, onDismiss: () -> Unit) { AlertDialog(onDismissRequest = onDismiss, title = { Text(apk.appName) }, text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) { SummaryRow("Package", apk.packageName); SummaryRow("Version", "${apk.versionName} (${apk.versionCode})"); SummaryRow("SDK", "API ${apk.minSdk}–${apk.targetSdk}"); SummaryRow("Size", formatDownloadBytes(apk.fileSize)); SummaryRow("Permissions", apk.permissions.size.toString()); if (apk.permissions.isEmpty()) Text(tr("This APK requests no permissions."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) else apk.permissions.forEach { permission -> Text(permission.removePrefix("android.permission."), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }, confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } }) }
@Composable private fun SummaryRow(label: String, value: String) { Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f)); Text(value, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1.2f), maxLines = 2, overflow = TextOverflow.Ellipsis) } }

@Composable
private fun downloadStatusColor(state: DownloadState): Color = when (state) { DownloadState.COMPLETED, DownloadState.INSTALLABLE -> MaterialTheme.colorScheme.primary; DownloadState.FAILED, DownloadState.CANCELLED -> MaterialTheme.colorScheme.error; DownloadState.PAUSED -> MaterialTheme.colorScheme.tertiary; DownloadState.QUEUED -> MaterialTheme.colorScheme.secondary; DownloadState.DOWNLOADING, DownloadState.RETRYING, DownloadState.VERIFYING -> MaterialTheme.colorScheme.primary }
private fun downloadStatusLabel(state: DownloadState): String = when (state) { DownloadState.QUEUED -> "Queued"; DownloadState.DOWNLOADING -> "Downloading"; DownloadState.PAUSED -> "Paused"; DownloadState.VERIFYING -> "Verifying"; DownloadState.COMPLETED -> "Completed"; DownloadState.INSTALLABLE -> "Installable"; DownloadState.FAILED -> "Failed"; DownloadState.RETRYING -> "Retrying"; DownloadState.CANCELLED -> "Cancelled" }
internal fun primaryActionLabel(item: DownloadEntity, apkState: InstalledApkState? = null): String = when (item.state) {
    DownloadState.DOWNLOADING, DownloadState.QUEUED, DownloadState.RETRYING -> "Pause"
    DownloadState.PAUSED -> "Resume"
    DownloadState.FAILED, DownloadState.CANCELLED -> "Retry"
    DownloadState.INSTALLABLE -> if (apkState?.isUpdateAvailable == true) "Update" else "Install"
    DownloadState.COMPLETED -> when {
        !item.isApkDownload() -> "Share"
        apkState?.isUpdateAvailable == true -> "Update"
        apkState == null || !apkState.installed -> "Install"
        else -> "Open"
    }
    DownloadState.VERIFYING -> "Verifying"
}
private fun primaryActionIcon(item: DownloadEntity, apkState: InstalledApkState? = null): ImageVector = when (item.state) {
    DownloadState.DOWNLOADING, DownloadState.QUEUED, DownloadState.RETRYING -> Icons.Default.Pause
    DownloadState.PAUSED -> Icons.Default.PlayArrow
    DownloadState.FAILED, DownloadState.CANCELLED -> Icons.Default.Refresh
    DownloadState.INSTALLABLE -> if (apkState?.isUpdateAvailable == true) Icons.Default.SystemUpdate else Icons.Default.InstallMobile
    DownloadState.COMPLETED -> when {
        !item.isApkDownload() -> Icons.Default.Share
        apkState?.isUpdateAvailable == true -> Icons.Default.SystemUpdate
        apkState == null || !apkState.installed -> Icons.Default.InstallMobile
        else -> Icons.Default.OpenInNew
    }
    DownloadState.VERIFYING -> Icons.Default.Security
}
private fun downloadProgressPercent(item: DownloadEntity): Int = when { item.state == DownloadState.COMPLETED || item.state == DownloadState.INSTALLABLE -> 100; item.totalBytes <= 0L -> 0; else -> ((item.downloadedBytes.coerceAtLeast(0L) * 100L) / item.totalBytes.coerceAtLeast(1L)).coerceIn(0L, 100L).toInt() }
private fun downloadTypeLabel(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) { "apk", "aab" -> "Application"; "png", "jpg", "jpeg", "webp", "gif", "svg" -> "Image"; "zip", "tar", "gz", "7z", "rar" -> "Archive"; "pdf", "doc", "docx", "txt", "md" -> "Document"; else -> "File" }
private fun DownloadEntity.isApkDownload(): Boolean = fileName.endsWith(".apk", ignoreCase = true)
private fun formatDownloadBytes(bytes: Long): String { val safe = bytes.coerceAtLeast(0L).toDouble(); return when { safe >= 1024 * 1024 * 1024 -> String.format(Locale.US, "%.1f GB", safe / (1024 * 1024 * 1024)); safe >= 1024 * 1024 -> String.format(Locale.US, "%.1f MB", safe / (1024 * 1024)); safe >= 1024 -> String.format(Locale.US, "%.1f KB", safe / 1024); else -> "${safe.toLong()} B" } }
internal fun formatEta(seconds: Long): String = when {
    seconds < 60 -> "$seconds sec"
    seconds < 3600 -> "${seconds / 60} min ${seconds % 60} sec"
    else -> "${seconds / 3600} h ${(seconds % 3600) / 60} min"
}

/** Total bytes held by download records (downloaded portion for active files). */
internal fun downloadStorageBytes(downloads: List<DownloadEntity>): Long =
    downloads.sumOf { item ->
        when (item.state) {
            DownloadState.COMPLETED, DownloadState.INSTALLABLE ->
                maxOf(item.totalBytes, item.downloadedBytes).coerceAtLeast(0L)
            else -> item.downloadedBytes.coerceAtLeast(0L)
        }
    }

/** Download times are always shown in Indian time (IST). */
internal fun formatDownloadTimestamp(value: Long): String = runCatching {
    DateTimeFormatter.ofPattern("dd MMM yyyy · h:mm a 'IST'", Locale.ENGLISH)
        .withZone(ZoneId.of("Asia/Kolkata"))
        .format(Instant.ofEpochMilli(value))
}.getOrDefault("Recently")
private fun openInstalledApplication(context: Context, item: DownloadEntity): Result<Unit> = runCatching { require(item.isApkDownload()) { "This download is not an APK application." }; val file = item.localPath?.let(::File)?.takeIf(File::isFile) ?: error("The downloaded APK file is no longer available. Download it again."); val state = InstalledApkStateResolver.resolve(context, file) ?: error("Unable to read the installed application identity."); require(state.installed) { "This application is not installed yet. Use Install first." }; require(InstalledApkStateResolver.launchInstalledApp(context, state)) { "The installed application cannot be opened on this device." } }
private fun uninstallInstalledApplication(context: Context, packageName: String): Result<Unit> = runCatching {
    require(packageName != context.packageName) { "GitHub Rock cannot uninstall itself." }
    context.startActivity(
        Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}
private fun shareDownloadedFile(context: Context, item: DownloadEntity): Result<Unit> = runCatching { val file = item.localPath?.let(::File)?.takeIf(File::isFile) ?: error("The downloaded file is no longer available. Download it again."); val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file); val mime = if (item.isApkDownload()) "application/vnd.android.package-archive" else "application/octet-stream"; context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply { type = mime; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }, "Share ${item.fileName}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
private fun viewRelease(context: Context, item: DownloadEntity): Result<Unit> = runCatching {
    val storedUrl = item.releaseUrl?.trim().orEmpty()
    val url = when {
        storedUrl.startsWith("https://github.com/", ignoreCase = true) &&
            storedUrl.contains("/releases", ignoreCase = true) -> storedUrl
        storedUrl.startsWith("https://api.github.com/repos/", ignoreCase = true) -> {
            val repository = storedUrl.removePrefix("https://api.github.com/repos/").substringBefore("/releases")
            val tag = storedUrl.substringAfter("/releases/tags/", "").takeIf(String::isNotBlank)
            if (!tag.isNullOrBlank()) "https://github.com/" + repository + "/releases/tag/" + android.net.Uri.encode(tag) else null
        }
        !item.repositoryFullName.isNullOrBlank() -> "https://github.com/" + item.repositoryFullName.trim() + "/releases"
        else -> null
    } ?: error("The GitHub release link is not available for this download.")
    context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
