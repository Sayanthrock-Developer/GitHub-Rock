package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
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
    val installerPackage: String? = null,
    val hasLauncher: Boolean = true
)

/** Real update state for an installed app linked to a GitHub release source. */
data class InstalledAppUpdateInfo(
    val repository: String,
    val latestVersionName: String?,
    val updateAvailable: Boolean,
    val lastCheckedAt: Long? = null
)

enum class InstalledAppSort { NAME, PACKAGE, LAST_UPDATED, TARGET_SDK, APK_SIZE }
enum class InstalledAppFilter { ALL, UPDATES, LINKED, USER, SYSTEM, DEBUGGABLE, SPLITS }

data class InstalledAppsUiState(
    val loading: Boolean = true,
    val query: String = "",
    val showSystem: Boolean = false,
    val allApps: List<InstalledDeviceApp> = emptyList(),
    val trackedPackages: Set<String> = emptySet(),
    val updatesByPackage: Map<String, InstalledAppUpdateInfo> = emptyMap(),
    val checkingUpdates: Boolean = false,
    val message: String? = null,
    val sort: InstalledAppSort = InstalledAppSort.NAME,
    val filter: InstalledAppFilter = InstalledAppFilter.ALL,
    val visibleApps: List<InstalledDeviceApp> = emptyList()
)

