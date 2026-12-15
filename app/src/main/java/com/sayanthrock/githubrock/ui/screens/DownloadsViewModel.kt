package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.util.ApkInspection
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.core.security.InstallGate
import com.sayanthrock.githubrock.feature.installer.InstallOutcome
import com.sayanthrock.githubrock.feature.installer.InstallRequest
import com.sayanthrock.githubrock.feature.installer.InstallerService
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val repository: DownloadRepository,
    private val installer: InstallerService
) : ViewModel() {
    /**
     * Expose the durable state unchanged. Masking INSTALLABLE as COMPLETED made the
     * primary action "Open" for a verified APK that was not installed yet, so tapping
     * it failed instead of opening the installer.
     */
    val downloads: StateFlow<List<DownloadEntity>> = repository.observeAll()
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

    /** Approve a reviewable signing-certificate change (see SecurityVerificationSection). */
    fun approveSigningChange(download: DownloadEntity) =
        viewModelScope.launch { repository.approveSigningChange(download) }

    /**
     * Install from an explicit user tap only. Consults InstallGate first, then
     * routes through InstallerService so the chosen installer mode (standard /
     * Shizuku / Sui) is honoured. [onMessage] receives gate blocks, fallback
     * reasons, authorization prompts and failures; a started install needs no
     * message because the system installer UI appears.
     */
    fun installDownload(download: DownloadEntity, onMessage: (String) -> Unit) {
        InstallGate.blockReason(download)?.let { onMessage(it); return }
        val file = download.localPath?.let(::File)?.takeIf(File::isFile)
        if (file == null) {
            onMessage("The downloaded APK file is no longer available. Download it again.")
            return
        }
        viewModelScope.launch {
            when (val outcome = installer.install(
                InstallRequest(file, download.packageName, userConfirmed = true)
            )) {
                is InstallOutcome.Started -> Unit
                is InstallOutcome.FellBackToStandard -> onMessage(outcome.reason)
                is InstallOutcome.NeedsAuthorization -> onMessage(outcome.message)
                is InstallOutcome.Failed -> onMessage(outcome.message)
            }
        }
    }

    fun inspectApk(file: File, callback: (Result<ApkInspection>) -> Unit) {
        viewModelScope.launch { callback(repository.inspectApk(file)) }
    }
}
