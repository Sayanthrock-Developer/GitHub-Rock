package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.MainActivity
import com.sayanthrock.githubrock.core.util.InstalledApkState
import com.sayanthrock.githubrock.core.util.InstalledApkStateResolver
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.core.security.InstallGate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private enum class ApplicationFilter(val label: String) {
    All("All"), Apps("Apps"), Files("Files"), Active("Downloading"), Installed("Installed")
}

@Composable
fun DownloadsApplicationsScreen(viewModel: DownloadsViewModel = hiltViewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    var refreshKey by remember { mutableStateOf(0) }
    var filterName by rememberSaveable { mutableStateOf(ApplicationFilter.All.name) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var selectedApk by remember { mutableStateOf<DownloadEntity?>(null) }
    var appStates by remember { mutableStateOf<Map<Long, InstalledApkState>>(emptyMap()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) refreshKey++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val completedApkSignature = remember(downloads) {
        downloads.filter { it.isApkDownload() && it.status in setOf("completed", "installable") && it.localPath != null }
            .joinToString("|") { "${it.id}:${it.localPath}:${it.sha256}:${it.downloadedBytes}" }
    }
    LaunchedEffect(completedApkSignature, refreshKey) {
        val apkItems = downloads.filter { it.isApkDownload() && it.status in setOf("completed", "installable") && it.localPath != null }
        appStates = withContext(Dispatchers.IO) {
            apkItems.mapNotNull { item ->
                val file = item.localPath?.let(::File) ?: return@mapNotNull null
                InstalledApkStateResolver.resolve(context, file)?.let { item.id to it }
            }.toMap()
        }
    }

    val selectedFilter = ApplicationFilter.entries.firstOrNull { it.name == filterName } ?: ApplicationFilter.All
    val visible = remember(downloads, selectedFilter, appStates) { downloads.filter { item ->
        when (selectedFilter) {
            ApplicationFilter.All -> true
            ApplicationFilter.Apps -> item.isApkDownload()
            ApplicationFilter.Files -> !item.isApkDownload()
            ApplicationFilter.Active -> item.status in setOf("queued", "downloading", "retrying", "paused")
            ApplicationFilter.Installed -> appStates[item.id]?.installed == true
        }
    } }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(tr("Downloads"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text(tr("Tap an application name to open its repository inside GitHub Rock."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ApplicationFilter.entries.toList(), key = { it.name }) { option ->
                    FilterChip(selected = option == selectedFilter, onClick = { filterName = option.name }, label = { Text(option.label) })
                }
            }
        }
        if (visible.isEmpty()) {
            item {
                Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer) {
                    Column(Modifier.padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(32.dp))
                        Text(tr("Nothing here"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        items(visible, key = { it.id }) { item ->
            val state = appStates[item.id]
            if (item.isApkDownload()) {
                ApplicationDownloadCard(
                    item = item,
                    state = state,
                    onOpenRepository = { owner, repo -> openNativeRepository(context, owner, repo) },
                    onPrimary = {
                        if (item.status !in setOf("completed", "installable")) {
                            when (item.status) {
                                "paused" -> viewModel.resume(item)
                                "failed", "cancelled" -> viewModel.retry(item)
                                else -> viewModel.pause(item)
                            }
                            return@ApplicationDownloadCard
                        }

                        val file = item.localPath?.let(::File)
                        if (file == null || !file.isFile || file.length() <= 0L) {
                            viewModel.downloadAgain(item)
                            return@ApplicationDownloadCard
                        }

                        // Install gate: blocked APKs (checksum/signing) never reach the installer.
                        // Opening an already-installed app is not an install and stays ungated.
                        val installBlockedReason = InstallGate.blockReason(item)
                        if (installBlockedReason != null &&
                            (state?.installed != true || state.isUpdateAvailable)
                        ) {
                            errorMessage = installBlockedReason
                            return@ApplicationDownloadCard
                        }

                        // Keep Download, Install, and Open as separate actions.
                        // Download only saves the verified APK; it must never install it.
                        // Open launches an already-installed package, while Install explicitly
                        // hands the downloaded APK to Android's package installer.
                        val result = when {
                            // A newer downloaded APK must go through Android's installer.
                            // Do not open the currently installed version when "Update" is shown.
                            state?.installed == true && state.isUpdateAvailable -> {
                                viewModel.installDownload(item) { errorMessage = it }
                                Result.success(Unit)
                            }

                            // Only open the installed package when the downloaded APK is
                            // already installed at the same/newer version.
                            state?.installed == true -> {
                                if (state.launchIntent != null) {
                                    if (InstalledApkStateResolver.launchInstalledApp(context, state)) {
                                        Result.success(Unit)
                                    } else {
                                        Result.failure(IllegalStateException("The installed application cannot be opened on this device."))
                                    }
                                } else {
                                    Result.failure(IllegalStateException("This application does not expose a launcher activity."))
                                }
                            }

                            else -> {
                                viewModel.installDownload(item) { errorMessage = it }
                                Result.success(Unit)
                            }
                        }
                        result.onFailure { errorMessage = it.message ?: "Android could not complete the application action." }
                    },
                    onPause = { viewModel.pause(item) },
                    onResume = { viewModel.resume(item) },
                    onRetry = { viewModel.retry(item) },
                    onInspect = { selectedApk = item },
                    onDelete = { viewModel.delete(item) }
                )
            } else {
                FileDownloadCard(
                    item = item,
                    onPrimary = {
                        when {
                            item.status in setOf("downloading", "queued", "retrying") -> viewModel.pause(item)
                            item.status == "paused" -> viewModel.resume(item)
                            item.status in setOf("failed", "cancelled") -> viewModel.retry(item)
                            else -> shareDownload(context, item).onFailure { errorMessage = it.message ?: "Android could not share this file." }
                        }
                    },
                    onDelete = { viewModel.delete(item) }
                )
            }
        }
    }

    selectedApk?.let { item ->
        val file = item.localPath?.let(::File)
        val state = appStates[item.id]
        AlertDialog(
            onDismissRequest = { selectedApk = null },
            title = { Text(state?.label ?: item.fileName) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Package: ${state?.packageName ?: "Unavailable"}")
                    Text("Version: ${state?.downloadedVersionName ?: "Unavailable"}")
                    Text("Size: ${formatDownloadBytes(item.downloadedBytes.takeIf { it > 0 } ?: file?.length() ?: 0)}")
                    Text(if (state?.installed == true) "Installed" else "Not installed")
                }
            },
            confirmButton = { TextButton(onClick = { selectedApk = null }) { Text(tr("Close")) } }
        )
    }

    errorMessage?.let { message ->
        AlertDialog(
            onDismissRequest = { errorMessage = null },
            icon = { Icon(Icons.Default.ErrorOutline, contentDescription = null) },
            title = { Text(tr("Action unavailable")) },
            text = { Text(message) },
            confirmButton = { TextButton(onClick = { errorMessage = null }) { Text(tr("Close")) } }
        )
    }
}

@Composable
private fun ApplicationDownloadCard(
    item: DownloadEntity,
    state: InstalledApkState?,
    onOpenRepository: (String, String) -> Unit,
    onPrimary: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onRetry: () -> Unit,
    onInspect: () -> Unit,
    onDelete: () -> Unit
) {
    val primaryLabel = when {
        item.status !in setOf("completed", "installable") -> when (item.status) { "paused" -> "Resume"; "failed", "cancelled" -> "Retry"; else -> "Pause" }
        state?.installed == true && state.isUpdateAvailable -> "Update"
        state?.installed == true -> "Open"
        item.localPath?.let(::File)?.isFile != true -> "Download again"
        else -> "Install"
    }
    val repository = remember(item.sourceUrl) { repositoryFromDownloadUrl(item.sourceUrl) }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(state?.icon)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = state?.label ?: item.fileName.substringBeforeLast('.'),
                        modifier = Modifier.then(if (repository != null) Modifier.clickable { onOpenRepository(repository.first, repository.second) } else Modifier),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (repository != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(state?.packageName ?: "APK application", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${state?.downloadedVersionName?.let { "v$it" } ?: "Version unavailable"} · ${formatDownloadBytes(item.totalBytes.takeIf { it > 0 } ?: item.downloadedBytes)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (repository != null) Text("${repository.first}/${repository.second}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = onInspect) { Icon(Icons.Default.MoreHoriz, contentDescription = tr("Application details")) }
            }
            if (item.status !in setOf("completed", "installable")) DownloadProgressDetails(item)
            Text(
                when {
                    item.status !in setOf("completed", "installable") -> item.status.replaceFirstChar { it.uppercase() }
                    item.localPath?.let(::File)?.isFile != true -> "APK unavailable — download again"
                    state?.installed == true && state.isUpdateAvailable -> "Update available"
                    state?.installed == true -> "Installed"
                    else -> "Ready to install"
                },
                color = if (state?.installed == true) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.Bold
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onPrimary, modifier = Modifier.weight(1f)) {
                    Icon(when (primaryLabel) { "Open" -> Icons.Default.PlayArrow; "Install", "Update", "Download again" -> Icons.Default.Android; "Resume" -> Icons.Default.PlayArrow; "Retry" -> Icons.Default.Refresh; else -> Icons.Default.Pause }, contentDescription = null)
                    Spacer(Modifier.width(6.dp)); Text(primaryLabel)
                }
                OutlinedButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = tr("Delete download")) }
            }
        }
    }
}

@Composable
private fun FileDownloadCard(item: DownloadEntity, onPrimary: () -> Unit, onDelete: () -> Unit) {
    Surface(modifier = Modifier.fillMaxWidth(), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainer, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(Modifier.size(50.dp), shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.surfaceContainerHigh) { Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.InsertDriveFile, contentDescription = null) } }
                Column(Modifier.weight(1f)) {
                    Text(item.fileName, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("${item.status.replaceFirstChar { it.uppercase() }} \u00b7 ${formatDownloadBytes(item.totalBytes.takeIf { it > 0 } ?: item.downloadedBytes)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = onPrimary) { Icon(when (item.status) { "paused" -> Icons.Default.PlayArrow; "failed", "cancelled" -> Icons.Default.Refresh; "completed", "installable" -> Icons.Default.Share; else -> Icons.Default.Pause }, contentDescription = tr("File action")) }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, contentDescription = tr("Delete file")) }
            }
            if (item.status !in setOf("completed", "installable")) DownloadProgressDetails(item)
        }
    }
}

@Composable
private fun DownloadProgressDetails(item: DownloadEntity) {
    val active = item.status in setOf("queued", "downloading", "retrying", "verifying")
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (active && item.totalBytes <= 0L) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(6.dp))
        } else {
            LinearProgressIndicator(progress = { downloadProgressPercent(item) / 100f }, modifier = Modifier.fillMaxWidth().height(6.dp))
        }
        Text(downloadProgressText(item), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Clear download stage, komi-store style: waiting, downloading, paused, verifying. */
internal fun downloadStageLabel(status: String): String = when (status) {
    "queued" -> "Waiting to download"
    "downloading" -> "Downloading"
    "paused" -> "Paused"
    "verifying" -> "Verifying"
    "retrying" -> "Retrying"
    "completed", "installable" -> "Downloaded"
    "failed" -> "Failed"
    "cancelled" -> "Cancelled"
    else -> "Downloading"
}

internal fun downloadProgressText(item: DownloadEntity): String {
    val downloaded = item.downloadedBytes.coerceAtLeast(0L)
    val parts = mutableListOf(downloadStageLabel(item.status))
    if (item.totalBytes > 0L) {
        parts += "${downloadProgressPercent(item)}%"
        parts += "${formatDownloadBytes(downloaded)} of ${formatDownloadBytes(item.totalBytes)}"
        parts += "${formatDownloadBytes((item.totalBytes - downloaded).coerceAtLeast(0L))} left"
    } else {
        parts += "${formatDownloadBytes(downloaded)} downloaded"
    }
    if (item.speedBytesPerSecond > 0L) parts += "${formatDownloadBytes(item.speedBytesPerSecond)}/s"
    item.etaSeconds?.takeIf { it >= 0L }?.let { parts += "${formatDownloadEta(it)} left" }
    return parts.joinToString(" \u00b7 ")
}

private fun formatDownloadEta(seconds: Long): String = when {
    seconds < 60L -> "$seconds sec"
    seconds < 3600L -> "${seconds / 60} min ${seconds % 60} sec"
    else -> "${seconds / 3600} h ${(seconds % 3600) / 60} min"
}

@Composable
private fun AppIcon(icon: Drawable?) {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = icon) {
        value = if (icon == null) {
            null
        } else {
            withContext(Dispatchers.Default) {
                runCatching { drawableToBitmap(icon).asImageBitmap() }.getOrNull()
            }
        }
    }
    Surface(Modifier.size(64.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        val resolved = bitmap
        if (resolved == null) Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Android, contentDescription = tr("Application"), modifier = Modifier.size(32.dp)) }
        else Image(bitmap = resolved, contentDescription = tr("Application icon"), modifier = Modifier.padding(8.dp).fillMaxSize())
    }
}

