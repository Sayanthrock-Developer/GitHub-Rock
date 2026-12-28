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
import java.io.File
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstalledDeviceApp(
    val label: String,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long,
    val isSystemApp: Boolean,
    val targetSdk: Int = 0,
    val minSdk: Int = 0,
    val debuggable: Boolean = false,
    val splitCount: Int = 0,
    val apkSizeBytes: Long = 0L,
    val firstInstallTime: Long = 0L,
    val lastUpdateTime: Long = 0L,
    val installerPackage: String? = null
)

enum class InstalledAppSort { NAME, PACKAGE, LAST_UPDATED, TARGET_SDK, APK_SIZE }
enum class InstalledAppFilter { ALL, USER, SYSTEM, DEBUGGABLE, SPLITS }

data class InstalledAppsUiState(
    val loading: Boolean = true,
    val query: String = "",
    val showSystem: Boolean = false,
    val allApps: List<InstalledDeviceApp> = emptyList(),
    val trackedPackages: Set<String> = emptySet(),
    val sort: InstalledAppSort = InstalledAppSort.NAME,
    val filter: InstalledAppFilter = InstalledAppFilter.ALL,
    val visibleApps: List<InstalledDeviceApp> = emptyList()
)

internal fun filterInstalledApps(
    apps: List<InstalledDeviceApp>,
    query: String,
    showSystem: Boolean,
    filter: InstalledAppFilter = InstalledAppFilter.ALL
): List<InstalledDeviceApp> {
    val normalized = query.trim()
    return apps.filter { app ->
        val typeMatches = when (filter) {
            InstalledAppFilter.ALL -> showSystem || !app.isSystemApp
            InstalledAppFilter.USER -> !app.isSystemApp
            InstalledAppFilter.SYSTEM -> app.isSystemApp
            InstalledAppFilter.DEBUGGABLE -> app.debuggable && (showSystem || !app.isSystemApp)
            InstalledAppFilter.SPLITS -> app.splitCount > 0 && (showSystem || !app.isSystemApp)
        }
        typeMatches &&
            (normalized.isBlank() ||
                app.label.contains(normalized, ignoreCase = true) ||
                app.packageName.contains(normalized, ignoreCase = true))
    }
}

internal fun sortInstalledApps(
    apps: List<InstalledDeviceApp>,
    sort: InstalledAppSort
): List<InstalledDeviceApp> = when (sort) {
    InstalledAppSort.NAME -> apps.sortedBy { it.label.lowercase(Locale.ROOT) }
    InstalledAppSort.PACKAGE -> apps.sortedBy { it.packageName.lowercase(Locale.ROOT) }
    InstalledAppSort.LAST_UPDATED -> apps.sortedByDescending { it.lastUpdateTime }
    InstalledAppSort.TARGET_SDK -> apps.sortedByDescending { it.targetSdk }
    InstalledAppSort.APK_SIZE -> apps.sortedByDescending { it.apkSizeBytes }
}

internal fun exportInstalledAppsMarkdown(apps: List<InstalledDeviceApp>): String = buildString {
    appendLine("| App | Package | Version | Type | Target SDK | Splits |")
    appendLine("|---|---|---|---|---|---|")
    apps.forEach { app ->
        appendLine(
            "| ${app.label.replace("|", "\\|")} | ${app.packageName} | ${app.versionName ?: ""} (${app.versionCode}) | " +
                "${if (app.isSystemApp) "System" else "User"} | ${app.targetSdk} | ${app.splitCount} |"
        )
    }
}

internal fun exportInstalledAppsCsv(apps: List<InstalledDeviceApp>): String = buildString {
    appendLine("app,package,version_name,version_code,type,target_sdk,min_sdk,debuggable,splits,apk_size_bytes,installer")
    apps.forEach { app ->
        fun csv(value: String) = "\"" + value.replace("\"", "\"\"") + "\""
        appendLine(
            listOf(
                csv(app.label), csv(app.packageName), csv(app.versionName ?: ""), app.versionCode.toString(),
                if (app.isSystemApp) "system" else "user", app.targetSdk.toString(), app.minSdk.toString(),
                app.debuggable.toString(), app.splitCount.toString(), app.apkSizeBytes.toString(),
                csv(app.installerPackage ?: "")
            ).joinToString(",")
        )
    }
}

