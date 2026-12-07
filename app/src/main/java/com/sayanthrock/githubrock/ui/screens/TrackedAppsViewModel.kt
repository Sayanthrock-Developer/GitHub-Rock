package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll

@HiltViewModel
class TrackedAppsViewModel @Inject constructor(
    dao: TrackedAppDao,
    private val updates: GitHubAppUpdateRepository,
    private val downloads: DownloadRepository
) : ViewModel() {
    val apps: StateFlow<List<TrackedAppEntity>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _message = MutableStateFlow<String?>(null)
    val message = _message.asStateFlow()
    private val _busyIds = MutableStateFlow<Set<Long>>(emptySet())
    val busyIds = _busyIds.asStateFlow()
    private val _refreshingAll = MutableStateFlow(false)
    val refreshingAll = _refreshingAll.asStateFlow()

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
        if (_refreshingAll.value) return
        viewModelScope.launch {
            _refreshingAll.value = true
            val snapshot = apps.value
            _busyIds.value = _busyIds.value + snapshot.map { it.id }
            val failures = snapshot.map { app ->
                async { runCatching { updates.checkForUpdate(app.id) }.exceptionOrNull() }
            }.awaitAll().count { it != null }
            _busyIds.value = emptySet()
            _refreshingAll.value = false
            _message.value = if (failures == 0) {
                "Checked all ${snapshot.size} tracked apps."
            } else {
                "Checked ${snapshot.size} apps; $failures failed. Try refreshing those apps again."
            }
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

    fun remove(app: TrackedAppEntity) {
        viewModelScope.launch { updates.remove(app.id); _message.value = "App source removed." }
    }

    fun dismissMessage() { _message.value = null }
}
