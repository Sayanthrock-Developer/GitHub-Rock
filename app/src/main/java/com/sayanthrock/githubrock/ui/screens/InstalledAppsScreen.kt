package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.RockScreenHeroHeader
import com.sayanthrock.githubrock.ui.components.RockSearchBar
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.core.util.ExternalActionResult
import com.sayanthrock.githubrock.core.util.ExternalAppActions
import com.sayanthrock.githubrock.ui.components.ExternalActionPrompt
import com.sayanthrock.githubrock.updates.ExodusPrivacy
import androidx.core.content.FileProvider
import java.io.File
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Device-installed apps browser inspired by AppMarket's InstalledAppsScreen.
 * QUERY_ALL_PACKAGES is declared, so every installed package (system and
 * non-launcher apps included) is scanned and joined with linked GitHub
 * update sources; Open is offered only for apps with a launcher screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstalledAppsScreen(
    onBack: () -> Unit,
    onTrackApp: (packageName: String, versionName: String?) -> Unit,
    viewModel: InstalledAppsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var selectedApp by remember { mutableStateOf<InstalledDeviceApp?>(null) }
    var pendingUninstall by remember { mutableStateOf<InstalledDeviceApp?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) viewModel.refresh()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val subtitle = if (state.visibleApps.size == state.allApps.size) {
        "${state.allApps.size} app${if (state.allApps.size == 1) "" else "s"} on this device"
    } else {
        "${state.visibleApps.size} of ${state.allApps.size} apps shown"
    }
    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = RockSpacing.screen, vertical = RockSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        RockScreenHeroHeader(
            title = tr("Installed apps"),
            eyebrow = tr("DEVICE"),
            subtitle = subtitle,
            onBack = onBack,
            trailing = {
                IconButton(onClick = viewModel::refresh) {
                    Icon(Icons.Default.Refresh, contentDescription = tr("Refresh installed apps"))
                }
            }
        )

        RockSearchBar(
            query = state.query,
            onQueryChange = viewModel::setQuery,
            placeholder = tr("Search by name or package…")
        )

        val updateCount = state.updatesByPackage.values.count { it.updateAvailable }
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.lg),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    when {
                        updateCount > 0 -> "$updateCount ${tr("updates available")}"
                        state.trackedPackages.isEmpty() -> tr("No apps linked for updates yet")
                        else -> tr("Linked apps are up to date")
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "${state.allApps.size} ${tr("installed")} · ${state.trackedPackages.size} ${tr("linked")} · " +
                        tr("Updates are checked only for linked GitHub sources."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = viewModel::checkUpdates,
                    enabled = !state.checkingUpdates && !state.loading,
                    shape = RoundedCornerShape(50)
                ) {
                    if (state.checkingUpdates) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(tr("Checking for updates…"), modifier = Modifier.padding(start = 8.dp))
                    } else {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(tr("Check updates"), modifier = Modifier.padding(start = 6.dp))
                    }
                }
                state.message?.let { message ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            tr(message),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = viewModel::dismissMessage) { Text(tr("OK")) }
                    }
                }
            }
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            InstalledAppFilter.entries.forEach { option ->
                FilterChip(
                    selected = state.filter == option,
                    onClick = { viewModel.setFilter(option) },
                    label = { Text(tr(option.label())) }
                )
            }
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(tr("Sort"), fontWeight = FontWeight.SemiBold)
            InstalledAppSort.entries.forEach { option ->
                FilterChip(
                    selected = state.sort == option,
                    onClick = { viewModel.setSort(option) },
                    label = { Text(tr(option.label())) }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Export list"), fontWeight = FontWeight.SemiBold, modifier = Modifier.align(Alignment.CenterVertically))
            listOf("Markdown", "CSV", "JSON").forEach { format ->
                TextButton(onClick = {
                    val text = when (format) {
                        "CSV" -> exportInstalledAppsCsv(state.visibleApps)
                        "JSON" -> exportInstalledAppsJson(state.visibleApps)
                        else -> exportInstalledAppsMarkdown(state.visibleApps)
                    }
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, "Installed apps")
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    runCatching { context.startActivity(Intent.createChooser(send, "Export installed apps")) }
                }) { Text(format) }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.lg),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Show system apps"), fontWeight = FontWeight.SemiBold)
                    Text(
                        tr("Include apps that came pre-installed with the system"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.showSystem, onCheckedChange = viewModel::setShowSystem)
            }
        }

        when {
            state.loading && state.allApps.isEmpty() -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            state.visibleApps.isEmpty() -> {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RockRadius.xl),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(tr("No matching apps"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            tr("Try a different search or enable Show system apps."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.visibleApps, key = { it.packageName }) { app ->
                        InstalledAppRowCard(
                            app = app,
                            isTracked = app.packageName in state.trackedPackages,
                            updateInfo = state.updatesByPackage[app.packageName],
                            onOpen = {
                                context.packageManager.getLaunchIntentForPackage(app.packageName)?.let { intent ->
                                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    runCatching { context.startActivity(intent) }
                                }
                            },
                            onUninstall = {
                                if (app.packageName != context.packageName) pendingUninstall = app
                            },
                            onTrack = { onTrackApp(app.packageName, app.versionName) },
                            onDetails = { selectedApp = app }
                        )
                    }
                }
            }
        }
    }

    pendingUninstall?.let { app ->
        AlertDialog(
            onDismissRequest = { pendingUninstall = null },
            title = { Text(tr("Uninstall") + " ${app.label}?") },
            text = {
                Text(
                    tr("Android will ask you to confirm. App data will be removed by Android.") +
                        if (app.isSystemApp) " " + tr("System apps may only be disabled or have updates removed.") else ""
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    pendingUninstall = null
                    val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }) { Text(tr("Uninstall")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingUninstall = null }) { Text(tr("Cancel")) }
            }
        )
    }

    selectedApp?.let { app ->
        ModalBottomSheet(onDismissRequest = { selectedApp = null }) {
            InstalledAppDetailsSheet(
                app = app,
                updateInfo = state.updatesByPackage[app.packageName],
                onUpdate = {
                    selectedApp = null
                    onTrackApp(app.packageName, app.versionName)
                },
                onClose = { selectedApp = null }
            )
        }
    }
}

