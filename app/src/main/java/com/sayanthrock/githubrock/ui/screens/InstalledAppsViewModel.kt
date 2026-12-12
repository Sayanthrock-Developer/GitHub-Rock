package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledDeviceApp(
    val label: String,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val isSystemApp: Boolean
)

data class InstalledAppsUiState(
    val loading: Boolean = true,
    val query: String = "",
    val showSystem: Boolean = false,
    val allApps: List<InstalledDeviceApp> = emptyList(),
    val trackedPackages: Set<String> = emptySet()
) {
    val visibleApps: List<InstalledDeviceApp>
        get() = filterInstalledApps(allApps, query, showSystem)
}

internal fun filterInstalledApps(
    apps: List<InstalledDeviceApp>,
    query: String,
    showSystem: Boolean
): List<InstalledDeviceApp> {
    val normalized = query.trim()
    return apps.filter { app ->
        (showSystem || !app.isSystemApp) &&
            (normalized.isBlank() ||
                app.label.contains(normalized, ignoreCase = true) ||
                app.packageName.contains(normalized, ignoreCase = true))
    }
}

@HiltViewModel
class InstalledAppsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    trackedAppDao: TrackedAppDao
) : ViewModel() {
    private val loading = MutableStateFlow(true)
    private val query = MutableStateFlow("")
    private val showSystem = MutableStateFlow(false)
    private val allApps = MutableStateFlow<List<InstalledDeviceApp>>(emptyList())

    private val trackedPackages: StateFlow<Set<String>> = trackedAppDao.observeAll()
        .let { flow ->
            combine(flow, MutableStateFlow(Unit)) { list, _ ->
                list.mapNotNull { it.packageName?.takeIf(String::isNotBlank) }.toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val uiState: StateFlow<InstalledAppsUiState> = combine(
        loading,
        query,
        showSystem,
        allApps,
        trackedPackages
    ) { isLoading, currentQuery, includeSystem, apps, tracked ->
        InstalledAppsUiState(
            loading = isLoading,
            query = currentQuery,
            showSystem = includeSystem,
            allApps = apps,
            trackedPackages = tracked
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InstalledAppsUiState())

    private var refreshJob: Job? = null

    init {
        refresh()
    }

    fun setQuery(value: String) {
        query.value = value
    }

    fun setShowSystem(enabled: Boolean) {
        showSystem.value = enabled
    }

    fun refresh() {
        refreshJob?.cancel()
        refreshJob = viewModelScope.launch {
            loading.value = true
            allApps.value = withContext(Dispatchers.IO) { loadLauncherApps() }
            loading.value = false
        }
    }

    @Suppress("DEPRECATION")
    private fun loadLauncherApps(): List<InstalledDeviceApp> = runCatching {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .mapNotNull { resolve ->
                val pkg = resolve.activityInfo?.packageName ?: return@mapNotNull null
                val info = runCatching {
                    if (Build.VERSION.SDK_INT >= 33) {
                        pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        pm.getPackageInfo(pkg, 0)
                    }
                }.getOrNull()
                val appInfo = info?.applicationInfo
                val isSystem = appInfo != null &&
                    ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                        (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
                val label = resolve.loadLabel(pm)?.toString()?.takeIf(String::isNotBlank)
                    ?: appInfo?.let { pm.getApplicationLabel(it).toString() }
                    ?: pkg
                val versionCode = info?.let {
                    if (Build.VERSION.SDK_INT >= 28) it.longVersionCode else it.versionCode.toLong()
                } ?: 0L
                InstalledDeviceApp(
                    label = label,
                    packageName = pkg,
                    versionName = info?.versionName,
                    versionCode = versionCode,
                    isSystemApp = isSystem
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }.getOrDefault(emptyList())
}
