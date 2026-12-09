package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.util.ApkInspection
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val repository: DownloadRepository
) : ViewModel() {
    /**
     * The worker persists validated APKs as INSTALLABLE. The application-download UI historically
     * treated only COMPLETED as a terminal/ready state, which made a successfully verified APK
     * appear to still be active and caused the primary action to pause it instead of installing it.
     *
     * Keep INSTALLABLE as the durable domain state, but expose it as COMPLETED to this legacy UI
     * surface. This is presentation-only; the repository/database retain the stronger state.
     */
    val downloads: StateFlow<List<DownloadEntity>> = repository.observeAll()
        .map { items ->
            items.map { item ->
                if (item.status == DownloadState.INSTALLABLE.wireValue) {
                    item.copy(status = DownloadState.COMPLETED.wireValue)
                } else {
                    item
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            repository.observeAll().collect { items -> repository.recoverInvalidCompletedDownloads(items) }
        }
    }

    fun enqueue(
        url: String,
        fileName: String,
        expectedPackage: String? = null,
        repositoryFullName: String? = null,
        releaseName: String? = null,
        releaseUrl: String? = null,
        assetId: Long? = null,
        expectedSha256: String? = null,
        fallbackUrl: String? = null
    ) = viewModelScope.launch {
        repository.enqueue(url, fileName, expectedPackage, repositoryFullName, releaseName, releaseUrl, assetId, expectedSha256, fallbackUrl)
    }

    fun downloadAgain(download: DownloadEntity) = viewModelScope.launch { repository.downloadAgain(download) }
    fun pause(download: DownloadEntity) = viewModelScope.launch { repository.pause(download) }
    fun resume(download: DownloadEntity) = viewModelScope.launch { repository.resume(download) }
    fun cancel(download: DownloadEntity) = viewModelScope.launch { repository.cancel(download) }
    fun delete(download: DownloadEntity) = viewModelScope.launch { repository.delete(download) }

    /** Retry a failed/cancelled transfer without discarding a valid partial file. */
    fun retry(download: DownloadEntity) = viewModelScope.launch { repository.resume(download) }

    /** Pause every queued/downloading/retrying transfer; partial files are kept for resume. */
    fun pauseAll(downloads: List<DownloadEntity>) = viewModelScope.launch {
        downloads.filter {
            it.status in setOf(DownloadState.QUEUED.wireValue, DownloadState.DOWNLOADING.wireValue, DownloadState.RETRYING.wireValue)
        }.forEach { repository.pause(it) }
    }

    /** Resume every paused transfer from its partial file. */
    fun resumeAll(downloads: List<DownloadEntity>) = viewModelScope.launch {
        downloads.filter { it.status == DownloadState.PAUSED.wireValue }
            .forEach { repository.resume(it) }
    }

    /** Retry every failed/cancelled transfer. */
    fun retryFailed(downloads: List<DownloadEntity>) = viewModelScope.launch {
        downloads.filter {
            it.status == DownloadState.FAILED.wireValue || it.status == DownloadState.CANCELLED.wireValue
        }.forEach { repository.resume(it) }
    }

    /** Delete completed downloads and their local files to free storage. */
    fun clearCompleted(downloads: List<DownloadEntity>) = viewModelScope.launch {
        downloads.filter {
            it.status == DownloadState.COMPLETED.wireValue || it.status == DownloadState.INSTALLABLE.wireValue
        }.forEach { repository.delete(it) }
    }

    fun inspectApk(file: File, callback: (Result<ApkInspection>) -> Unit) {
        viewModelScope.launch { callback(repository.inspectApk(file)) }
    }
}
