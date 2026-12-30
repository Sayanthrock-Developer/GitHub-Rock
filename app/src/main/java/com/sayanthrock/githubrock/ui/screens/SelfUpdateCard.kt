package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import android.content.Context
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.local.state
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.ui.components.GlassCard
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** State of the one-tap GitHub Rock self-update check on the About screen. */
sealed interface SelfUpdateState {
    data object Idle : SelfUpdateState
    data object Checking : SelfUpdateState
    data class UpToDate(val latestVersion: String) : SelfUpdateState
    data class Available(val app: TrackedAppEntity) : SelfUpdateState
    data class Failed(val message: String) : SelfUpdateState
}

/**
 * Manual self-update check. The automatic check on app open
 * ([PendingUpdatesBadgeViewModel]) feeds the Downloads badge/popup; this is
 * the visible one-tap version in Settings > App information, using the same
 * free GitHub Releases route (no key or signup) and the same tracked row.
 */
@HiltViewModel
class SelfUpdateViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val updates: GitHubAppUpdateRepository
) : ViewModel() {
    var state by mutableStateOf<SelfUpdateState>(SelfUpdateState.Idle)
        private set

    fun check() {
        if (state is SelfUpdateState.Checking) return
        state = SelfUpdateState.Checking
        viewModelScope.launch {
            state = try {
                val self = withContext(Dispatchers.IO) {
                    val info = runCatching {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageInfo(context.packageName, 0)
                    }.getOrElse {
                        throw IllegalStateException("Could not read the installed GitHub Rock version.", it)
                    }
                    val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
                    else @Suppress("DEPRECATION") info.versionCode.toLong()
                    updates.ensureSelfTracked(context.packageName, info.versionName, code)
                }
                val result = updates.checkForUpdate(self.id)
                val version = result.trackedApp.latestVersionName ?: result.release.tagName
                if (result.updateAvailable && result.apkUrl != null) {
                    SelfUpdateState.Available(result.trackedApp)
                } else if (result.updateAvailable) {
                    SelfUpdateState.Failed("Release $version has no installable APK.")
                } else {
                    SelfUpdateState.UpToDate(version)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                SelfUpdateState.Failed(
                    error.message ?: "Could not check for updates. Check your connection and try again."
                )
            }
        }
    }
}

/** Short plain-text summary of release notes for the compact update card. */
internal fun selfUpdateNotesSummary(body: String?, maxLines: Int = 4): String? {
    val lines = body.orEmpty().lines()
        .map { it.trim().trimStart('#', '-', '*', ' ').trim() }
        .filter { it.isNotBlank() && !it.startsWith("http") }
    if (lines.isEmpty()) return null
    val summary = lines.take(maxLines).joinToString("\n")
    return if (summary.length > 320) summary.take(317).trimEnd() + "…" else summary
}

/** True when [download] is the queued APK for the self-update [app] row. */
internal fun isSelfUpdateDownload(download: DownloadEntity, app: TrackedAppEntity): Boolean {
    if (!download.repositoryFullName.equals("${app.owner}/${app.repository}", ignoreCase = true)) return false
    if (app.latestAssetId != null && download.assetId == app.latestAssetId) return true
    val url = app.latestApkUrl ?: return false
    return download.sourceUrl == url
}

/** 0f..1f download progress, or null when the total size is unknown. */
internal fun selfUpdateProgress(download: DownloadEntity): Float? =
    if (download.totalBytes > 0) {
        (download.downloadedBytes.toFloat() / download.totalBytes).coerceIn(0f, 1f)
    } else {
        null
    }

/**
 * Compact one-tap update card: current version, Check for updates, then
 * Download & Install through the existing verified download pipeline
 * (SHA-256 checked when the release asset provides a digest) with progress
 * and an Install tap when the APK is ready.
 */
@Composable
fun SelfUpdateCard(
    currentVersion: String,
    viewModel: SelfUpdateViewModel = hiltViewModel(),
    downloadsViewModel: DownloadsViewModel = hiltViewModel()
) {
    val downloads by downloadsViewModel.downloads.collectAsStateWithLifecycle()
    var feedback by androidx.compose.runtime.remember { mutableStateOf<String?>(null) }
    val state = viewModel.state
    val availableApp = (state as? SelfUpdateState.Available)?.app
    val download = availableApp?.let { app ->
        downloads.filter { isSelfUpdateDownload(it, app) }.maxByOrNull { it.createdAt }
    }

    GlassCard {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Default.SystemUpdate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(tr("App update"), fontWeight = FontWeight.Bold)
                    Text(
                        "${tr("Current version")}: $currentVersion",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            when (state) {
                SelfUpdateState.Idle -> Text(
                    tr("Check GitHub Releases for a newer GitHub Rock version."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SelfUpdateState.Checking -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(tr("Checking for updates…"), style = MaterialTheme.typography.bodySmall)
                }
                is SelfUpdateState.UpToDate -> Text(
                    "${tr("You are up to date")} (${state.latestVersion})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
                is SelfUpdateState.Available -> {
                    val app = state.app
                    Text(
                        "${tr("Update available")}: ${app.latestVersionName.orEmpty()}" +
                            (app.latestAssetSize?.let {
                                " · ${GitHubAppUpdateRepository.formatAssetSize(it)}"
                            } ?: ""),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    selfUpdateNotesSummary(app.releaseNotes)?.let { notes ->
                        Text(
                            notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (download != null) {
                        when (download.state) {
                            DownloadState.QUEUED, DownloadState.DOWNLOADING,
                            DownloadState.RETRYING, DownloadState.VERIFYING -> {
                                val progress = selfUpdateProgress(download)
                                if (progress != null) {
                                    LinearProgressIndicator(
                                        progress = { progress },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Text(
                                        "${tr("Downloading update")} ${(progress * 100).toInt()}%",
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                } else {
                                    LinearProgressIndicator(Modifier.fillMaxWidth())
                                    Text(
                                        tr("Downloading update…"),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            DownloadState.COMPLETED, DownloadState.INSTALLABLE -> Text(
                                tr("Downloaded and verified. Tap Install to update."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            DownloadState.FAILED, DownloadState.CANCELLED -> Text(
                                download.errorMessage ?: tr("Download failed. Tap Retry."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            DownloadState.PAUSED -> Text(
                                tr("Download paused. Tap Resume."),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                is SelfUpdateState.Failed -> Text(
                    tr(state.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            feedback?.let {
                Text(it, style = MaterialTheme.typography.bodySmall)
            }

            val readyToInstall = download?.state in
                setOf(DownloadState.COMPLETED, DownloadState.INSTALLABLE)
            val downloading = download?.state in setOf(
                DownloadState.QUEUED, DownloadState.DOWNLOADING,
                DownloadState.RETRYING, DownloadState.VERIFYING
            )
            Button(
                onClick = {
                    when {
                        readyToInstall && download != null ->
                            downloadsViewModel.installDownload(download) { feedback = it }
                        availableApp != null && download?.state == DownloadState.FAILED ->
                            downloadsViewModel.retry(download)
                        availableApp != null && download?.state == DownloadState.PAUSED ->
                            downloadsViewModel.resume(download)
                        availableApp != null ->
                            downloadsViewModel.queuePendingUpdates(listOf(availableApp)) {
                                feedback = it
                            }
                        else -> viewModel.check()
                    }
                },
                enabled = state !is SelfUpdateState.Checking && !downloading,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(RockRadius.md)
            ) {
                Text(
                    tr(
                        when {
                            readyToInstall -> "Install update"
                            downloading -> "Downloading…"
                            download?.state == DownloadState.FAILED -> "Retry download"
                            download?.state == DownloadState.PAUSED -> "Resume download"
                            availableApp != null -> "Download & Install"
                            state is SelfUpdateState.Failed -> "Try again"
                            state is SelfUpdateState.UpToDate -> "Check again"
                            else -> "Check for updates"
                        }
                    ),
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