internal fun filterInstalledApps(
    apps: List<InstalledDeviceApp>,
    query: String,
    showSystem: Boolean,
    filter: InstalledAppFilter = InstalledAppFilter.ALL,
    updatesByPackage: Map<String, InstalledAppUpdateInfo> = emptyMap()
): List<InstalledDeviceApp> {
    val normalized = query.trim()
    return apps.filter { app ->
        val typeMatches = when (filter) {
            InstalledAppFilter.ALL -> showSystem || !app.isSystemApp
            InstalledAppFilter.USER -> !app.isSystemApp
            InstalledAppFilter.SYSTEM -> app.isSystemApp
            InstalledAppFilter.DEBUGGABLE -> app.debuggable && (showSystem || !app.isSystemApp)
            InstalledAppFilter.SPLITS -> app.splitCount > 0 && (showSystem || !app.isSystemApp)
            InstalledAppFilter.UPDATES -> updatesByPackage[app.packageName]?.updateAvailable == true
            InstalledAppFilter.LINKED -> app.packageName in updatesByPackage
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
    private val trackedAppDao: TrackedAppDao,
    private val updateRepository: GitHubAppUpdateRepository
) : ViewModel() {
    private val loading = MutableStateFlow(true)
    private val query = MutableStateFlow("")
    private val showSystem = MutableStateFlow(false)
    private val allApps = MutableStateFlow<List<InstalledDeviceApp>>(emptyList())
    private val sort = MutableStateFlow(InstalledAppSort.NAME)
    private val filter = MutableStateFlow(InstalledAppFilter.ALL)

    private val checkingUpdates = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    private val trackedApps: StateFlow<List<TrackedAppEntity>> = trackedAppDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val updatesByPackage: StateFlow<Map<String, InstalledAppUpdateInfo>> =
        combine(trackedApps, MutableStateFlow(Unit)) { list, _ ->
            list.filter { !it.packageName.isNullOrBlank() }
                .groupBy { it.packageName.orEmpty() }
                .mapValues { (_, apps) ->
                    // Prefer a row with a real pending update when a package
                    // was linked more than once.
                    val app = apps.firstOrNull(::hasPendingAppUpdate) ?: apps.first()
                    InstalledAppUpdateInfo(
                        repository = "${app.owner}/${app.repository}",
                        latestVersionName = app.latestVersionName,
                        updateAvailable = hasPendingAppUpdate(app),
                        lastCheckedAt = app.lastCheckedAt
                    )
                }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())

    val uiState: StateFlow<InstalledAppsUiState> = combine(
        combine(loading, query, showSystem, allApps, updatesByPackage) { isLoading, currentQuery, includeSystem, apps, updates ->
            InstalledAppsUiState(
                loading = isLoading,
                query = currentQuery,
                showSystem = includeSystem,
                allApps = apps,
                trackedPackages = updates.keys,
                updatesByPackage = updates
            )
        },
        sort,
        filter
    ) { base, currentSort, currentFilter ->
        val visible = sortInstalledApps(
            filterInstalledApps(base.allApps, base.query, base.showSystem, currentFilter, base.updatesByPackage),
            currentSort
        )
        base.copy(sort = currentSort, filter = currentFilter, visibleApps = visible)
    }.let { flow ->
        combine(flow, checkingUpdates, message) { state, checking, currentMessage ->
            state.copy(checkingUpdates = checking, message = currentMessage)
        }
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
            allApps.value = withContext(Dispatchers.IO) { loadInstalledApps() }
            loading.value = false
        }
    }

    /**
     * Real update check for every linked app that is installed on this
     * phone, using the same GitHub release checker as App updates.
     * Unlinked apps are never guessed: link a source first.
     */
    fun checkUpdates() {
        if (checkingUpdates.value) return
        checkingUpdates.value = true
        message.value = null
        viewModelScope.launch {
            try {
                val installed = withContext(Dispatchers.IO) { loadInstalledApps() }
                allApps.value = installed
                val installedPackages = installed.mapTo(mutableSetOf()) { it.packageName }
                val linked = trackedApps.value.filter {
                    it.enabled && it.packageName in installedPackages
                }
                if (linked.isEmpty()) {
                    message.value = "No linked apps yet. Tap Link updates on an app, " +
                        "choose its GitHub source, then check again."
                    return@launch
                }
                // Sync the phone's real installed versions first, so an app
                // updated outside GitHub Rock is not offered again.
                val installedByPackage = installed.associateBy { it.packageName }
                linked.forEach { app ->
                    val deviceApp = installedByPackage[app.packageName] ?: return@forEach
                    if (app.installedVersionName != deviceApp.versionName ||
                        app.installedVersionCode != deviceApp.versionCode
                    ) {
                        trackedAppDao.updateInstalledVersion(
                            app.id, deviceApp.packageName, deviceApp.versionName, deviceApp.versionCode
                        )
                    }
                }
                val results = updateRepository.checkForUpdates(linked.map { it.id })
                val failures = results.count { it.isFailure }
                // Re-scan so versions shown are the phone's real versions.
                allApps.value = withContext(Dispatchers.IO) { loadInstalledApps() }
                val pending = results.count { it.getOrNull()?.updateAvailable == true }
                message.value = when {
                    pending > 0 -> "$pending update${if (pending == 1) "" else "s"} available. " +
                        "Tap Update on an app to download and install it." +
                        if (failures > 0) " $failures app(s) could not be checked." else ""
                    failures > 0 -> "Could not check $failures app(s). Check your connection and try again."
                    else -> "All linked apps are up to date."
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                message.value = error.message ?: "Update check failed. Try again."
            } finally {
                checkingUpdates.value = false
            }
        }
    }

    fun dismissMessage() {
        message.value = null
    }

    @Suppress("DEPRECATION")
    private fun loadInstalledApps(): List<InstalledDeviceApp> = runCatching {
        val pm = context.packageManager
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launcherPackages = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
        // QUERY_ALL_PACKAGES is declared, so scan every installed package
        // (system and non-launcher apps included), not only launcher apps.
        // MATCH_ALL is not a valid PackageInfo flag (lint WrongConstant);
        // include disabled packages explicitly instead.
        val packageFlags = PackageManager.MATCH_DISABLED_COMPONENTS or
            PackageManager.MATCH_DISABLED_UNTIL_USED_COMPONENTS
        val packages = if (Build.VERSION.SDK_INT >= 33) {
            pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(packageFlags.toLong()))
        } else {
            @Suppress("DEPRECATION") pm.getInstalledPackages(packageFlags)
        }
        packages
            .mapNotNull { info ->
                val pkg = info.packageName ?: return@mapNotNull null
                val appInfo = info.applicationInfo
                val isSystem = appInfo != null &&
                    ((appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                        (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
                val label = appInfo?.let { pm.getApplicationLabel(it).toString() }
                    ?.takeIf(String::isNotBlank) ?: pkg
                val versionCode = info.longVersionCode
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
                    versionName = info.versionName,
                    versionCode = versionCode,
                    isSystemApp = isSystem,
                    targetSdk = appInfo?.targetSdkVersion ?: 0,
                    minSdk = if (Build.VERSION.SDK_INT >= 24) appInfo?.minSdkVersion ?: 0 else 0,
                    debuggable = appInfo != null && (appInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0,
                    splitCount = splitDirs.size,
                    apkSizeBytes = apkSize,
                    firstInstallTime = info.firstInstallTime,
                    lastUpdateTime = info.lastUpdateTime,
                    installerPackage = installer,
                    hasLauncher = pkg in launcherPackages
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.ROOT) }
    }.getOrDefault(emptyList())
}
