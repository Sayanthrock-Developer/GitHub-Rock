package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.util.InstalledApkStateResolver
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import java.io.File
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class RepositoryAppPackageState(
    val appName: String,
    val packageName: String,
    val versionName: String,
    val apkPath: String,
    val installed: Boolean,
    val openable: Boolean,
    val icon: Drawable? = null,
    val installedVersionName: String? = null,
    val updateAvailable: Boolean = false,
    val canRequestInstall: Boolean = true
) {
    val statusLabel: String
        get() = when {
            updateAvailable -> "Update available"
            installed -> "Installed"
            else -> "Ready to install"
        }

    val actionLabel: String
        get() = when {
            updateAvailable -> "Install update"
            installed -> "Reinstall APK"
            else -> "Install downloaded APK"
        }
}

internal fun findRepositoryDownloadedApk(downloads: List<DownloadEntity>, releases: List<Release>): DownloadEntity? {
    val apkNames = releases.asSequence()
        .flatMap { it.assets.asSequence() }
        .map { it.name.trim().lowercase(Locale.ROOT) }
        .filter { it.endsWith(".apk") }
        .toSet()
    if (apkNames.isEmpty()) return null

    return downloads.asSequence()
        .filter { it.status == "completed" }
        .filter { it.localPath?.endsWith(".apk", ignoreCase = true) == true }
        .filter { it.fileName.trim().lowercase(Locale.ROOT) in apkNames }
        .maxByOrNull(DownloadEntity::createdAt)
}

@Composable
internal fun rememberRepositoryAppPackageState(downloads: List<DownloadEntity>, releases: List<Release>): RepositoryAppPackageState? {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick += 1
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val state by produceState<RepositoryAppPackageState?>(initialValue = null, key1 = downloads, key2 = releases, key3 = resumeTick) {
        value = withContext(Dispatchers.IO) {
            resolveRepositoryAppPackageState(context.applicationContext, downloads, releases)
        }
    }
    return state
}

private fun resolveRepositoryAppPackageState(context: Context, downloads: List<DownloadEntity>, releases: List<Release>): RepositoryAppPackageState? {
    val download = findRepositoryDownloadedApk(downloads, releases) ?: return null
    val apk = download.localPath?.let(::File)?.takeIf(File::isFile) ?: return null
    val inspection = InstalledApkStateResolver.resolve(context, apk) ?: return null
    val canRequestInstall = Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    return RepositoryAppPackageState(
        appName = inspection.label ?: inspection.packageName,
        packageName = inspection.packageName,
        versionName = inspection.downloadedVersionName.orEmpty(),
        installedVersionName = inspection.installedVersionName,
        apkPath = apk.absolutePath,
        installed = inspection.installed,
        updateAvailable = inspection.isUpdateAvailable,
        openable = inspection.launchIntent != null,
        canRequestInstall = canRequestInstall,
        icon = inspection.icon
    )
}

@Composable
internal fun RepositoryAppInstallPanel(
    state: RepositoryAppPackageState,
    onInstall: () -> Unit,
    onOpen: () -> Unit,
    onUninstall: () -> Unit,
    onEnableInstallPermission: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(28.dp)
    val buttonShape = RoundedCornerShape(18.dp)
    val accent = if (state.updateAvailable || !state.installed) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.tertiary
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Premium gradient hero: icon, name and package identity.
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = .55f),
                                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .35f),
                                MaterialTheme.colorScheme.surfaceContainer
                            )
                        )
                    )
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        modifier = Modifier.size(64.dp),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(2.dp, accent.copy(alpha = .45f)),
                        shadowElevation = 4.dp
                    ) {
                        when (val artwork = state.icon) {
                            null -> Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    RockIcon.Android.vector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(32.dp),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            else -> AsyncImage(
                                model = artwork,
                                contentDescription = "${state.appName} application icon",
                                modifier = Modifier.clip(RoundedCornerShape(20.dp)),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            state.appName,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            state.packageName,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Status pill on its own line so it never squeezes the title.
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accent.copy(alpha = .14f),
                    border = BorderStroke(1.dp, accent.copy(alpha = .40f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(RoundedCornerShape(50))
                                .background(accent)
                        )
                        Text(
                            state.statusLabel,
                            color = accent,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Version tiles: downloaded vs installed, real values only.
                val versionTiles = listOfNotNull(
                    state.versionName.takeIf(String::isNotBlank)?.let { tr("Version") to it },
                    state.installedVersionName?.takeIf(String::isNotBlank)?.let { tr("Installed") to it }
                )
                if (versionTiles.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        versionTiles.forEach { (label, value) ->
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = .65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        label.uppercase(Locale.ROOT),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        value,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                if (state.installed) {
                    // Stack actions on narrow widths / large font scales so
                    // labels stay readable and tappable at any DPI.
                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val stackActions = maxWidth < 340.dp || LocalDensity.current.fontScale > 1.25f
                        if (stackActions) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onOpen,
                                    enabled = state.openable,
                                    shape = buttonShape,
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                                ) {
                                    Icon(RockIcon.Launch.vector(), contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(tr("Open"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                OutlinedButton(
                                    onClick = onUninstall,
                                    shape = buttonShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = .55f)),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(RockIcon.Delete.vector(), contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(tr("Uninstall"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onUninstall,
                                    shape = buttonShape,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = .55f)),
                                    modifier = Modifier.weight(1f).heightIn(min = 56.dp),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error)
                                ) {
                                    Icon(RockIcon.Delete.vector(), contentDescription = null)
                                    Spacer(Modifier.width(7.dp))
                                    Text(tr("Uninstall"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Button(
                                    onClick = onOpen,
                                    enabled = state.openable,
                                    shape = buttonShape,
                                    modifier = Modifier.weight(1f).heightIn(min = 56.dp)
                                ) {
                                    Icon(RockIcon.Launch.vector(), contentDescription = null)
                                    Spacer(Modifier.width(7.dp))
                                    Text(tr("Open"), fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }

                if (!state.canRequestInstall) {
                    OutlinedButton(
                        onClick = onEnableInstallPermission,
                        shape = buttonShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) {
                        Icon(RockIcon.InstallMobile.vector(), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            tr("Allow APK installation"),
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        tr("Android is blocking installs from GitHub Rock. Allow this app to install unknown apps, then return here and tap Install."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    Button(
                        onClick = onInstall,
                        shape = buttonShape,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                    ) {
                        Icon(RockIcon.InstallMobile.vector(), contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            state.actionLabel,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Uses the single validated installer path shared with the Downloads/Library state resolver.
 * Keeping the handoff in one implementation prevents this UI from drifting back to a weaker
 * ACTION_VIEW/FileProvider flow.
 */
internal fun installRepositoryApk(context: Context, state: RepositoryAppPackageState): Result<Unit> =
    InstalledApkStateResolver.launchInstaller(context, File(state.apkPath))

internal fun openRepositoryInstallPermissionSettings(context: Context): Result<Unit> = runCatching {
    context.startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

internal fun openRepositoryApp(context: Context, state: RepositoryAppPackageState): Result<Unit> = runCatching {
    val launchIntent = requireNotNull(context.packageManager.getLaunchIntentForPackage(state.packageName)) { "This application does not expose a launcher activity." }
    context.startActivity(launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

internal fun requestRepositoryAppUninstall(context: Context, state: RepositoryAppPackageState): Result<Unit> = runCatching {
    context.startActivity(Intent(Intent.ACTION_DELETE, Uri.parse("package:${state.packageName}")).apply {
        putExtra(Intent.EXTRA_RETURN_RESULT, false)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    })
}
