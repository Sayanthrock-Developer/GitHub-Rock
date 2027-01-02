package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.local.state
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.core.security.InstallGate
import com.sayanthrock.githubrock.data.repository.DownloadEnqueueResult
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.data.repository.ProfileLibraryRepository
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import com.sayanthrock.githubrock.updates.ApkBadge
import com.sayanthrock.githubrock.updates.StarredPicker
import com.sayanthrock.githubrock.updates.StarredPickerItem
import com.sayanthrock.githubrock.feature.installer.InstallOutcome
import com.sayanthrock.githubrock.feature.installer.InstallRequest
import com.sayanthrock.githubrock.feature.installer.InstallerService
import com.sayanthrock.githubrock.updates.OlderVersionOption
import com.sayanthrock.githubrock.updates.OlderVersions
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import retrofit2.HttpException
import org.json.JSONObject

@HiltViewModel
class TrackedAppsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TrackedAppDao,
    private val updates: GitHubAppUpdateRepository,
    private val downloads: DownloadRepository,
    private val installer: InstallerService,
    private val api: GitHubRestApi,
    private val preferences: AppPreferences,
    private val profileLibrary: ProfileLibraryRepository
) : ViewModel() {
    /** Persisted update-health option: hide apps not installed on this phone. */
    val hideNonInstalledApps: StateFlow<Boolean> =
        preferences.hideNonInstalledApps.catch { error -> if (error is CancellationException) throw error; emit(false) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    fun setHideNonInstalledApps(hide: Boolean) {
        viewModelScope.launch { preferences.setHideNonInstalledApps(hide) }
    }

    fun setChecksEnabled(app: TrackedAppEntity, enabled: Boolean) {
        viewModelScope.launch {
            dao.setEnabled(app.id, enabled)
            _message.value = if (enabled) {
                "Update checks resumed for ${app.repository}."
            } else {
                "Update checks paused for ${app.repository}. Manual check still works."
            }
        }
    }

    val apps: StateFlow<List<TrackedAppEntity>> =
        dao.observeAll().catch { error -> if (error is CancellationException) throw error; emit(emptyList()) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busyIds = MutableStateFlow<Set<Long>>(emptySet())
    val busyIds = _busyIds.asStateFlow()

    /** Real download rows, so App updates and Downloads show the same progress. */
    val downloadRows: StateFlow<List<DownloadEntity>> = downloads.observeAll()
        .catch { error -> if (error is CancellationException) throw error; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    data class UpdateSession(
        val total: Int = 0,
        val currentIndex: Int = 0,
        val currentAppId: Long? = null,
        val currentName: String? = null,
        val checking: Boolean = false,
        val running: Boolean = false
    )
    private val _updateSession = MutableStateFlow(UpdateSession())
    val updateSession = _updateSession.asStateFlow()
    private var updateAllJob: Job? = null

    /** Real installed version from PackageManager, or null when not installed. */
    @Suppress("DEPRECATION")
    private fun installedInfo(packageName: String): Pair<String?, Long?>? = runCatching {
        @Suppress("DEPRECATION")
        val info = context.packageManager.getPackageInfo(packageName, 0)
        val code = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode
            else info.versionCode.toLong()
        info.versionName to code
    }.getOrNull()

    /**
     * Re-read every linked app's installed version from the phone. Without
     * this, an app updated outside GitHub Rock (or just installed from
     * Downloads) keeps showing a stale "update available" state.
     */
    suspend fun refreshInstalledVersions() {
        withContext(Dispatchers.IO) {
            val all = dao.observeAll().first()
            // Sources added from starred/scan have no package linked, so an
            // actually-installed app showed "not installed" forever and its
            // updates never appeared. Link it when exactly one launcher app's
            // label matches the repository name (normalised); ambiguous or
            // unmatched sources stay unlinked rather than guessing wrong.
            if (all.any { it.packageName.isNullOrBlank() }) {
                val launcher = runCatching {
                    val intent = android.content.Intent(android.content.Intent.ACTION_MAIN)
                        .addCategory(android.content.Intent.CATEGORY_LAUNCHER)
                    @Suppress("DEPRECATION")
                    context.packageManager.queryIntentActivities(
                        intent, android.content.pm.PackageManager.MATCH_ALL
                    ).mapNotNull { resolve ->
                        val pkg = resolve.activityInfo?.packageName ?: return@mapNotNull null
                        val label = resolve.loadLabel(context.packageManager)?.toString()
                            ?: return@mapNotNull null
                        normalizeAppName(label) to pkg
                    }.groupBy({ it.first }, { it.second })
                        .mapValues { it.value.distinct() }
                }.getOrDefault(emptyMap())
                all.filter { it.packageName.isNullOrBlank() }.forEach { app ->
                    val candidates = launcher[normalizeAppName(app.repository)].orEmpty()
                    if (candidates.size == 1) {
                        val info = installedInfo(candidates.single())
                        if (info != null) {
                            updates.setInstalledVersion(app.id, candidates.single(), info.first, info.second)
                        }
                    }
                }
            }
            dao.observeAll().first().forEach { app ->
                val pkg = app.packageName?.takeIf(String::isNotBlank) ?: return@forEach
                // Only overwrite when PackageManager actually found the app:
                // writing nulls for a not-installed / not-visible package
                // erases the known version and updates then never show.
                val info = installedInfo(pkg) ?: return@forEach
                if (app.installedVersionName != info.first || app.installedVersionCode != info.second) {
                    updates.setInstalledVersion(app.id, pkg, info.first, info.second)
                }
            }
        }
    }

    fun refreshInstalled() {
        viewModelScope.launch { runCatching { refreshInstalledVersions() } }
    }

    fun addRepository(url: String, packageName: String, installedVersion: String) {
        viewModelScope.launch {
            runCatching {
                val app = updates.addRepository(url)
                if (packageName.isNotBlank()) {
                    val pkg = packageName.trim()
                    val info = withContext(Dispatchers.IO) { installedInfo(pkg) }
                    updates.setInstalledVersion(
                        app.id, pkg,
                        info?.first ?: installedVersion.trim().ifBlank { null },
                        info?.second
                    )
                }
                updates.checkForUpdate(app.id)
            }.onSuccess { _message.value = "App source added and checked." }
                .onFailure { _message.value = it.message ?: "Could not add this app source." }
        }
    }

    /**
     * Track another app from the same repository as [app], picked out by
     * its APK file filter, then check it for updates right away.
     */
    fun addAnotherApp(app: TrackedAppEntity, assetPattern: String) {
        viewModelScope.launch {
            runCatching {
                val added = updates.addAnotherAppFromRepository(app, assetPattern)
                updates.checkForUpdate(added.id)
                added
            }.onSuccess {
                _message.value = "App from ${app.repository} is tracked and checked."
            }.onFailure { _message.value = it.message ?: "Could not add another app from this repository." }
        }
    }

    fun check(app: TrackedAppEntity) {
        viewModelScope.launch {
            _busyIds.value = _busyIds.value + app.id
            try {
                runCatching { refreshInstalledVersions(); updates.checkForUpdate(app.id) }
                    .onSuccess { _message.value = "Checked ${app.owner}/${app.repository}." }
                    .onFailure { _message.value = it.message ?: "Update check failed." }
            } finally {
                _busyIds.value = _busyIds.value - app.id
            }
        }
    }

    private var checkAllInFlight = false
    private var updateAllInFlight = false

    fun checkAll() {
        if (checkAllInFlight || updateAllInFlight) return
        checkAllInFlight = true
        viewModelScope.launch {
            try { checkAllLocked() } finally { checkAllInFlight = false }
        }
    }

    private suspend fun checkAllLocked() {
        run {
            _updateSession.value = _updateSession.value.copy(checking = true)
            var ids = emptyList<Long>()
            try {
                refreshInstalledVersions()
                // Installed/linked apps first: they are the ones that can
                // actually have updates, and rate-limit budget should serve
                // them before not-installed catalogue entries.
                val current = dao.observeAll().first().filter { it.enabled }
                    .sortedByDescending { !it.installedVersionName.isNullOrBlank() }
                if (current.isEmpty()) {
                    _message.value = "No linked apps yet. Tap Add installed app, choose an app, " +
                        "then add its GitHub, GitLab, Codeberg, Forgejo or Gitea repository URL."
                    return@run
                }
                ids = current.map { it.id }
                _busyIds.value = _busyIds.value + ids
                val results = updates.checkForUpdates(ids)
                // "No stable release" is a property of the repo, not a check
                // failure; counting it as failed made check-all look broken.
                val noRelease = results.count { r ->
                    r.exceptionOrNull()?.message?.let { m ->
                        m.startsWith("No stable release") || m.startsWith("No release found") ||
                            m.contains("draft or prerelease")
                    } == true
                }
                val failures = results.count { it.isFailure } - noRelease
                val refreshed = dao.observeAll().first()
                val updateCount = refreshed.count(::hasPendingAppUpdate)
                _message.value = when {
                    failures > 0 -> "Checked ${current.size} apps ($failures failed" +
                        (if (noRelease > 0) ", $noRelease without a stable release" else "") + "). " +
                        "$updateCount update${if (updateCount == 1) "" else "s"} available."
                    updateCount > 0 -> "$updateCount update${if (updateCount == 1) "" else "s"} available. " +
                        "Tap Update on an app, or Update all."
                    else -> "All ${current.size} linked apps are up to date."
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _message.value = error.message ?: "Update check failed. Check your connection and try again."
            } finally {
                _updateSession.value = _updateSession.value.copy(checking = false)
                if (ids.isNotEmpty()) _busyIds.value = _busyIds.value - ids.toSet()
            }
        }
    }

    /**
     * Starred picker: choose which starred repositories become tracked
     * apps. Replaces the old blind "add the first 100 starred" action,
     * which tracked libraries and tools the user never asked for and
     * silently stopped at page one. The full starred list is loaded page
     * by page through [ProfileLibraryRepository]; APK badges are proven
     * by real latest-release lookups in bounded batches (see
     * [StarredPicker]) so a long star list cannot burn the rate limit.
     */
    data class StarredPickerState(
        val loading: Boolean = true,
        val items: List<StarredPickerItem> = emptyList(),
        val selectedIds: Set<Long> = emptySet(),
        val checkingBadges: Boolean = false,
        val adding: Boolean = false,
        val error: String? = null,
        val notice: String? = null
    ) {
        val unknownBadgeCount: Int
            get() = items.count { it.badge == ApkBadge.UNKNOWN || it.badge == ApkBadge.FAILED }
    }

    private val _starredPicker = MutableStateFlow<StarredPickerState?>(null)
    val starredPicker = _starredPicker.asStateFlow()

    /** Badges already proven this session; reopening must not re-spend API calls. */
    private var starredCache: List<StarredPickerItem>? = null

    fun openStarredPicker() {
        if (_starredPicker.value != null) return
        val cached = starredCache
        if (cached != null) {
            _starredPicker.value = StarredPickerState(loading = false, items = cached)
            viewModelScope.launch { refreshStarredTrackedFlags() }
            return
        }
        loadStarredPicker()
    }

    fun reloadStarredPicker() {
        if (_starredPicker.value?.loading == true || _starredPicker.value?.adding == true) return
        loadStarredPicker()
    }

    private fun loadStarredPicker() {
        _starredPicker.value = StarredPickerState(loading = true)
        viewModelScope.launch {
            try {
                val starred = profileLibrary.starredRepositories()
                val items = StarredPicker.items(starred, trackedBadgeHints())
                starredCache = items
                _starredPicker.value = StarredPickerState(loading = false, items = items)
                // Prove the first batch of badges straight away so the
                // APK filter is useful; further batches are on demand.
                checkStarredBadges(emptyList())
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _starredPicker.value = StarredPickerState(
                    loading = false,
                    error = starredErrorMessage(error)
                )
            }
        }
    }

    fun dismissStarredPicker() {
        if (_starredPicker.value?.adding == true) return
        starredCache = _starredPicker.value?.items?.takeIf { it.isNotEmpty() } ?: starredCache
        _starredPicker.value = null
    }

    fun toggleStarredSelection(item: StarredPickerItem) {
        val state = _starredPicker.value ?: return
        if (state.adding) return
        _starredPicker.value = state.copy(
            selectedIds = StarredPicker.toggle(state.selectedIds, item)
        )
    }

    fun selectVisibleStarred(visible: List<StarredPickerItem>) {
        val state = _starredPicker.value ?: return
        if (state.adding) return
        _starredPicker.value = state.copy(
            selectedIds = StarredPicker.selectVisible(state.selectedIds, visible)
        )
    }

    fun clearStarredSelection() {
        val state = _starredPicker.value ?: return
        if (state.adding) return
        _starredPicker.value = state.copy(selectedIds = emptySet())
    }

    /**
     * Prove APK badges for the next bounded batch, rows the user is
     * looking at (search/filter result) first. A 404 means the repository
     * has no latest stable release; 403/429 stops the batch honestly
     * instead of hammering a rate-limited account.
     */
    fun checkStarredBadges(visibleIds: List<Long>) {
        val state = _starredPicker.value ?: return
        if (state.loading || state.checkingBadges || state.adding) return
        val batch = StarredPicker.nextBadgeChecks(state.items, visibleIds)
        if (batch.isEmpty()) return
        _starredPicker.value = state.copy(checkingBadges = true, notice = null)
        viewModelScope.launch {
            var rateLimited = false
            try {
                val results = coroutineScope {
                    val permits = Semaphore(StarredPicker.BADGE_CONCURRENCY)
                    batch.map { item ->
                        async(Dispatchers.IO) {
                            permits.withPermit {
                                val owner = item.repository.owner.login
                                val name = item.repository.name
                                try {
                                    val release = api.latestRelease(owner, name)
                                    item.repository.id to item.copy(
                                        badge = StarredPicker.badgeFor(release),
                                        latestTag = release.tagName.ifBlank { release.name }
                                    )
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (error: HttpException) {
                                    when (error.code()) {
                                        404 -> item.repository.id to item.copy(badge = ApkBadge.NO_RELEASE)
                                        403, 429 -> {
                                            rateLimited = true
                                            item.repository.id to item.copy(badge = ApkBadge.FAILED)
                                        }
                                        else -> item.repository.id to item.copy(badge = ApkBadge.FAILED)
                                    }
                                } catch (error: Exception) {
                                    item.repository.id to item.copy(badge = ApkBadge.FAILED)
                                }
                            }
                        }
                    }.awaitAll().toMap()
                }
                val current = _starredPicker.value
                if (current == null) {
                    // Picker was closed mid-check: keep the proven badges
                    // in the session cache instead of re-spending API calls.
                    starredCache = starredCache?.map { results[it.repository.id] ?: it }
                    return@launch
                }
                val updated = current.items.map { results[it.repository.id] ?: it }
                starredCache = updated
                _starredPicker.value = current.copy(
                    items = updated,
                    checkingBadges = false,
                    notice = if (rateLimited) {
                        "GitHub rate limit reached, so some APK badges could not be checked. " +
                            "Wait a while, then tap Check more."
                    } else {
                        null
                    }
                )
            } catch (cancelled: CancellationException) {
                _starredPicker.value = _starredPicker.value?.copy(checkingBadges = false)
                throw cancelled
            }
        }
    }

    /** Track every selected starred repository, then check each for updates. */
    fun addSelectedStarred() {
        val state = _starredPicker.value ?: return
        if (state.adding || state.selectedIds.isEmpty()) return
        val chosen = state.items.filter {
            it.repository.id in state.selectedIds && !it.alreadyTracked
        }
        if (chosen.isEmpty()) return
        _starredPicker.value = state.copy(adding = true, error = null, notice = null)
        viewModelScope.launch {
            var added = 0
            var withApk = 0
            var withoutRelease = 0
            var failed = 0
            val addedIds = mutableSetOf<Long>()
            chosen.forEach { item ->
                try {
                    val url = item.repository.htmlUrl.ifBlank {
                        "https://github.com/${item.fullName}"
                    }
                    val app = updates.addRepository(url)
                    added++
                    addedIds += item.repository.id
                    runCatching { updates.checkForUpdate(app.id) }
                        .onSuccess { withApk++ }
                        .onFailure { withoutRelease++ }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    failed++
                }
            }
            val current = _starredPicker.value ?: return@launch
            val updated = current.items.map { item ->
                if (item.repository.id in addedIds) {
                    item.copy(alreadyTracked = true)
                } else {
                    item
                }
            }
            starredCache = updated
            val summary = buildString {
                append("Added $added starred app${if (added == 1) "" else "s"} to App updates")
                if (withApk > 0) append("; $withApk checked with a release")
                if (withoutRelease > 0) append("; $withoutRelease could not be checked yet (no release, or a network/rate-limit error)")
                if (failed > 0) append("; $failed could not be added")
                append(".")
            }
            _starredPicker.value = current.copy(
                items = updated,
                selectedIds = current.selectedIds - addedIds,
                adding = false,
                notice = summary
            )
            _message.value = summary
            refreshStarredTrackedFlags()
        }
    }

    private suspend fun trackedBadgeHints(): Map<String, StarredPicker.TrackedBadgeHint> =
        dao.observeAll().first().associate { app ->
            StarredPicker.key(app.owner, app.repository) to StarredPicker.TrackedBadgeHint(
                hasApk = !app.latestApkUrl.isNullOrBlank(),
                checked = app.lastCheckedAt != null,
                latestTag = app.latestVersionName
            )
        }

    /** Re-mark tracked rows (and their proven badges) from the database. */
    private suspend fun refreshStarredTrackedFlags() {
        val hints = runCatching { trackedBadgeHints() }.getOrNull() ?: return
        val current = _starredPicker.value ?: return
        val updated = current.items.map { item ->
            val hint = hints[StarredPicker.key(item.fullName)]
            when {
                hint == null -> item.copy(alreadyTracked = false)
                item.badge == ApkBadge.UNKNOWN || item.badge == ApkBadge.FAILED -> item.copy(
                    alreadyTracked = true,
                    badge = when {
                        hint.hasApk -> ApkBadge.HAS_APK
                        hint.checked -> ApkBadge.NO_APK
                        else -> item.badge
                    },
                    latestTag = item.latestTag ?: hint.latestTag
                )
                else -> item.copy(alreadyTracked = true)
            }
        }
        starredCache = updated
        _starredPicker.value = current.copy(
            items = updated,
            selectedIds = current.selectedIds -
                updated.filter { it.alreadyTracked }.map { it.repository.id }.toSet()
        )
    }

    private fun starredErrorMessage(error: Exception): String = when {
        error is HttpException && error.code() == 401 ->
            "Sign in to GitHub first, then open Add from starred again."
        error is HttpException && (error.code() == 403 || error.code() == 429) ->
            "GitHub rate limit reached. Wait a while, then try again."
        else -> error.message
            ?: "Could not load starred repositories. Sign in to GitHub and try again."
    }

    fun scanGitHubApps() {
        viewModelScope.launch {
            runCatching {
                val results = withContext(Dispatchers.IO) {
                    api.searchRepositories(query = "topic:android apk in:readme", perPage = 30)
                }
                var checked = 0
                results.items.forEach { repository ->
                    if (repository.htmlUrl.isNotBlank()) {
                        val app = updates.addRepository(repository.htmlUrl)
                        runCatching { updates.checkForUpdate(app.id) }
                        checked++
                    }
                }
                checked
            }.onSuccess { _message.value = "Scanned and checked $it Android repositories. Review the library and remove unrelated sources." }
                .onFailure { _message.value = it.message ?: "GitHub app scan failed." }
        }
    }

    fun exportLibrary(): String {
        val array = JSONArray()
        apps.value.forEach { app ->
            array.put(JSONObject().apply {
                put("sourceUrl", app.sourceUrl)
                put("packageName", app.packageName ?: JSONObject.NULL)
                put("installedVersionName", app.installedVersionName ?: JSONObject.NULL)
            })
        }
        return JSONObject().put("format", "github-rock-app-library").put("version", 1).put("apps", array).toString(2)
    }

    fun exportObtainiumLibrary(): String {
        val exportedApps = JSONArray()
        apps.value.forEach { app ->
            exportedApps.put(JSONObject().apply {
                put("id", app.packageName ?: "${app.owner}_${app.repository}")
                put("url", app.sourceUrl)
                put("author", app.owner)
                put("name", app.repository)
            })
        }
        return JSONObject().apply {
            put("schemaVersion", 1)
            put("exportedAt", java.time.Instant.now().toString())
            put("appVersion", "GitHub Rock")
            put("apps", exportedApps)
            put("settings", JSONObject.NULL)
        }.toString(2)
    }

    fun importLibrary(json: String) {
        viewModelScope.launch {
            runCatching {
                val root = JSONObject(json)
                val isGitHubRock = root.optString("format") == "github-rock-app-library"
                require(isGitHubRock || root.has("apps")) { "This is not a supported GitHub Rock or Obtainium export." }
                val entries = root.optJSONArray("apps") ?: JSONArray()
                var imported = 0
                var skipped = 0
                for (index in 0 until entries.length()) {
                    val item = entries.optJSONObject(index) ?: continue
                    val url = (if (isGitHubRock) item.optString("sourceUrl") else item.optString("url"))
                        .takeIf(String::isNotBlank) ?: continue
                    val importedId = item.optString("id")
                    val pkg = (if (isGitHubRock) item.optString("packageName") else importedId)
                        .takeIf { it.isNotBlank() && it != "null" && it.contains('.') }
                    // Skip backup entries for apps that are not installed on this phone,
                    // instead of showing them as installed.
                    if (pkg != null && runCatching { context.packageManager.getPackageInfo(pkg, 0) }.isFailure) {
                        skipped++
                        continue
                    }
                    val app = updates.addRepository(url)
                    val version = item.optString("installedVersionName")
                        .takeIf { it.isNotBlank() && it != "null" }
                    if (pkg != null) updates.setInstalledVersion(app.id, pkg, version)
                    imported++
                }
                imported to skipped
            }.onSuccess { (imported, skipped) ->
                _message.value = if (skipped > 0) {
                    "Imported $imported app sources. Skipped $skipped apps that are not installed on this phone."
                } else {
                    "Imported $imported app sources."
                }
            }
                .onFailure { _message.value = it.message ?: "Could not import this library file." }
        }
    }

    fun download(app: TrackedAppEntity) {
        if (app.latestApkUrl == null) {
            _message.value = "This release has no APK asset."
            return
        }
        viewModelScope.launch {
            // NonCancellable: leaving this screen must not cancel the queueing.
            runCatching {
                withContext(NonCancellable) { enqueueUpdateDownload(app) }
            }.onSuccess { result ->
                when (result) {
                    DownloadEnqueueResult.Queued -> {
                        _message.value = "Downloading ${app.repository} ${app.latestVersionName ?: ""}. " +
                            "When it finishes, open Downloads and tap Install to install the new version."
                    }
                    DownloadEnqueueResult.AlreadyActive -> {
                        _message.value = "${app.repository} is already downloading. Open Downloads to follow progress."
                    }
                    is DownloadEnqueueResult.AlreadyDownloaded -> {
                        val existing = result.download
                        val blocked = InstallGate.blockReason(existing)
                        val file = existing.localPath?.let(::File)?.takeIf(File::isFile)
                        when {
                            blocked != null -> _message.value = blocked
                            file == null -> _message.value = "The downloaded APK file is missing. Open Downloads and download it again."
                            else -> {
                                when (val outcome = installer.install(
                                    InstallRequest(file, existing.packageName ?: app.packageName, userConfirmed = true)
                                )) {
                                    is InstallOutcome.Started ->
                                        _message.value = "Opening installer for ${app.repository} ${app.latestVersionName ?: ""}."
                                    is InstallOutcome.FellBackToStandard -> _message.value = outcome.reason
                                    is InstallOutcome.NeedsAuthorization -> _message.value = outcome.message
                                    is InstallOutcome.Failed -> _message.value = outcome.message
                                }
                            }
                        }
                    }
                    DownloadEnqueueResult.InvalidUrl -> {
                        _message.value = "This release has no valid APK download URL."
                    }
                    is DownloadEnqueueResult.NotEnoughStorage -> {
                        _message.value = "Not enough storage for ${app.repository}. " +
                            "Free up space and tap Update again."
                    }
                }
            }
                .onFailure { _message.value = it.message ?: "Could not queue this APK." }
        }
    }

    /**
     * Silently checks linked apps from the Downloads hub without surfacing
     * transient network errors; results feed the in-Downloads update popup.
     */
    private var silentCheckInFlight = false

    fun checkUpdatesSilently() {
        // Guard + throttle: opening Downloads, the badge check and returning
        // to the tab could otherwise run several full check rounds back to
        // back and burn the shared GitHub rate limit.
        if (silentCheckInFlight) return
        silentCheckInFlight = true
        viewModelScope.launch {
            try {
                runCatching { refreshInstalledVersions() }
                val now = System.currentTimeMillis()
                val current = runCatching {
                    dao.observeAll().first().filter {
                        it.enabled && !it.permanentlyIgnored &&
                            now - (it.lastCheckedAt ?: 0L) > SILENT_CHECK_INTERVAL_MS
                    }
                }.getOrDefault(emptyList())
                if (current.isNotEmpty()) {
                    runCatching { updates.checkForUpdates(current.map { it.id }) }
                }
            } finally {
                silentCheckInFlight = false
            }
        }
    }

    /**
     * Screenshot flow, for real: check all, then update one app at a time.
     * The next app is queued only after the current download reaches a
     * terminal state, so "Updating 1 of 2" and its percentage are the real
     * download state (the same rows shown on the Downloads page).
     * Installing still needs the user's tap / Android confirmation.
     */
    fun updateAll() {
        if (updateAllInFlight || checkAllInFlight || updateAllJob?.isActive == true) return
        updateAllInFlight = true
        updateAllJob = viewModelScope.launch {
            var queued = 0; var alreadyReady = 0; var failures = 0; var queueFailures = 0
            try {
                _updateSession.value = UpdateSession(checking = true, running = true)
                refreshInstalledVersions()
                val toCheck = dao.observeAll().first().filter { it.enabled && !it.permanentlyIgnored }
                if (toCheck.isNotEmpty()) {
                    val ids = toCheck.map { it.id }
                    _busyIds.value = _busyIds.value + ids
                    try { failures = updates.checkForUpdates(ids).count { it.isFailure } }
                    finally { _busyIds.value = _busyIds.value - ids.toSet() }
                }
                val pending = dao.observeAll().first().filter(::hasPendingAppUpdate)
                _updateSession.value = UpdateSession(total = pending.size, checking = false, running = pending.isNotEmpty())
                pending.forEachIndexed { index, app ->
                    _updateSession.value = UpdateSession(
                        total = pending.size, currentIndex = index + 1,
                        currentAppId = app.id, currentName = app.repository, running = true
                    )
                    val result = runCatching { enqueueUpdateDownload(app) }.getOrElse { queueFailures++; null }
                    when (result) {
                        DownloadEnqueueResult.Queued, DownloadEnqueueResult.AlreadyActive -> {
                            queued++
                            // Wait for this one download before queueing the next.
                            downloads.observeAll().firstOrNull { rows ->
                                val row = rows.firstOrNull { matchesApp(it, app) } ?: return@firstOrNull false
                                row.state in setOf(
                                    DownloadState.COMPLETED, DownloadState.INSTALLABLE,
                                    DownloadState.FAILED, DownloadState.CANCELLED, DownloadState.PAUSED
                                )
                            }
                        }
                        is DownloadEnqueueResult.AlreadyDownloaded -> alreadyReady++
                        DownloadEnqueueResult.InvalidUrl -> queueFailures++
                        is DownloadEnqueueResult.NotEnoughStorage -> queueFailures++
                        null -> Unit
                    }
                }
                _message.value = when {
                    queued > 0 || alreadyReady > 0 ->
                        "Update downloads finished for ${queued + alreadyReady} app(s). " +
                        "Tap Install on each finished download to install it." +
                        if (failures > 0) " $failures app(s) could not be checked." else ""
                    failures > 0 -> "Could not check $failures app(s). Check your connection and try again."
                    queueFailures > 0 -> "Updates were found but could not be queued. Try again."
                    else -> "No updates available. All linked apps are up to date."
                }
            } catch (cancelled: CancellationException) {
                _message.value = "Update all cancelled. Finished downloads are kept in Downloads."
                throw cancelled
            } catch (error: Exception) {
                _message.value = error.message ?: "Update all failed."
            } finally {
                _updateSession.value = UpdateSession()
                updateAllInFlight = false
            }
        }
    }

    /** Cancel the running Update All and its current download; queued-later apps are not started. */
    fun cancelUpdateAll() {
        val currentId = _updateSession.value.currentAppId
        viewModelScope.launch {
            if (currentId != null) {
                val app = dao.observeAll().first().firstOrNull { it.id == currentId }
                val row = app?.let { a -> downloads.observeAll().first().firstOrNull { matchesApp(it, a) } }
                if (row != null && row.state in ACTIVE_DOWNLOAD_STATES) downloads.cancel(row)
            }
            updateAllJob?.cancel()
        }
    }

    /** Cancel one app's active update download (per-card Cancel). */
    fun cancelDownload(app: TrackedAppEntity) {
        viewModelScope.launch {
            val row = downloads.observeAll().first().firstOrNull { matchesApp(it, app) }
            if (row != null && row.state in ACTIVE_DOWNLOAD_STATES) {
                downloads.cancel(row)
                _message.value = "Cancelled downloading ${app.repository}."
            }
        }
    }

    companion object {
        private const val SILENT_CHECK_INTERVAL_MS = 15 * 60 * 1000L
        val ACTIVE_DOWNLOAD_STATES = setOf(
            DownloadState.QUEUED, DownloadState.DOWNLOADING,
            DownloadState.RETRYING, DownloadState.VERIFYING
        )
        /** Same download row in App updates and Downloads: match by asset, else repo+release, else package+URL. */
        fun matchesApp(row: DownloadEntity, app: TrackedAppEntity): Boolean =
            (app.latestAssetId != null && row.assetId == app.latestAssetId) ||
            (row.repositoryFullName.equals("${app.owner}/${app.repository}", true) &&
                (app.latestVersionName == null || row.releaseName == app.latestVersionName)) ||
            (app.packageName != null && row.packageName == app.packageName &&
                app.latestApkUrl != null && row.sourceUrl == app.latestApkUrl)
    }

    private suspend fun enqueueUpdateDownload(app: TrackedAppEntity): DownloadEnqueueResult {
        val url = requireNotNull(app.latestApkUrl) { "This release has no APK asset." }
        return downloads.enqueue(
            url = url,
            fileName = app.latestAssetName?.takeIf { it.endsWith(".apk", ignoreCase = true) }
                ?: "${app.repository}-${app.latestVersionName ?: "latest"}.apk",
            expectedPackage = app.packageName,
            repositoryFullName = "${app.owner}/${app.repository}",
            releaseName = app.latestVersionName,
            releaseUrl = app.latestReleaseUrl,
            assetId = app.latestAssetId,
            assetDigest = app.latestAssetDigest
        )
    }

    /** Skip the currently offered version; a newer release will be offered again. */
    fun ignoreUpdate(app: TrackedAppEntity) {
        val version = app.latestVersionName ?: return
        viewModelScope.launch {
            dao.ignoreVersion(app.id, version)
            _message.value = "Skipped ${app.repository} $version. A newer version will be offered."
        }
    }

    /** Skip only this rebuilt file; future versions/rebuilds still show. */
    fun skipRebuilt(app: TrackedAppEntity) {
        viewModelScope.launch {
            dao.skipRebuiltAsset(app.id, com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository.assetIdentity(app))
            _message.value = "Skipped this rebuilt file for ${app.repository}. Future updates will still show."
        }
    }

    fun unignoreUpdate(app: TrackedAppEntity) {
        viewModelScope.launch {
            dao.ignoreVersion(app.id, null)
            _message.value = "Updates for ${app.repository} will be shown again."
        }
    }

    /** Permanently suppress update alerts for this app until restored from Ignored updates. */
    fun ignorePermanently(app: TrackedAppEntity) {
        viewModelScope.launch {
            dao.setPermanentlyIgnored(app.id, true)
            _message.value = "Updates for ${app.repository} will stay hidden until restored."
        }
    }

    fun unignorePermanently(app: TrackedAppEntity) {
        viewModelScope.launch {
            dao.setPermanentlyIgnored(app.id, false)
            _message.value = "Updates for ${app.repository} restored."
        }
    }

    /** Save per-app channel (prereleases + asset filter), then re-check with it. */
    fun setUpdateChannel(app: TrackedAppEntity, includePrereleases: Boolean, assetPattern: String?) {
        viewModelScope.launch {
            dao.updateUpdateChannel(app.id, includePrereleases, assetPattern?.trim()?.ifBlank { null })
            _message.value = if (includePrereleases)
                "${app.repository}: prerelease updates on."
            else "${app.repository}: stable updates only."
            check(app.copy(includePrereleases = includePrereleases, assetPattern = assetPattern))
        }
    }

    /** Pin the currently offered APK variant, or clear the pin, then re-check. */
    fun setPinnedVariant(app: TrackedAppEntity, pinned: Boolean) {
        viewModelScope.launch {
            val variant = if (pinned) {
                app.latestAssetName?.takeIf(String::isNotBlank)
                    ?.let { GitHubAppUpdateRepository.assetVariantKey(it) }
            } else null
            if (pinned && variant == null) {
                _message.value = "Check for updates first, then pin the APK variant."
                return@launch
            }
            dao.updatePinnedAssetVariant(app.id, variant)
            _message.value = if (variant == null)
                "${app.repository}: APK variant unpinned."
            else "${app.repository}: pinned ${GitHubAppUpdateRepository.assetVariantLabel(variant)}."
            check(app.copy(pinnedAssetVariant = variant))
        }
    }

    fun remove(app: TrackedAppEntity) {
        viewModelScope.launch { updates.remove(app.id); _message.value = "App source unlinked." }
    }


    /** Older-version picker state (Aurora "fetch an older version"). */
    data class OlderVersionsState(
        val app: TrackedAppEntity,
        val loading: Boolean = true,
        val options: List<OlderVersionOption> = emptyList(),
        val error: String? = null
    )

    private val _olderVersions = MutableStateFlow<OlderVersionsState?>(null)
    val olderVersions = _olderVersions.asStateFlow()

    fun loadOlderVersions(app: TrackedAppEntity) {
        _olderVersions.value = OlderVersionsState(app)
        val github = GitHubAppUpdateRepository.parseGitHubRepository(app.sourceUrl)
        if (github == null) {
            _olderVersions.value = OlderVersionsState(
                app,
                loading = false,
                error = "Older versions can be picked here for GitHub sources. " +
                    "For this source, open its releases page and download the version you want."
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                val releases = withContext(Dispatchers.IO) { api.releases(github.first, github.second, perPage = 30) }
                OlderVersions.options(releases, app)
            }.onSuccess { options ->
                _olderVersions.value = OlderVersionsState(
                    app,
                    loading = false,
                    options = options,
                    error = if (options.isEmpty()) {
                        "No release with a matching APK file was found for ${app.repository}."
                    } else null
                )
            }.onFailure { error ->
                _olderVersions.value = OlderVersionsState(
                    app,
                    loading = false,
                    error = error.message ?: "Could not load older versions."
                )
            }
        }
    }

    fun dismissOlderVersions() { _olderVersions.value = null }

    fun downloadOlderVersion(app: TrackedAppEntity, option: OlderVersionOption) {
        viewModelScope.launch {
            runCatching {
                withContext(NonCancellable) {
                    downloads.enqueue(
                        url = option.apkUrl,
                        fileName = option.assetName,
                        expectedPackage = app.packageName,
                        repositoryFullName = "${app.owner}/${app.repository}",
                        releaseName = option.tag,
                        releaseUrl = option.releaseUrl ?: app.latestReleaseUrl,
                        assetId = option.assetId,
                        assetDigest = option.assetDigest
                    )
                }
            }.onSuccess {
                _olderVersions.value = null
                _message.value = "Downloading ${app.repository} ${option.tag}. " +
                    "When it finishes, open Downloads and tap Install. " +
                    "Android may refuse a downgrade; uninstall first only if you really want the older version."
            }.onFailure { _message.value = it.message ?: "Could not queue this version." }
        }
    }

    /**
     * Deliberate downgrade: separate from Older versions and from the
     * normal update path. Only releases strictly older than the installed
     * version are listed, and queueing needs an explicit confirmation.
     */
    data class DowngradeState(
        val app: TrackedAppEntity,
        val loading: Boolean = true,
        val options: List<OlderVersionOption> = emptyList(),
        val error: String? = null,
        val pendingConfirmation: OlderVersionOption? = null
    )

    private val _downgrade = MutableStateFlow<DowngradeState?>(null)
    val downgrade = _downgrade.asStateFlow()

    fun loadDowngrades(app: TrackedAppEntity) {
        _downgrade.value = DowngradeState(app)
        val github = GitHubAppUpdateRepository.parseGitHubRepository(app.sourceUrl)
        if (github == null) {
            _downgrade.value = DowngradeState(
                app,
                loading = false,
                error = "Downgrade can be picked here for GitHub sources. " +
                    "For this source, open its releases page and download the older version you want."
            )
            return
        }
        viewModelScope.launch {
            runCatching {
                val releases = withContext(Dispatchers.IO) { api.releases(github.first, github.second, perPage = 30) }
                OlderVersions.downgradeOptions(releases, app)
            }.onSuccess { options ->
                _downgrade.value = DowngradeState(
                    app,
                    loading = false,
                    options = options,
                    error = if (options.isEmpty()) {
                        "No release older than the installed version " +
                            "(${app.installedVersionName ?: "unknown"}) with a matching APK " +
                            "was found for ${app.repository}."
                    } else null
                )
            }.onFailure { error ->
                _downgrade.value = DowngradeState(
                    app,
                    loading = false,
                    error = error.message ?: "Could not load downgrade versions."
                )
            }
        }
    }

    fun dismissDowngrade() { _downgrade.value = null }

    fun requestDowngrade(option: OlderVersionOption) {
        _downgrade.value = _downgrade.value?.copy(pendingConfirmation = option)
    }

    fun cancelDowngradeConfirmation() {
        _downgrade.value = _downgrade.value?.copy(pendingConfirmation = null)
    }

    fun confirmDowngrade() {
        val state = _downgrade.value ?: return
        val option = state.pendingConfirmation ?: return
        val app = state.app
        viewModelScope.launch {
            runCatching {
                withContext(NonCancellable) {
                    downloads.enqueue(
                        url = option.apkUrl,
                        fileName = option.assetName,
                        expectedPackage = app.packageName,
                        repositoryFullName = "${app.owner}/${app.repository}",
                        releaseName = option.tag,
                        releaseUrl = option.releaseUrl ?: app.latestReleaseUrl,
                        assetId = option.assetId,
                        assetDigest = option.assetDigest,
                        deliberateDowngrade = true
                    )
                }
            }.onSuccess {
                _downgrade.value = null
                _message.value = "Downloading downgrade ${app.repository} ${option.tag}. " +
                    "When it finishes, open Downloads, approve the downgrade review, " +
                    "uninstall the newer app first, then tap Install."
            }.onFailure { _message.value = it.message ?: "Could not queue this downgrade." }
        }
    }

    fun dismissMessage() { _message.value = null }
}

/** "GitHub-Rock" / "GitHub Rock" / "github_rock" all normalise alike. */
internal fun normalizeAppName(name: String): String =
    name.lowercase(java.util.Locale.ROOT).filter { it.isLetterOrDigit() }
