package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.DownloadDao
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class PendingUpdatesBadgeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val trackedAppDao: TrackedAppDao,
    downloadDao: DownloadDao,
    preferences: AppPreferences,
    private val updates: GitHubAppUpdateRepository
) : ViewModel() {
    val pendingUpdateApps: StateFlow<List<TrackedAppEntity>> = trackedAppDao.observeAll()
        .catch { error -> if (error is CancellationException) throw error; emit(emptyList()) }
        .map { apps -> apps.filter(::hasPendingAppUpdate) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val pendingBadgeCount: StateFlow<Int> = combine(
        pendingUpdateApps,
        preferences.pendingUpdatesBadge
    ) { pending, badgeEnabled ->
        if (!badgeEnabled) 0 else pending.size
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    val activeDownloadCount: StateFlow<Int> = downloadDao.observeAll()
        .catch { error -> if (error is CancellationException) throw error; emit(emptyList()) }
        .map { items ->
            items.count { item ->
                item.status in setOf(
                    DownloadState.QUEUED.wireValue,
                    DownloadState.DOWNLOADING.wireValue,
                    DownloadState.RETRYING.wireValue,
                    DownloadState.VERIFYING.wireValue
                )
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0)

    init {
        // Automatic update check on app open: GitHub Rock tracks itself
        // (seeded once) and every enabled tracked app is checked against
        // its real release source. Results feed the Downloads badge and
        // the in-Downloads update popup; installing still needs the
        // user's tap in Downloads. Failures (offline, no release yet)
        // stay silent here and are shown honestly on manual check.
        viewModelScope.launch {
            runCatching {
                val self = withContext(Dispatchers.IO) {
                    val info = runCatching {
                        @Suppress("DEPRECATION")
                        context.packageManager.getPackageInfo(context.packageName, 0)
                    }.getOrNull()
                    val code = info?.let {
                        if (Build.VERSION.SDK_INT >= 28) it.longVersionCode
                        else @Suppress("DEPRECATION") it.versionCode.toLong()
                    }
                    updates.ensureSelfTracked(context.packageName, info?.versionName, code)
                }
                // Refresh installed versions first: an app updated outside
                // GitHub Rock otherwise keeps a phantom "update available"
                // badge. Only overwrite when the package is actually found.
                withContext(Dispatchers.IO) {
                    trackedAppDao.observeAll().first().forEach { app ->
                        val pkg = app.packageName?.takeIf(String::isNotBlank) ?: return@forEach
                        val info = runCatching {
                            @Suppress("DEPRECATION")
                            context.packageManager.getPackageInfo(pkg, 0)
                        }.getOrNull() ?: return@forEach
                        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
                        else @Suppress("DEPRECATION") info.versionCode.toLong()
                        updates.setInstalledVersion(app.id, pkg, info.versionName, code)
                    }
                }
                // Throttle the on-open check: re-checking every app on every
                // app open burns the shared anonymous GitHub rate limit.
                // Manual Check all and the scheduled worker are unaffected.
                val now = System.currentTimeMillis()
                val ids = trackedAppDao.observeAll().first()
                    .filter { it.enabled && !it.permanentlyIgnored }
                    .filter { app ->
                        (app.id == self.id && app.lastCheckedAt == null) ||
                            now - (app.lastCheckedAt ?: 0L) > AUTO_CHECK_INTERVAL_MS
                    }
                    .map { it.id }
                if (ids.isNotEmpty()) updates.checkForUpdates(ids)
            }
        }
    }
    private companion object {
        const val AUTO_CHECK_INTERVAL_MS = 6 * 60 * 60 * 1000L
    }
}