internal fun exportInstalledAppsJson(apps: List<InstalledDeviceApp>): String = buildString {
    fun esc(value: String) = value.replace("\\", "\\\\").replace("\"", "\\\"")
    appendLine("[")
    apps.forEachIndexed { index, app ->
        append(
            "  {\"app\": \"${esc(app.label)}\", \"package\": \"${esc(app.packageName)}\", " +
                "\"versionName\": \"${esc(app.versionName ?: "")}\", \"versionCode\": ${app.versionCode}, " +
                "\"system\": ${app.isSystemApp}, \"targetSdk\": ${app.targetSdk}, \"minSdk\": ${app.minSdk}, " +
                "\"debuggable\": ${app.debuggable}, \"splits\": ${app.splitCount}, " +
                "\"apkSizeBytes\": ${app.apkSizeBytes}, \"installer\": \"${esc(app.installerPackage ?: "")}\"}"
        )
        appendLine(if (index < apps.lastIndex) "," else "")
    }
    appendLine("]")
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
    private val sort = MutableStateFlow(InstalledAppSort.NAME)
    private val filter = MutableStateFlow(InstalledAppFilter.ALL)

    private val trackedPackages: StateFlow<Set<String>> = trackedAppDao.observeAll()
        .let { flow ->
            combine(flow, MutableStateFlow(Unit)) { list, _ ->
                list.mapNotNull { it.packageName?.takeIf(String::isNotBlank) }.toSet()
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val uiState: StateFlow<InstalledAppsUiState> = combine(
        combine(loading, query, showSystem, allApps, trackedPackages) { isLoading, currentQuery, includeSystem, apps, tracked ->
            InstalledAppsUiState(isLoading, currentQuery, includeSystem, apps, tracked)
        },
        sort,
        filter
    ) { base, currentSort, currentFilter ->
        val visible = sortInstalledApps(
            filterInstalledApps(base.allApps, base.query, base.showSystem, currentFilter),
            currentSort
        )
        base.copy(sort = currentSort, filter = currentFilter, visibleApps = visible)
    }.flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InstalledAppsUiState())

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

    fun setSort(value: InstalledAppSort) {
        sort.value = value
    }

    fun setFilter(value: InstalledAppFilter) {
        filter.value = value
        if (value == InstalledAppFilter.SYSTEM) showSystem.value = true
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
                val splitDirs = appInfo?.splitSourceDirs?.toList().orEmpty()
                val apkSize = listOfNotNull(appInfo?.sourceDir).plus(splitDirs)
                    .sumOf { path -> runCatching { File(path).length() }.getOrDefault(0L) }
                val installer = runCatching {
                    if (Build.VERSION.SDK_INT >= 30) {
                        pm.getInstallSourceInfo(pkg).installingPackageName
                    } else {
                        @Suppress("DEPRECATION") pm.getInstallerPackageName(pkg)
                    }
                }.getOrNull()
                InstalledDeviceApp(
                    label = label,
                    packageName = pkg,
                    versionName = info?.versionName,
                    versionCode = versionCode,
                    isSystemApp = isSystem,
                    targetSdk = appInfo?.targetSdkVersion ?: 0,
                    minSdk = if (Build.VERSION.SDK_INT >= 24) appInfo?.minSdkVersion ?: 0 else 0,
                    debuggable = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
                    splitCount = splitDirs.size,
                    apkSizeBytes = apkSize,
                    firstInstallTime = info?.firstInstallTime ?: 0L,
                    lastUpdateTime = info?.lastUpdateTime ?: 0L,
                    installerPackage = installer
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }.getOrDefault(emptyList())
}
