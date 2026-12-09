package com.sayanthrock.githubrock.ui.screens

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

@HiltViewModel
class TrackedAppsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TrackedAppDao,
    private val updates: GitHubAppUpdateRepository,
    private val downloads: DownloadRepository,
    private val api: GitHubRestApi
) : ViewModel() {
    val apps: StateFlow<List<TrackedAppEntity>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busyIds = MutableStateFlow<Set<Long>>(emptySet())
    val busyIds = _busyIds.asStateFlow()

    fun addRepository(url: String, packageName: String, installedVersion: String) {
        viewModelScope.launch {
            runCatching {
                val app = updates.addRepository(url)
                if (packageName.isNotBlank()) {
                    updates.setInstalledVersion(app.id, packageName.trim(), installedVersion.trim().ifBlank { null })
                }
                updates.checkForUpdate(app.id)
            }.onSuccess { _message.value = "App source added and checked." }
                .onFailure { _message.value = it.message ?: "Could not add this app source." }
        }
    }

    fun check(app: TrackedAppEntity) {
        viewModelScope.launch {
            _busyIds.value = _busyIds.value + app.id
            runCatching { updates.checkForUpdate(app.id) }
                .onSuccess { _message.value = "Checked ${app.owner}/${app.repository}." }
                .onFailure { _message.value = it.message ?: "Update check failed." }
            _busyIds.value = _busyIds.value - app.id
        }
    }

    fun checkAll() {
        viewModelScope.launch {
            val current = apps.value
            current.forEach { app ->
                _busyIds.value = _busyIds.value + app.id
                runCatching { updates.checkForUpdate(app.id) }
                _busyIds.value = _busyIds.value - app.id
            }
            _message.value = "Finished checking ${current.size} tracked apps."
        }
    }

    fun addFromStarred() {
        viewModelScope.launch {
            runCatching {
                val starred = withContext(Dispatchers.IO) { api.starredRepositories(perPage = 100) }
                var added = 0
                starred.forEach { repository ->
                    if (repository.htmlUrl.isNotBlank()) {
                        val app = updates.addRepository(repository.htmlUrl)
                        runCatching { updates.checkForUpdate(app.id) }
                        added++
                    }
                }
                added
            }.onSuccess { _message.value = "Checked $it starred repositories. Sources without releases can be removed from the library." }
                .onFailure { _message.value = it.message ?: "Could not load starred repositories. Sign in to GitHub and try again." }
        }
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
        val url = app.latestApkUrl ?: run { _message.value = "This release has no APK asset."; return }
        viewModelScope.launch {
            runCatching {
                downloads.enqueue(
                    url = url,
                    fileName = "${app.repository}-${app.latestVersionName ?: "latest"}.apk",
                    expectedPackage = app.packageName,
                    repositoryFullName = "${app.owner}/${app.repository}",
                    releaseName = app.latestVersionName,
                    releaseUrl = app.latestReleaseUrl
                )
            }.onSuccess { _message.value = "APK added to Downloads for verification." }
                .onFailure { _message.value = it.message ?: "Could not queue this APK." }
        }
    }

    /** Queue the newest APK for every tracked app that has an update available. */
    fun updateAll() {
        val pending = apps.value.filter { app ->
            app.enabled && app.latestApkUrl != null && app.latestVersionName != app.ignoredVersion &&
                GitHubAppUpdateRepository.isNewerVersion(app.latestVersionName, app.installedVersionName)
        }
        if (pending.isEmpty()) {
            _message.value = "No updates available to download."
            return
        }
        viewModelScope.launch {
            var queued = 0
            pending.forEach { app ->
                runCatching {
                    downloads.enqueue(
                        url = app.latestApkUrl!!,
                        fileName = "${app.repository}-${app.latestVersionName ?: "latest"}.apk",
                        expectedPackage = app.packageName,
                        repositoryFullName = "${app.owner}/${app.repository}",
                        releaseName = app.latestVersionName,
                        releaseUrl = app.latestReleaseUrl
                    )
                }.onSuccess { queued++ }
            }
            _message.value = "Queued $queued update${if (queued == 1) "" else "s"} in Downloads."
        }
    }

    /** Skip the currently offered version; a newer release will be offered again. */
    fun ignoreUpdate(app: TrackedAppEntity) {
        val version = app.latestVersionName ?: return
        viewModelScope.launch {
            dao.ignoreVersion(app.id, version)
            _message.value = "Ignored ${app.repository} $version."
        }
    }

    fun unignoreUpdate(app: TrackedAppEntity) {
        viewModelScope.launch {
            dao.ignoreVersion(app.id, null)
            _message.value = "Updates for ${app.repository} will be shown again."
        }
    }

    fun remove(app: TrackedAppEntity) {
        viewModelScope.launch { updates.remove(app.id); _message.value = "App source unlinked." }
    }

    fun dismissMessage() { _message.value = null }
}
