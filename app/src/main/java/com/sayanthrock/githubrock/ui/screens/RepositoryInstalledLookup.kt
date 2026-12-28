package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.DownloadDao
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.UpdateHistoryDao
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

/** Live on-device install status associated with a GitHub repository. */
data class InstalledRepoAppStatus(
    val packageName: String,
    val versionName: String?,
    val installed: Boolean = true,
    /** Real requested permissions of the installed version; null = not reported. */
    val requestedPermissions: List<String>? = null
)

internal fun normalizeRepoKey(owner: String, repository: String): String? {
    val cleanOwner = owner.trim()
    val cleanRepo = repository.trim()
    if (cleanOwner.isBlank() || cleanRepo.isBlank()) return null
    return "$cleanOwner/$cleanRepo".lowercase(Locale.ROOT)
}

internal fun normalizeRepoFullName(fullName: String?): String? {
    val raw = fullName?.trim().orEmpty()
    val owner = raw.substringBefore('/', "")
    val repo = raw.substringAfter('/', "")
    return normalizeRepoKey(owner, repo)
}

@HiltViewModel
class RepositoryInstalledAppsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    trackedAppDao: TrackedAppDao,
    downloadDao: DownloadDao,
    updateHistoryDao: UpdateHistoryDao
) : ViewModel() {
    val installedByRepo: StateFlow<Map<String, InstalledRepoAppStatus>> = combine(
        trackedAppDao.observeAll(),
        downloadDao.observeAll(),
        updateHistoryDao.observeAll()
    ) { trackedApps, downloads, history ->
        val pm = context.packageManager
        val candidatesByRepo = LinkedHashMap<String, LinkedHashSet<String>>()

        trackedApps.forEach { app ->
            val key = normalizeRepoKey(app.owner, app.repository) ?: return@forEach
            val pkg = app.packageName?.trim()?.takeIf(String::isNotBlank) ?: return@forEach
            candidatesByRepo.getOrPut(key) { LinkedHashSet() }.add(pkg)
        }
        downloads.forEach { item ->
            val key = normalizeRepoFullName(item.repositoryFullName) ?: return@forEach
            val pkg = item.packageName?.trim()?.takeIf(String::isNotBlank) ?: return@forEach
            candidatesByRepo.getOrPut(key) { LinkedHashSet() }.add(pkg)
        }
        history.forEach { entry ->
            val key = normalizeRepoFullName(entry.repositoryFullName) ?: return@forEach
            val pkg = entry.packageName.trim().takeIf(String::isNotBlank) ?: return@forEach
            candidatesByRepo.getOrPut(key) { LinkedHashSet() }.add(pkg)
        }

        val resolved = LinkedHashMap<String, InstalledRepoAppStatus>()
        candidatesByRepo.forEach { (key, packageNames) ->
            var foundInstalled = false
            for (pkg in packageNames) {
                val installedInfo = installedPackageInfoOrNull(pm, pkg)
                if (installedInfo != null) {
                    resolved[key] = InstalledRepoAppStatus(
                        packageName = pkg,
                        versionName = installedInfo.first.takeIf(String::isNotBlank),
                        installed = true,
                        requestedPermissions = installedInfo.second
                    )
                    foundInstalled = true
                    break
                }
            }
            // Known package for this repo but not on the phone: show
            // "Not installed" clearly instead of showing nothing.
            if (!foundInstalled) {
                packageNames.firstOrNull()?.let { pkg ->
                    resolved[key] = InstalledRepoAppStatus(pkg, null, installed = false)
                }
            }
        }
        resolved
    }
        .flowOn(Dispatchers.IO)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyMap()
        )
}

@Suppress("DEPRECATION")
private fun installedPackageInfoOrNull(
    pm: PackageManager,
    packageName: String
): Pair<String, List<String>?>? =
    runCatching {
        val info = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(
                packageName,
                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS.toLong())
            )
        } else {
            pm.getPackageInfo(packageName, PackageManager.GET_PERMISSIONS)
        }
        info.versionName.orEmpty() to info.requestedPermissions?.toList()?.sorted()
    }.getOrNull()