private fun drawableToBitmap(drawable: Drawable): Bitmap {
    val targetDrawable = drawable.constantState?.newDrawable()?.mutate() ?: drawable
    val width = targetDrawable.intrinsicWidth.takeIf { it > 0 }?.coerceAtMost(192) ?: 192
    val height = targetDrawable.intrinsicHeight.takeIf { it > 0 }?.coerceAtMost(192) ?: 192
    return Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
        val canvas = Canvas(bitmap)
        targetDrawable.setBounds(0, 0, canvas.width, canvas.height)
        targetDrawable.draw(canvas)
    }
}

private fun repositoryFromDownloadUrl(url: String): Pair<String, String>? {
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
    val host = uri.host?.lowercase() ?: return null
    val parts = uri.pathSegments
    if (host == "github.com" && parts.size >= 5 && parts[2].equals("releases", true) && parts[3].equals("download", true)) {
        return parts[0].takeIf(String::isNotBlank)?.let { owner -> parts[1].takeIf(String::isNotBlank)?.let { repo -> owner to repo } }
    }
    if (host == "api.github.com" && parts.size >= 6 && parts[0] == "repos" && parts[3].equals("releases", true) && parts[4].equals("assets", true)) {
        return parts[1].takeIf(String::isNotBlank)?.let { owner -> parts[2].takeIf(String::isNotBlank)?.let { repo -> owner to repo } }
    }
    return null
}

private fun openNativeRepository(context: Context, owner: String, repo: String) {
    val intent = Intent(context, MainActivity::class.java).apply {
        data = Uri.parse("githubrock://repo/${Uri.encode(owner)}/${Uri.encode(repo)}")
    }
    runCatching { context.startActivity(intent) }
}

private fun shareDownload(context: Context, item: DownloadEntity): Result<Unit> = runCatching {
    val file = requireNotNull(item.localPath?.let(::File)) { "The downloaded file is no longer available." }
    require(file.isFile) { "The downloaded file is no longer available." }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "application/octet-stream"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }, "Share ${item.fileName}").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

private fun downloadProgressPercent(item: DownloadEntity): Int = when {
    item.status in setOf("completed", "installable") -> 100
    item.totalBytes <= 0 -> 0
    else -> (item.downloadedBytes.coerceAtLeast(0) * 100 / item.totalBytes).toInt().coerceIn(0, 100)
}

private fun formatDownloadBytes(bytes: Long): String = when {
    bytes >= 1_073_741_824 -> "%.1f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576 -> "%.1f MB".format(bytes / 1_048_576.0)
    bytes >= 1_024 -> "%.1f KB".format(bytes / 1_024.0)
    else -> "$bytes B"
}