@Composable
private fun InstalledAppRowCard(
    app: InstalledDeviceApp,
    isTracked: Boolean,
    updateInfo: InstalledAppUpdateInfo? = null,
    onOpen: () -> Unit,
    onUninstall: () -> Unit,
    onTrack: () -> Unit,
    onDetails: () -> Unit = {}
) {
    val context = LocalContext.current
    val iconBitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val drawable = context.packageManager.getApplicationIcon(app.packageName)
                val width = drawable.intrinsicWidth.coerceIn(1, 192)
                val height = drawable.intrinsicHeight.coerceIn(1, 192)
                val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, width, height)
                drawable.draw(canvas)
                bitmap.asImageBitmap()
            }.getOrNull()
        }
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Surface(
                    Modifier.size(46.dp),
                    shape = RoundedCornerShape(RockRadius.md),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = .12f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val loadedIcon = iconBitmap
                        if (loadedIcon != null) {
                            Image(loadedIcon, contentDescription = null, modifier = Modifier.size(36.dp))
                        } else {
                            Icon(Icons.Default.Android, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            app.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (app.isSystemApp) {
                            Surface(
                                shape = RoundedCornerShape(RockRadius.sm),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Text(
                                    tr("System"),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                        if (updateInfo?.updateAvailable == true) {
                            Surface(
                                shape = RoundedCornerShape(RockRadius.sm),
                                color = MaterialTheme.colorScheme.errorContainer
                            ) {
                                Text(
                                    tr("Update available"),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else if (isTracked) {
                            Surface(
                                shape = RoundedCornerShape(RockRadius.sm),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = .14f)
                            ) {
                                Text(
                                    tr("Tracked"),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                    Text(
                        app.packageName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    app.versionName?.takeIf(String::isNotBlank)?.let { version ->
                        Text(
                            "Version $version (${app.versionCode})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    updateInfo?.let { info ->
                        Text(
                            buildString {
                                append(info.repository)
                                info.latestVersionName?.takeIf(String::isNotBlank)?.let {
                                    append(" · ")
                                    append(if (info.updateAvailable) tr("Update to") else tr("Latest"))
                                    append(" ")
                                    append(it)
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (info.updateAvailable) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (info.updateAvailable) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (updateInfo?.updateAvailable == true) {
                    Button(onClick = onTrack, shape = RoundedCornerShape(50)) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(tr("Update"), modifier = Modifier.padding(start = 4.dp))
                    }
                } else {
                    OutlinedButton(onClick = onTrack, shape = RoundedCornerShape(50)) {
                        Icon(Icons.Default.Link, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(if (isTracked) tr("Tracked") else tr("Link updates"), modifier = Modifier.padding(start = 4.dp))
                    }
                }
                TextButton(onClick = onDetails) {
                    Text(tr("Details"))
                }
                if (app.hasLauncher) {
                    TextButton(onClick = onOpen) {
                        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(tr("Open"), modifier = Modifier.padding(start = 4.dp))
                    }
                }
                if (app.packageName != context.packageName) {
                    TextButton(onClick = onUninstall) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                        Text(tr("Uninstall"), modifier = Modifier.padding(start = 4.dp))
                    }
                }
            }
        }
    }
}

private fun InstalledAppFilter.label(): String = when (this) {
    InstalledAppFilter.ALL -> "All"
    InstalledAppFilter.UPDATES -> "Updates available"
    InstalledAppFilter.LINKED -> "Linked"
    InstalledAppFilter.USER -> "User"
    InstalledAppFilter.SYSTEM -> "System"
    InstalledAppFilter.DEBUGGABLE -> "Debuggable"
    InstalledAppFilter.SPLITS -> "With splits"
}

private fun InstalledAppSort.label(): String = when (this) {
    InstalledAppSort.NAME -> "Name"
    InstalledAppSort.PACKAGE -> "Package"
    InstalledAppSort.LAST_UPDATED -> "Last updated"
    InstalledAppSort.TARGET_SDK -> "Target SDK"
    InstalledAppSort.APK_SIZE -> "APK size"
}

private data class InstalledAppDetails(
    val permissions: List<Pair<String, Boolean>>,
    val activities: Int,
    val services: Int,
    val receivers: Int,
    val providers: Int,
    val certificateSha256: String?,
    val sourceDir: String?
)

@Suppress("DEPRECATION")
private fun loadInstalledAppDetails(context: Context, packageName: String): InstalledAppDetails? =
    runCatching {
        val pm = context.packageManager
        val signingFlag = if (Build.VERSION.SDK_INT >= 28) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            PackageManager.GET_SIGNATURES
        }
        val flags = PackageManager.GET_PERMISSIONS or PackageManager.GET_ACTIVITIES or
            PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS or
            PackageManager.GET_PROVIDERS or signingFlag
        val info: PackageInfo = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
        } else {
            pm.getPackageInfo(packageName, flags)
        }
        val requested = info.requestedPermissions?.toList().orEmpty()
        val grantedFlags = info.requestedPermissionsFlags
        val permissions = requested.mapIndexed { index, permission ->
            val granted = grantedFlags != null && index < grantedFlags.size &&
                (grantedFlags[index] and PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
            permission to granted
        }.sortedWith(compareByDescending<Pair<String, Boolean>> { it.second }.thenBy { it.first })
        val certBytes = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners?.firstOrNull()?.toByteArray()
        } else {
            info.signatures?.firstOrNull()?.toByteArray()
        }
        val cert = certBytes?.let { bytes ->
            MessageDigest.getInstance("SHA-256").digest(bytes)
                .joinToString(":") { byte -> "%02X".format(byte) }
        }
        InstalledAppDetails(
            permissions = permissions,
            activities = info.activities?.size ?: 0,
            services = info.services?.size ?: 0,
            receivers = info.receivers?.size ?: 0,
            providers = info.providers?.size ?: 0,
            certificateSha256 = cert,
            sourceDir = info.applicationInfo?.sourceDir
        )
    }.getOrNull()

private fun formatIst(epochMillis: Long): String =
    if (epochMillis <= 0L) "Not reported" else DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm")
        .withZone(ZoneId.of("Asia/Kolkata")).format(Instant.ofEpochMilli(epochMillis)) + " IST"

private fun formatBytes(bytes: Long): String = when {
    bytes <= 0L -> "Not reported"
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> "%.1f KB".format(bytes / 1024.0)
    else -> "%.1f MB".format(bytes / (1024.0 * 1024.0))
}

@Composable
private fun InstalledAppDetailsSheet(
    app: InstalledDeviceApp,
    updateInfo: InstalledAppUpdateInfo? = null,
    onUpdate: () -> Unit = {},
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val scope = rememberCoroutineScope()
    var externalPrompt by remember { mutableStateOf<ExternalActionResult?>(null) }
    val details by produceState<InstalledAppDetails?>(initialValue = null, app.packageName) {
        value = withContext(Dispatchers.IO) { loadInstalledAppDetails(context, app.packageName) }
    }
    Column(
        Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(app.label, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
        Text(app.packageName, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${app.versionName ?: ""} (${app.versionCode}) · ${if (app.isSystemApp) "System" else "User"} app" +
                if (app.debuggable) " · Debuggable" else ""
        )
        updateInfo?.let { info ->
            DetailRow(
                "Update source",
                info.repository + (info.latestVersionName?.let { " · ${tr("Latest")} $it" } ?: "") +
                    if (info.updateAvailable) " · ${tr("Update available")}" else ""
            )
        }
        DetailRow("Target / minimum SDK", "API ${app.targetSdk} / API ${app.minSdk}")
        DetailRow("Installer", app.installerPackage ?: "Not reported")
        DetailRow("First installed", formatIst(app.firstInstallTime))
        DetailRow("Last updated", formatIst(app.lastUpdateTime))
        DetailRow("APK size (base + splits)", formatBytes(app.apkSizeBytes))
        DetailRow("Split APKs", app.splitCount.toString())
        val loaded = details
        if (loaded == null) {
            CircularProgressIndicator()
        } else {
            DetailRow(
                "Components",
                "Activities ${loaded.activities} · Services ${loaded.services} · " +
                    "Receivers ${loaded.receivers} · Providers ${loaded.providers}"
            )
            DetailRow("Signing certificate SHA-256", loaded.certificateSha256 ?: "Not reported")
            Text(
                tr("Permissions") + " (${loaded.permissions.count { it.second }}/${loaded.permissions.size} granted)",
                fontWeight = FontWeight.Bold
            )
            if (loaded.permissions.isEmpty()) {
                Text(tr("No permissions requested"), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                loaded.permissions.take(30).forEach { (permission, granted) ->
                    Text(
                        (if (granted) "✓ " else "○ ") + permission.removePrefix("android.permission."),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (granted) MaterialTheme.colorScheme.onSurface
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (loaded.permissions.size > 30) {
                    Text("+${loaded.permissions.size - 30} more in Android app settings", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Text(
            tr("Clear cache/data and force-stop are only available in Android app settings."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (updateInfo?.updateAvailable == true) {
                Button(onClick = onUpdate) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(tr("Update"), modifier = Modifier.padding(start = 4.dp))
                }
            }
            OutlinedButton(onClick = {
                val intent = context.packageManager.getLaunchIntentForPackage(app.packageName)
                if (intent == null) {
                    externalPrompt = ExternalActionResult.Failed(
                        "This app has no launcher screen to open."
                    )
                } else {
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                        .onFailure {
                            externalPrompt = ExternalActionResult.Failed(
                                "Could not open this app: " + (it.message ?: it.javaClass.simpleName)
                            )
                        }
                }
            }) { Text(tr("Open")) }
            OutlinedButton(onClick = {
                val result = ExternalAppActions.inspectWithAppManager(context, app.packageName)
                if (result !is ExternalActionResult.Started) externalPrompt = result
            }) { Text(tr("Inspect with App Manager")) }
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${app.packageName}"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }) { Text(tr("App settings")) }
            OutlinedButton(onClick = {
                clipboard.setText(AnnotatedString("${app.label} ${app.versionName ?: ""} (${app.versionCode})\n${app.packageName}"))
            }) { Text(tr("Copy package")) }
            ExodusPrivacy.reportUrl(app.packageName)?.let { url ->
                OutlinedButton(onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                }) { Text(tr("Tracker check (Exodus)")) }
            }
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val source = details?.sourceDir ?: return@OutlinedButton
                scope.launch {
                    val uri = withContext(Dispatchers.IO) {
                        runCatching {
                            val dir = File(context.cacheDir, "shared-apks").apply { mkdirs() }
                            val target = File(dir, "${app.packageName}-${app.versionName ?: app.versionCode}.apk")
                            File(source).inputStream().use { input ->
                                target.outputStream().use { output -> input.copyTo(output) }
                            }
                            FileProvider.getUriForFile(context, "${context.packageName}.files", target)
                        }.getOrNull()
                    }
                    if (uri != null) {
                        val send = Intent(Intent.ACTION_SEND).apply {
                            type = "application/vnd.android.package-archive"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            putExtra(
                                Intent.EXTRA_TEXT,
                                if (app.splitCount > 0) {
                                    "Base APK only — this app also has ${app.splitCount} split APK(s), so it may not install alone."
                                } else {
                                    "${app.label} ${app.versionName ?: ""}"
                                }
                            )
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(Intent.createChooser(send, "Share APK")) }
                    }
                }
            }) { Text(tr("Share APK")) }
            if (app.packageName != context.packageName) {
                OutlinedButton(onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_DELETE, Uri.parse("package:${app.packageName}"))
                                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }
                }) { Text(tr("Uninstall")) }
            }
            TextButton(onClick = onClose) { Text(tr("Close")) }
        }
        Spacer(Modifier.size(12.dp))
    }
    ExternalActionPrompt(externalPrompt) { externalPrompt = null }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column {
        Text(tr(label), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold)
    }
}
