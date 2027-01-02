package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import android.content.Intent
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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.ApkInspection
import com.sayanthrock.githubrock.core.util.InstalledApkState
import com.sayanthrock.githubrock.core.util.InstalledApkStateResolver
import com.sayanthrock.githubrock.core.util.PublicDownloadExporter
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.state
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockSearchBar
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.ui.motion.LiveIslandPayload
import com.sayanthrock.githubrock.ui.motion.LocalLiveIslandController
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.tabular
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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

/**
 * Downloads list redesigned in Modern App-Store Bento style.
 * Every app lifecycle action (Update, Install, Uninstall, Open, Inspect,
 * Check update, Track auto-updates) runs directly inside GitHub Rock without
 * handing off to Obtainium, App Manager, or third-party installers.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsRedesignScreen(
    viewModel: DownloadsViewModel = hiltViewModel(),
    onOpenProfile: (String) -> Unit,
    onOpenRepository: (String, String) -> Unit = { _, _ -> },
    quickToolsHeader: (@Composable () -> Unit)? = null,
    pendingUpdatesCount: Int = 0,
    onOpenAppUpdates: (() -> Unit)? = null,
    trackedRepoKeys: Set<String> = emptySet(),
    onTrackDownload: ((DownloadEntity, InstalledApkState?) -> Unit)? = null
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
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var confirmClearCompleted by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Progress ticks replace the whole list many times. Key APK parsing only
    // on completed APK identity, so active progress never re-parses every
    // completed package or restarts PackageManager work.
    val completedApkSignature = remember(downloads) {
        downloads.filter {
            it.isApkDownload() &&
                (it.state == DownloadState.COMPLETED || it.state == DownloadState.INSTALLABLE) &&
                it.localPath != null
        }.joinToString("|") { "${it.id}:${it.localPath}:${it.sha256}:${it.downloadedBytes}" }
    }
    LaunchedEffect(completedApkSignature, resumeTick) {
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

    val openInspector: (DownloadEntity) -> Unit = { item ->
        val file = item.localPath?.let(::File)?.takeIf(File::exists)
        if (file == null) {
            errorMessage = "The downloaded APK file is no longer available. Download it again."
        } else {
            inspectionLoading = true
            viewModel.inspectApk(file) { result ->
                inspectionLoading = false
                inspection = result.getOrNull()
                errorMessage = result.exceptionOrNull()?.message
            }
        }
    }

    val triggerUninstall: (DownloadEntity) -> Unit = { item ->
        val pkg = appStates[item.id]?.packageName ?: item.packageName
        if (pkg.isNullOrBlank()) {
            errorMessage = "Package identity is unavailable for this download."
        } else {
            uninstallInstalledApplication(context, pkg).onFailure { errorMessage = it.message }
        }
    }

    DownloadsRedesignContent(
        downloads = downloads,
        selectedFilter = selectedFilter,
        onSelectFilter = { selectedFilterName = it.name },
        pendingUpdatesCount = pendingUpdatesCount,
        onOpenAppUpdates = onOpenAppUpdates,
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
        onCheckUpdate = { item ->
            val apkState = appStates[item.id]
            viewModel.checkForDownloadUpdate(item, apkState?.installedVersionName) { msg ->
                infoMessage = msg
            }
        },
        onUninstall = triggerUninstall,
        onInspectApk = openInspector,
        onOpenActions = { actionTargetId = it.id },
        onRemoveDownload = { deleteTargetId = it.id },
        onOpenProfile = onOpenProfile,
        onOpenRepository = onOpenRepository,
        onPauseAll = { viewModel.pauseAll(downloads) },
        onResumeAll = { viewModel.resumeAll(downloads) },
        onRetryFailed = { viewModel.retryFailed(downloads) },
        onClearCompleted = { confirmClearCompleted = true },
        quickToolsHeader = quickToolsHeader,
        appStates = appStates,
        selfPackageName = context.packageName,
        trackedRepoKeys = trackedRepoKeys
    )

    if (confirmClearCompleted) {
        val completedCount = downloads.count { it.state == DownloadState.COMPLETED || it.state == DownloadState.INSTALLABLE }
        AlertDialog(
            onDismissRequest = { confirmClearCompleted = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(RockRadius.lg),
            title = { Text(tr("Clear completed downloads?"), fontWeight = FontWeight.Bold) },
            text = { Text("This deletes $completedCount completed download${if (completedCount == 1) "" else "s"} and their local files to free storage. This cannot be undone.") },
            confirmButton = {
                TextButton(onClick = { viewModel.clearCompleted(downloads); confirmClearCompleted = false }) {
                    Text(tr("Clear completed"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { confirmClearCompleted = false }) { Text(tr("Keep")) } }
        )
    }

    actionTarget?.let { item ->
        val apkState = appStates[item.id]
        val uninstallPackage = apkState?.takeIf { it.installed && it.packageName != context.packageName }?.packageName
        val repoKey = item.repositoryFullName?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val isTracked = repoKey.isNotBlank() && repoKey in trackedRepoKeys
        ModalBottomSheet(
            onDismissRequest = { actionTargetId = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
            shape = RoundedCornerShape(topStart = RockRadius.xl, topEnd = RockRadius.xl)
        ) {
            DownloadActionsSheet(
                item = item,
                apkState = apkState,
                canUninstall = uninstallPackage != null,
                isTracked = isTracked,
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
                onTrackUpdates = if (onTrackDownload != null && !item.repositoryFullName.isNullOrBlank() && !isTracked) {
                    {
                        actionTargetId = null
                        onTrackDownload(item, apkState)
                    }
                } else null,
                onUninstall = {
                    actionTargetId = null
                    uninstallPackage?.let { pkg ->
                        uninstallInstalledApplication(context, pkg).onFailure { errorMessage = it.message }
                    }
                },
                onApproveSigningChange = { viewModel.approveSigningChange(item) },
                onOpen = { openInstalledApplication(context, item).onFailure { errorMessage = it.message }; actionTargetId = null },
                onInspect = {
                    actionTargetId = null
                    openInspector(item)
                },
                onShare = { shareDownloadedFile(context, item).onFailure { errorMessage = it.message }; actionTargetId = null },
                onSaveToDownloads = {
                    val file = item.localPath?.let(::File)?.takeIf(File::isFile)
                    actionTargetId = null
                    if (file == null) errorMessage = "The downloaded file is no longer available. Download it again."
                    else {
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                PublicDownloadExporter.exportToDownloads(context, file, item.fileName)
                            }
                                .onSuccess { infoMessage = "Saved ${item.fileName} to Download/${PublicDownloadExporter.SUBFOLDER}." }
                                .onFailure { errorMessage = it.message }
                        }
                    }
                },
                onViewRelease = { viewRelease(context, item).onFailure { errorMessage = it.message }; actionTargetId = null },
                onDelete = { actionTargetId = null; deleteTargetId = item.id }
            )
        }
    }

    if (inspectionLoading) {
        AlertDialog(
            onDismissRequest = {},
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(RockRadius.lg),
            icon = { AppLoadingIndicator(compact = true) },
            title = { Text(tr("Inspecting APK"), fontWeight = FontWeight.Bold) },
            text = { Text(tr("Reading package identity, SDK levels, ABIs, SHA-256, signing certificate, and permissions.")) },
            confirmButton = {}
        )
    }

    inspection?.let { apk ->
        val matchingItem = downloads.firstOrNull { it.packageName == apk.packageName || appStates[it.id]?.packageName == apk.packageName }
        val isInstalled = matchingItem?.let { appStates[it.id]?.installed == true } == true
        val canUninstallInspected = isInstalled && apk.packageName != context.packageName
        BentoApkInspectorDialog(
            apk = apk,
            onDismiss = { inspection = null },
            canUninstall = canUninstallInspected,
            onUninstall = {
                val pkg = apk.packageName
                inspection = null
                uninstallInstalledApplication(context, pkg).onFailure { errorMessage = it.message }
            }
        )
    }

    cancelTarget?.let { item ->
        AlertDialog(
            onDismissRequest = { cancelTargetId = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(RockRadius.lg),
            title = { Text(tr("Cancel download?"), fontWeight = FontWeight.Bold) },
            text = { Text(tr("The partial file will be removed. You can restart this download later.")) },
            confirmButton = {
                TextButton(onClick = { viewModel.cancel(item); cancelTargetId = null }) {
                    Text(tr("Cancel download"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { cancelTargetId = null }) { Text(tr("Keep downloading")) } }
        )
    }

    deleteTarget?.let { item ->
        val isActiveTransfer = item.state == DownloadState.DOWNLOADING ||
            item.state == DownloadState.QUEUED ||
            item.state == DownloadState.RETRYING ||
            item.state == DownloadState.PAUSED ||
            item.state == DownloadState.VERIFYING
        AlertDialog(
            onDismissRequest = { deleteTargetId = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(RockRadius.lg),
            title = { Text(tr("Remove download?"), fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    if (isActiveTransfer) {
                        "This cancels ${item.fileName} and removes its partial file and download record. This cannot be undone."
                    } else {
                        "This removes ${item.fileName}, its local file, and its download record. This cannot be undone."
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.delete(item); deleteTargetId = null }) {
                    Text(
                        tr(if (isActiveTransfer) "Cancel and remove" else "Remove"),
                        color = MaterialTheme.colorScheme.error
                    )
                }
            },
            dismissButton = { TextButton(onClick = { deleteTargetId = null }) { Text(tr("Keep")) } }
        )
    }

    errorMessage?.takeIf(String::isNotBlank)?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(RockRadius.lg),
            icon = { Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
            title = { Text(tr("Action unavailable"), fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorMessage = null }) { Text(tr("Close")) } }
        )
    }

    infoMessage?.takeIf(String::isNotBlank)?.let { message ->
        AlertDialog(
            onDismissRequest = { infoMessage = null },
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
            shape = RoundedCornerShape(RockRadius.lg),
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            title = { Text(tr("Downloads"), fontWeight = FontWeight.Bold) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { infoMessage = null }) { Text(tr("OK")) } }
        )
    }
}

@Composable
internal fun DownloadsRedesignContent(
    downloads: List<DownloadEntity>,
    selectedFilter: DownloadListFilter,
    onSelectFilter: (DownloadListFilter) -> Unit,
    onPrimaryAction: (DownloadEntity) -> Unit,
    onOpenActions: (DownloadEntity) -> Unit,
    onRemoveDownload: (DownloadEntity) -> Unit = {},
    onOpenProfile: (String) -> Unit,
    onOpenRepository: (String, String) -> Unit = { _, _ -> },
    onPauseAll: () -> Unit = {},
    onResumeAll: () -> Unit = {},
    onRetryFailed: () -> Unit = {},
    onClearCompleted: () -> Unit = {},
    quickToolsHeader: (@Composable () -> Unit)? = null,
    appStates: Map<Long, InstalledApkState> = emptyMap(),
    pendingUpdatesCount: Int = 0,
    onOpenAppUpdates: (() -> Unit)? = null,
    onCheckUpdate: (DownloadEntity) -> Unit = {},
    onUninstall: (DownloadEntity) -> Unit = {},
    onInspectApk: (DownloadEntity) -> Unit = {},
    selfPackageName: String = "",
    trackedRepoKeys: Set<String> = emptySet()
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortName by rememberSaveable { mutableStateOf(DownloadSort.Newest.name) }
    val sort = DownloadSort.entries.firstOrNull { it.name == sortName } ?: DownloadSort.Newest
    val visibleDownloads = remember(downloads, selectedFilter, searchQuery, sort) {
        searchAndSortDownloads(filterDownloads(downloads, selectedFilter), searchQuery, sort)
    }
    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    val topHeaderPadding = with(density) { headerHeightPx.toDp() }.coerceAtLeast(74.dp)
    val scrollOffsetPx = {
        if (listState.firstVisibleItemIndex > 0) 240f
        else listState.firstVisibleItemScrollOffset.toFloat()
    }
    val liveIsland = LocalLiveIslandController.current
    val downloadsCountText = "${downloads.size} item${if (downloads.size == 1) "" else "s"} · ${pendingUpdatesCount} updates"

    RockProgressiveBlurHeaderBox(
        scrollOffsetPx = scrollOffsetPx,
        headerContent = {
            RockFloatingHeaderBar(
                title = tr("Downloads"),
                eyebrow = tr("LIBRARY"),
                subtitle = downloadsCountText,
                scrollOffsetPx = scrollOffsetPx,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() },
                trailing = if (onOpenAppUpdates != null && pendingUpdatesCount > 0) {
                    {
                        Surface(
                            onClick = {
                                liveIsland?.show(
                                    LiveIslandPayload(
                                        title = "App Updates",
                                        subtitle = "$pendingUpdatesCount update${if (pendingUpdatesCount == 1) "" else "s"} ready",
                                        isSuccess = true,
                                    )
                                )
                                onOpenAppUpdates()
                            },
                            shape = RoundedCornerShape(percent = 50),
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ) {
                            Text(
                                text = "$pendingUpdatesCount",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                } else null,
            )
        },
        bodyContent = {
            ProvideNoPlatformOverscroll {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .elasticOverscroll(Orientation.Vertical),
                    contentPadding = PaddingValues(
                        start = RockSpacing.screen,
                        top = topHeaderPadding + RockSpacing.xs,
                        end = RockSpacing.screen,
                        bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current,
                    ),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    item {
                        RockReveal(0) {
                            DownloadsBentoMasthead(
                                downloads = downloads,
                                pendingUpdatesCount = pendingUpdatesCount,
                                onOpenAppUpdates = onOpenAppUpdates
                            )
                        }
                    }
        if (quickToolsHeader != null) {
            item { RockReveal(1) { quickToolsHeader() } }
        }
        item {
            RockReveal(1) {
                BentoSectionHeader(
                    title = if (selectedFilter == DownloadListFilter.All) tr("Applications & Files") else selectedFilter.label,
                    trailing = "${visibleDownloads.size} item${if (visibleDownloads.size == 1) "" else "s"}",
                    modifier = Modifier.padding(top = RockSpacing.xs)
                )
            }
        }
        if (downloads.isNotEmpty()) {
            item {
                RockReveal(2) {
                    RockSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = tr("Search apps, repositories, or files…")
                    )
                }
            }
        }
        item {
            RockReveal(2) {
                DownloadFilterRow(
                    selected = selectedFilter,
                    downloads = downloads,
                    onSelect = onSelectFilter
                )
            }
        }
        if (downloads.isNotEmpty()) {
            item {
                RockReveal(2) {
                    DownloadSortAndBulkBar(
                        downloads = downloads,
                        sort = sort,
                        onSelectSort = { sortName = it.name },
                        onPauseAll = onPauseAll,
                        onResumeAll = onResumeAll,
                        onRetryFailed = onRetryFailed,
                        onClearCompleted = onClearCompleted
                    )
                }
            }
        }
        if (visibleDownloads.isEmpty()) {
            item { RockReveal(3) { EmptyDownloadsCard(selectedFilter) } }
        }
        itemsIndexed(visibleDownloads, key = { _, item -> item.id }) { index, item ->
            val repoKey = item.repositoryFullName?.trim()?.lowercase(Locale.ROOT).orEmpty()
            RockReveal(index + 3) {
                BentoDownloadCard(
                    item = item,
                    apkState = appStates[item.id],
                    selfPackageName = selfPackageName,
                    isTracked = repoKey.isNotBlank() && repoKey in trackedRepoKeys,
                    onPrimaryAction = { onPrimaryAction(item) },
                    onCheckUpdate = { onCheckUpdate(item) },
                    onUninstall = { onUninstall(item) },
                    onInspectApk = { onInspectApk(item) },
                    onOpenActions = { onOpenActions(item) },
                    onRemoveDownload = { onRemoveDownload(item) },
                    onOpenProfile = onOpenProfile,
                    onOpenRepository = onOpenRepository
                )
            }
        }
        item { Spacer(Modifier.height(RockSpacing.xs)) }
                }
            }
        }
    )
}

@Composable
private fun DownloadsBentoMasthead(
    downloads: List<DownloadEntity>,
    pendingUpdatesCount: Int,
    onOpenAppUpdates: (() -> Unit)?
) {
    val active = downloads.count {
        it.state == DownloadState.DOWNLOADING || it.state == DownloadState.RETRYING || it.state == DownloadState.QUEUED
    }
    val completed = downloads.count {
        it.state == DownloadState.COMPLETED || it.state == DownloadState.INSTALLABLE
    }
    val storageLabel = formatDownloadBytes(downloadStorageBytes(downloads))

    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        // Bold editorial title row — flat, no card wrapper, no gradient wash
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = tr("LIBRARY"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = tr("Downloads"),
                    style = MaterialTheme.typography.headlineLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = tr("Install, update, inspect & uninstall built in."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            BentoTagPill(
                label = storageLabel,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurface,
                borderColor = MaterialTheme.colorScheme.outlineVariant,
                leadingIcon = Icons.Default.Folder
            )
        }

        // 2x2 Bento KPI Grid — plenty of horizontal width so no word ever truncates
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                BentoMetricCell(
                    label = tr("Total"),
                    value = downloads.size.toString(),
                    caption = if (downloads.size == 1) tr("Saved item") else tr("Saved items"),
                    modifier = Modifier.weight(1f)
                )
                BentoMetricCell(
                    label = tr("Active"),
                    value = active.toString(),
                    caption = if (active > 0) tr("Transferring now") else tr("Queue idle"),
                    accent = if (active > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                BentoMetricCell(
                    label = tr("Ready"),
                    value = completed.toString(),
                    caption = tr("Install or open"),
                    modifier = Modifier.weight(1f)
                )
                BentoMetricCell(
                    label = tr("Updates"),
                    value = pendingUpdatesCount.toString(),
                    caption = if (pendingUpdatesCount > 0) tr("Tap to update") else tr("All up to date"),
                    accent = if (pendingUpdatesCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    highlighted = pendingUpdatesCount > 0,
                    onClick = onOpenAppUpdates,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DownloadFilterRow(
    selected: DownloadListFilter,
    downloads: List<DownloadEntity>,
    onSelect: (DownloadListFilter) -> Unit
) {
    val counts = remember(downloads) {
        // One pass instead of filtering the full list once per chip on every
        // progress emission.
        val result = DownloadListFilter.entries.associateWith { 0 }.toMutableMap()
        downloads.forEach { item ->
            result[DownloadListFilter.All] = (result[DownloadListFilter.All] ?: 0) + 1
            if (item.isApkDownload()) {
                result[DownloadListFilter.Applications] = (result[DownloadListFilter.Applications] ?: 0) + 1
            } else {
                result[DownloadListFilter.Files] = (result[DownloadListFilter.Files] ?: 0) + 1
            }
            when (item.state) {
                DownloadState.DOWNLOADING, DownloadState.RETRYING ->
                    result[DownloadListFilter.Active] =
                    (result[DownloadListFilter.Active] ?: 0) + 1
                DownloadState.COMPLETED, DownloadState.INSTALLABLE ->
                    result[DownloadListFilter.Completed] = (result[DownloadListFilter.Completed] ?: 0) + 1
                DownloadState.FAILED, DownloadState.CANCELLED ->
                    result[DownloadListFilter.Failed] = (result[DownloadListFilter.Failed] ?: 0) + 1
                DownloadState.PAUSED -> result[DownloadListFilter.Paused] =
                    (result[DownloadListFilter.Paused] ?: 0) + 1
                DownloadState.QUEUED -> result[DownloadListFilter.Queued] =
                    (result[DownloadListFilter.Queued] ?: 0) + 1
                DownloadState.VERIFYING -> Unit
            }
        }
        result
    }
    // Keep non-empty filters + All + Applications + Active visible cleanly without clipping
    val displayFilters = remember(downloads, selected) {
        DownloadListFilter.entries.filter { filter ->
            filter == DownloadListFilter.All ||
                filter == DownloadListFilter.Applications ||
                filter == DownloadListFilter.Active ||
                filter == selected ||
                (counts[filter] ?: 0) > 0
        }
    }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        displayFilters.forEach { filter ->
            val count = counts[filter] ?: 0
            BentoFilterChip(
                label = filter.label,
                count = if (downloads.isNotEmpty() || filter != DownloadListFilter.All) count else null,
                selected = filter == selected,
                onClick = { onSelect(filter) }
            )
        }
    }
}

@Composable
private fun DownloadSortAndBulkBar(
    downloads: List<DownloadEntity>,
    sort: DownloadSort,
    onSelectSort: (DownloadSort) -> Unit,
    onPauseAll: () -> Unit,
    onResumeAll: () -> Unit,
    onRetryFailed: () -> Unit,
    onClearCompleted: () -> Unit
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
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                Text(
                    text = tr("Sort:"),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp)
                )
            }
            items(DownloadSort.entries, key = { it.name }) { option ->
                BentoFilterChip(
                    label = option.label,
                    selected = option == sort,
                    onClick = { onSelectSort(option) }
                )
            }
        }
        if (active > 0 || paused > 0 || failed > 0 || completed > 0) {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                if (active > 0) {
                    item {
                        BentoActionButton(
                            label = "Pause all ($active)",
                            icon = Icons.Default.Pause,
                            onClick = onPauseAll,
                            tone = BentoButtonTone.Outlined,
                            minHeight = 36.dp
                        )
                    }
                }
                if (paused > 0) {
                    item {
                        BentoActionButton(
                            label = "Resume all ($paused)",
                            icon = Icons.Default.PlayArrow,
                            onClick = onResumeAll,
                            tone = BentoButtonTone.Outlined,
                            minHeight = 36.dp
                        )
                    }
                }
                if (failed > 0) {
                    item {
                        BentoActionButton(
                            label = "Retry failed ($failed)",
                            icon = Icons.Default.Refresh,
                            onClick = onRetryFailed,
                            tone = BentoButtonTone.Outlined,
                            minHeight = 36.dp
                        )
                    }
                }
                if (completed > 0) {
                    item {
                        BentoActionButton(
                            label = "Clear done ($completed)",
                            icon = Icons.Default.Delete,
                            onClick = onClearCompleted,
                            tone = BentoButtonTone.Destructive,
                            minHeight = 36.dp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyDownloadsCard(filter: DownloadListFilter) {
    RockEmptyStateCard(
        icon = Icons.Default.Folder,
        title = if (filter == DownloadListFilter.All) "No downloads yet" else "No ${filter.label.lowercase(Locale.ROOT)} downloads",
        subtitle = if (filter == DownloadListFilter.All) {
            "Repository APKs, release files, and build artifacts appear here — ready to install, update, inspect, or uninstall."
        } else {
            "Downloads matching this filter will appear here automatically."
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BentoDownloadCard(
    item: DownloadEntity,
    apkState: InstalledApkState?,
    selfPackageName: String,
    isTracked: Boolean,
    onPrimaryAction: () -> Unit,
    onCheckUpdate: () -> Unit,
    onUninstall: () -> Unit,
    onInspectApk: () -> Unit,
    onOpenActions: () -> Unit,
    onRemoveDownload: () -> Unit,
    onOpenProfile: (String) -> Unit,
    onOpenRepository: (String, String) -> Unit
) {
    val state = item.state
    val progress = downloadProgressPercent(item)
    val accent = downloadStatusColor(state)
    val isTerminal = state == DownloadState.COMPLETED || state == DownloadState.INSTALLABLE
    val isTransferActive = state == DownloadState.DOWNLOADING || state == DownloadState.QUEUED ||
        state == DownloadState.RETRYING || state == DownloadState.VERIFYING
    val isApk = item.isApkDownload()
    val localFileExists = remember(item.localPath, item.status, item.downloadedBytes) { item.localPath?.let(::File)?.isFile == true }
    val isInstalled = apkState?.installed == true
    val canUninstall = isTerminal && isApk && isInstalled &&
        (apkState?.packageName ?: item.packageName).orEmpty().let { it.isNotBlank() && it != selfPackageName }
    val reduceMotion = LocalRockMotion.current.reduceMotion

    val appIcon = apkState?.icon
    val appIconBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = appIcon) {
        value = if (appIcon == null) null else withContext(Dispatchers.Default) {
            runCatching {
                val targetDrawable = appIcon.constantState?.newDrawable()?.mutate() ?: appIcon
                val width = targetDrawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(192) ?: 192
                val height = targetDrawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(192) ?: 192
                targetDrawable.toBitmap(width = width, height = height).asImageBitmap()
            }.getOrNull()
        }
    }

    val repoFullName = item.repositoryFullName?.trim().orEmpty()
    val repoOwner = repoFullName.substringBefore('/', "").trim()
    val repoName = repoFullName.substringAfter('/', "").trim()
    val canOpenRepo = repoOwner.isNotBlank() && repoName.isNotBlank()
    val iconFloatOffsetState: androidx.compose.runtime.State<Float>? = null

    BentoSurface(
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = if (apkState?.isUpdateAvailable == true) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant
        },
        borderWidth = if (apkState?.isUpdateAvailable == true) 1.5.dp else RockBorderWidth,
        radius = RockRadius.lg,
        contentPadding = PaddingValues(RockSpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            // App-Store Header Row: 56dp Icon + Full Title + Owner/Repo + Status badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(RockRadius.lg),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val iconBitmap = appIconBitmap
                        if (iconBitmap != null && !isTransferActive) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = preferredApplicationName(item.fileName, apkState?.label),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(RockRadius.lg)),
                                contentScale = ContentScale.Crop
                            )
                        } else {
                            Icon(
                                imageVector = when {
                                    isTransferActive -> Icons.Default.Download
                                    isApk -> Icons.Default.Android
                                    else -> Icons.Default.InsertDriveFile
                                },
                                contentDescription = null,
                                modifier = Modifier
                                    .size(26.dp)
                                    .graphicsLayer {
                                        if (iconFloatOffsetState != null) translationY = iconFloatOffsetState.value
                                    },
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = preferredApplicationName(item.fileName, apkState?.label),
                            modifier = Modifier
                                .weight(1f)
                                .padding(end = RockSpacing.xs)
                                .then(if (canOpenRepo) Modifier.clickable { onOpenRepository(repoOwner, repoName) } else Modifier),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        StatusBadge(
                            label = when {
                                isTerminal && isApk && apkState?.isUpdateAvailable == true -> tr("Update")
                                isTerminal && isApk && isInstalled -> tr("Installed")
                                else -> downloadStatusLabel(state)
                            },
                            accent = if (isTerminal && isApk && apkState?.isUpdateAvailable == true) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                accent
                            }
                        )
                    }

                    if (repoFullName.isNotBlank()) {
                        val owner = downloadRepositoryOwner(repoFullName)
                        if (owner != null) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = owner,
                                    modifier = Modifier.clickable { onOpenProfile(owner) },
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = repoFullName.removePrefix(owner),
                                    modifier = if (canOpenRepo) Modifier.clickable { onOpenRepository(repoOwner, repoName) } else Modifier,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            Text(
                                text = repoFullName,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    val versionSubtitle = when {
                        isTerminal && isApk && apkState?.isUpdateAvailable == true ->
                            "v${apkState.installedVersionName ?: apkState.installedVersionCode} → v${apkState.downloadedVersionName ?: item.releaseName ?: apkState.downloadedVersionCode}"
                        isTerminal && isApk && isInstalled ->
                            "v${apkState?.installedVersionName ?: item.releaseName ?: "current"} · Android APK"
                        else -> listOfNotNull(
                            item.releaseName?.takeIf { it.isNotBlank() },
                            downloadTypeLabel(item.fileName),
                            item.fileName.substringAfterLast('.', "FILE").uppercase(Locale.ROOT)
                        ).joinToString(" · ")
                    }
                    Text(
                        text = versionSubtitle,
                        style = MaterialTheme.typography.bodySmall.tabular,
                        fontWeight = if (apkState?.isUpdateAvailable == true) FontWeight.Bold else FontWeight.Normal,
                        color = if (apkState?.isUpdateAvailable == true) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Crisp Wrapping Metadata Tag Strip — zero awkward text clipping
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (item.totalBytes > 0) {
                    BentoTagPill(label = formatDownloadBytes(item.totalBytes))
                }
                if (isTerminal && item.checksumVerificationStatus == "verified") {
                    BentoTagPill(
                        label = tr("Verified"),
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        leadingIcon = Icons.Default.VerifiedUser
                    )
                } else if (isTerminal && isApk && item.checksumVerificationStatus == "unavailable") {
                    BentoTagPill(label = tr("Unverified"))
                }
                if (item.installBlocked) {
                    BentoTagPill(
                        label = tr("Review signing"),
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        leadingIcon = Icons.Default.Security
                    )
                }
                if (isTracked) {
                    BentoTagPill(
                        label = tr("Auto-tracked"),
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                item.downloadSource?.takeIf(String::isNotBlank)?.let { source ->
                    BentoTagPill(label = compactDownloadSource(source))
                }
            }

            // Active Transfer Progress / Partial Transfer Bar
            if (state in setOf(
                    DownloadState.QUEUED,
                    DownloadState.DOWNLOADING,
                    DownloadState.RETRYING,
                    DownloadState.PAUSED,
                    DownloadState.VERIFYING
                ) || (item.downloadedBytes > 0 && !isTerminal)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (item.totalBytes > 0) {
                                "${formatDownloadBytes(item.downloadedBytes)} / ${formatDownloadBytes(item.totalBytes)}"
                            } else {
                                formatDownloadBytes(item.downloadedBytes)
                            },
                            style = MaterialTheme.typography.labelSmall.tabular,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (state == DownloadState.VERIFYING) tr("Verifying") else if (item.totalBytes <= 0L) downloadStatusLabel(state) else "$progress%",
                            style = MaterialTheme.typography.labelSmall.tabular,
                            fontWeight = FontWeight.Bold,
                            color = accent
                        )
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
            }

            if (state == DownloadState.DOWNLOADING || state == DownloadState.RETRYING || state == DownloadState.PAUSED) {
                TransferMeta(item)
            }
            if (state == DownloadState.FAILED && !item.errorMessage.isNullOrBlank()) {
                Text(
                    item.errorMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (isTerminal && isApk && !localFileExists) {
                Text(
                    tr("APK file is missing. Tap Remove download or download it again."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Direct App Lifecycle Actions (Install / Update / Open / Uninstall / Check Update / Inspect)
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BentoActionButton(
                        label = primaryActionLabel(item, apkState),
                        icon = primaryActionIcon(item, apkState),
                        onClick = onPrimaryAction,
                        tone = BentoButtonTone.Primary,
                        enabled = state != DownloadState.VERIFYING,
                        modifier = Modifier.weight(1f)
                    )
                    if (isTerminal && isApk && localFileExists) {
                        BentoActionButton(
                            label = tr("Inspect"),
                            icon = Icons.Default.Security,
                            onClick = onInspectApk,
                            tone = BentoButtonTone.Secondary
                        )
                    }
                    Surface(
                        onClick = onOpenActions,
                        modifier = Modifier.size(44.dp),
                        shape = RoundedCornerShape(RockRadius.sm),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(RockBorderWidth, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.MoreHoriz,
                                contentDescription = "More actions for ${item.fileName}",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Second inline row directly exposing Check Update & Uninstall on installed APKs
                if (isTerminal && isApk && (canUninstall || !item.repositoryFullName.isNullOrBlank())) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        if (!item.repositoryFullName.isNullOrBlank()) {
                            BentoActionButton(
                                label = tr("Check update"),
                                icon = Icons.Default.SystemUpdate,
                                onClick = onCheckUpdate,
                                tone = BentoButtonTone.Outlined,
                                minHeight = 40.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (canUninstall) {
                            BentoActionButton(
                                label = tr("Uninstall"),
                                icon = Icons.Default.Delete,
                                onClick = onUninstall,
                                tone = BentoButtonTone.Destructive,
                                minHeight = 40.dp,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Always visible per-item remove: deleting one download must
                // not require opening More or clearing every completed item.
                BentoActionButton(
                    label = tr(
                        if (isTransferActive || state == DownloadState.PAUSED) {
                            "Cancel and remove"
                        } else {
                            "Remove download"
                        }
                    ),
                    icon = Icons.Default.Delete,
                    onClick = onRemoveDownload,
                    tone = BentoButtonTone.Destructive,
                    minHeight = 40.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Added ${formatDownloadTimestamp(item.createdAt)}",
                        style = MaterialTheme.typography.labelSmall.tabular,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isApk && isInstalled && !canUninstall) {
                    Text(
                        tr("Current app"),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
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
    val sweepState = if (active && indeterminate && !reduceMotion) {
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
    } else null
    Spacer(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(RockRadius.pill))
            .drawWithCache {
                val trackColor = accent.copy(alpha = 0.16f)
                val fillFraction = progress.coerceIn(0f, 1f)
                val corner = CornerRadius(size.height / 2f, size.height / 2f)
                val indeterminateWidth = size.width * 0.5f
                val indeterminateBrush = if (indeterminateWidth > 0f) {
                    Brush.horizontalGradient(
                        colors = listOf(accent.copy(alpha = 0f), accent, accent.copy(alpha = 0f)),
                        startX = 0f,
                        endX = indeterminateWidth
                    )
                } else null
                val shimmerHighlight = Color.White.copy(alpha = 0.45f)
                val fillWidth = size.width * fillFraction
                val determinateWidth = fillWidth * 0.44f
                val determinateBrush = if (determinateWidth > 0f) {
                    Brush.horizontalGradient(
                        colors = listOf(shimmerHighlight.copy(alpha = 0f), shimmerHighlight, shimmerHighlight.copy(alpha = 0f)),
                        startX = 0f,
                        endX = determinateWidth
                    )
                } else null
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

@Composable
private fun TransferMeta(item: DownloadEntity) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        val speed = item.speedBytesPerSecond
        Text(
            if (speed > 0) "${formatDownloadBytes(speed)}/s" else tr("Speed unavailable"),
            style = MaterialTheme.typography.labelSmall.tabular,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val eta = item.etaSeconds
        Text(
            if (eta != null && eta >= 0) "${formatEta(eta)} left" else tr("Time left unavailable"),
            style = MaterialTheme.typography.labelSmall.tabular,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StatusBadge(label: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(RockRadius.xs),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(RockBorderWidth, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = RockSpacing.xs, vertical = 3.dp),
            color = accent,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun DownloadActionsSheet(
    item: DownloadEntity,
    apkState: InstalledApkState? = null,
    canUninstall: Boolean = false,
    isTracked: Boolean = false,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onInstall: () -> Unit,
    onCheckUpdate: () -> Unit = {},
    onTrackUpdates: (() -> Unit)? = null,
    onUninstall: () -> Unit = {},
    onOpen: () -> Unit,
    onInspect: () -> Unit,
    onShare: () -> Unit,
    onSaveToDownloads: () -> Unit,
    onViewRelease: () -> Unit,
    onDelete: () -> Unit,
    onApproveSigningChange: () -> Unit = {}
) {
    val state = item.state
    val localFileExists = remember(item.localPath, item.status, item.downloadedBytes) { item.localPath?.let(::File)?.isFile == true }
    val terminal = state == DownloadState.COMPLETED || state == DownloadState.INSTALLABLE
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = RockSpacing.lg)
            .padding(bottom = RockSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        Text(
            item.fileName,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        item.repositoryFullName?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item.releaseName?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        SecurityVerificationSection(item, onApproveSigningChange = onApproveSigningChange)
        if (state == DownloadState.DOWNLOADING || state == DownloadState.QUEUED || state == DownloadState.RETRYING) {
            ActionRow(Icons.Default.Pause, tr("Pause download"), onPause)
        }
        if (state == DownloadState.PAUSED) {
            ActionRow(Icons.Default.PlayArrow, tr("Resume download"), onResume)
        }
        if (state == DownloadState.FAILED || state == DownloadState.CANCELLED) {
            ActionRow(Icons.Default.Refresh, tr("Retry download"), onRetry)
        }
        if (state == DownloadState.DOWNLOADING || state == DownloadState.QUEUED || state == DownloadState.RETRYING || state == DownloadState.PAUSED) {
            ActionRow(Icons.Default.Cancel, tr("Cancel download"), onCancel, destructive = true)
        }
        if (terminal && item.isApkDownload() && localFileExists) {
            val installTitle = if (apkState?.isUpdateAvailable == true) tr("Update application") else tr("Install application")
            ActionRow(Icons.Default.InstallMobile, installTitle, onInstall, subtitle = tr("Uses GitHub Rock built-in installer"))
            if (apkState?.installed == true) {
                ActionRow(Icons.Default.OpenInNew, tr("Open installed application"), onOpen)
            }
            ActionRow(Icons.Default.Security, tr("Inspect APK & permissions"), onInspect, subtitle = tr("Built-in package, SDK, SHA-256 & cert viewer"))
        }
        if (!item.repositoryFullName.isNullOrBlank() && state != DownloadState.DOWNLOADING && state != DownloadState.QUEUED) {
            ActionRow(Icons.Default.SystemUpdate, tr("Check for GitHub update"), onCheckUpdate)
        }
        if (onTrackUpdates != null) {
            ActionRow(
                Icons.Default.VerifiedUser,
                tr("Track updates in GitHub Rock"),
                onTrackUpdates,
                subtitle = tr("Automatic release checks without external apps")
            )
        } else if (isTracked) {
            BentoTagPill(
                label = tr("Tracked for auto-updates inside GitHub Rock"),
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                leadingIcon = Icons.Default.CheckCircle
            )
        }
        if (canUninstall) {
            ActionRow(Icons.Default.Delete, tr("Uninstall application"), onUninstall, destructive = true)
        }
        if (terminal && localFileExists) {
            ActionRow(Icons.Default.Download, tr("Save to Download folder"), onSaveToDownloads)
            ActionRow(Icons.Default.Share, tr("Share file"), onShare)
        }
        if (item.releaseUrl?.isNotBlank() == true) {
            ActionRow(Icons.Default.Link, tr("View release"), onViewRelease)
        }
        if (state != DownloadState.DOWNLOADING && state != DownloadState.QUEUED && state != DownloadState.RETRYING && state != DownloadState.PAUSED && state != DownloadState.VERIFYING) {
            ActionRow(Icons.Default.Delete, tr("Delete file and history"), onDelete, destructive = true)
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit,
    destructive: Boolean = false,
    subtitle: String? = null
) {
    val scheme = MaterialTheme.colorScheme
    val bg = if (destructive) scheme.errorContainer else scheme.surface
    val fg = if (destructive) scheme.onErrorContainer else scheme.onSurface
    val border = if (destructive) scheme.error.copy(alpha = 0.35f) else scheme.outlineVariant
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp),
        shape = RoundedCornerShape(RockRadius.md),
        color = bg.copy(alpha = 1f),
        border = BorderStroke(RockBorderWidth, border)
    ) {
        Row(
            Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, null, tint = if (destructive) scheme.error else scheme.primary, modifier = Modifier.size(20.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = fg, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                subtitle?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = if (destructive) fg.copy(alpha = 0.85f) else scheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun downloadStatusColor(state: DownloadState): Color = when (state) {
    DownloadState.COMPLETED, DownloadState.INSTALLABLE -> MaterialTheme.colorScheme.primary
    DownloadState.FAILED, DownloadState.CANCELLED -> MaterialTheme.colorScheme.error
    DownloadState.PAUSED -> MaterialTheme.colorScheme.tertiary
    DownloadState.QUEUED -> MaterialTheme.colorScheme.secondary
    DownloadState.DOWNLOADING, DownloadState.RETRYING, DownloadState.VERIFYING -> MaterialTheme.colorScheme.primary
}

private fun downloadStatusLabel(state: DownloadState): String = when (state) {
    DownloadState.QUEUED -> "Queued"
    DownloadState.DOWNLOADING -> "Downloading"
    DownloadState.PAUSED -> "Paused"
    DownloadState.VERIFYING -> "Verifying"
    DownloadState.COMPLETED -> "Completed"
    DownloadState.INSTALLABLE -> "Installable"
    DownloadState.FAILED -> "Failed"
    DownloadState.RETRYING -> "Retrying"
    DownloadState.CANCELLED -> "Cancelled"
}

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

private fun downloadProgressPercent(item: DownloadEntity): Int = when {
    item.state == DownloadState.COMPLETED || item.state == DownloadState.INSTALLABLE -> 100
    item.totalBytes <= 0L -> 0
    else -> ((item.downloadedBytes.coerceAtLeast(0L) * 100L) / item.totalBytes.coerceAtLeast(1L)).coerceIn(0L, 100L).toInt()
}

private fun downloadTypeLabel(fileName: String): String = when (fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
    "apk", "aab" -> "Application"
    "png", "jpg", "jpeg", "webp", "gif", "svg" -> "Image"
    "zip", "tar", "gz", "7z", "rar" -> "Archive"
    "pdf", "doc", "docx", "txt", "md" -> "Document"
    else -> "File"
}

private fun DownloadEntity.isApkDownload(): Boolean = fileName.endsWith(".apk", ignoreCase = true)

private fun formatDownloadBytes(bytes: Long): String = formatBentoBytes(bytes)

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

private fun openInstalledApplication(context: Context, item: DownloadEntity): Result<Unit> = runCatching {
    require(item.isApkDownload()) { "This download is not an APK application." }
    val file = item.localPath?.let(::File)?.takeIf(File::isFile)
        ?: error("The downloaded APK file is no longer available. Download it again.")
    val state = InstalledApkStateResolver.resolve(context, file)
        ?: error("Unable to read the installed application identity.")
    require(state.installed) { "This application is not installed yet. Use Install first." }
    require(InstalledApkStateResolver.launchInstalledApp(context, state)) {
        "The installed application cannot be opened on this device."
    }
}

private fun uninstallInstalledApplication(context: Context, packageName: String): Result<Unit> =
    requestPackageUninstall(context, packageName)

private fun shareDownloadedFile(context: Context, item: DownloadEntity): Result<Unit> = runCatching {
    val file = item.localPath?.let(::File)?.takeIf(File::isFile)
        ?: error("The downloaded file is no longer available. Download it again.")
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val mime = if (item.isApkDownload()) "application/vnd.android.package-archive" else "application/octet-stream"
    context.startActivity(
        Intent.createChooser(
            Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            },
            "Share ${item.fileName}"
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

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
