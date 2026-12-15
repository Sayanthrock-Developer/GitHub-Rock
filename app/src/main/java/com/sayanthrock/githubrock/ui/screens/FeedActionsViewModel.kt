package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.data.feed.AppPlatform
import com.sayanthrock.githubrock.data.feed.FeedAsset
import com.sayanthrock.githubrock.data.feed.FeedRepository
import com.sayanthrock.githubrock.data.feed.classifyAsset
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Wiring for the Installable Apps / Curated Collections callbacks, so the
 * navigation hook is a one-liner per screen. Uses only current-main APIs:
 *  - DownloadRepository.enqueue(url, fileName, expectedPackage,
 *    repositoryFullName, releaseName, releaseUrl, assetId, expectedSha256,
 *    fallbackUrl, checksumUrl) — it resolves the release context itself
 *    (digest/checksum/fallback) from repositoryFullName + asset URL, so no
 *    digest is passed (the feed carries none; nothing is invented).
 *  - GitHubAppUpdateRepository.addRepository(sourceUrl) for Track — the
 *    existing dedupe-by-owner/repository path, same as Tracked Apps manual
 *    add and Auto-Match confirm. No raw TrackedAppDao upsert, so an
 *    already-tracked repo is never duplicated or overwritten.
 */
@HiltViewModel
class FeedActionsViewModel @Inject constructor(
    private val downloads: DownloadRepository,
    private val trackedApps: GitHubAppUpdateRepository,
) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    fun download(repo: FeedRepository, asset: FeedAsset) {
        val url = asset.browserDownloadUrl.trim()
        if (url.isBlank()) {
            _message.value = "This release asset has no download URL yet."
            return
        }
        viewModelScope.launch {
            runCatching {
                downloads.enqueue(
                    url = url,
                    fileName = asset.name,
                    // Package expectation only for a real Android APK, and
                    // only when the verified feed actually carries one.
                    expectedPackage = repo.packageName
                        ?.takeIf { classifyAsset(asset.name) == AppPlatform.Android },
                    repositoryFullName = repo.fullName,
                    releaseName = repo.latestRelease?.tagName?.takeIf { it.isNotBlank() },
                    releaseUrl = repo.latestRelease?.htmlUrl?.takeIf { it.isNotBlank() },
                )
            }.onSuccess {
                _message.value = "Downloading ${asset.name} — see Downloads."
            }.onFailure {
                _message.value = it.message ?: "Could not start the download."
            }
        }
    }

    fun track(repo: FeedRepository) {
        val sourceUrl = repo.htmlUrl.ifBlank { "https://github.com/${repo.fullName}" }
        viewModelScope.launch {
            runCatching { trackedApps.addRepository(sourceUrl) }
                .onSuccess {
                    _message.value = "Tracking ${repo.fullName} in Downloads > App updates."
                }
                .onFailure {
                    _message.value = it.message ?: "Could not track ${repo.fullName}."
                }
        }
    }

    fun dismissMessage() {
        _message.value = null
    }
}
