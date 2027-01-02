package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.security.InstallGate
import com.sayanthrock.githubrock.core.util.ApkInspection
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.feature.installer.InstallOutcome
import com.sayanthrock.githubrock.feature.installer.InstallPermissionsNote
import com.sayanthrock.githubrock.feature.installer.InstallRequest
import com.sayanthrock.githubrock.feature.installer.InstallerService
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.HttpException

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    private val repository: DownloadRepository,
    private val installer: InstallerService,
    private val api: GitHubRestApi
) : ViewModel() {
    /**
     * Expose the durable state unchanged. Masking INSTALLABLE as COMPLETED made the
     * primary action "Open" for a verified APK that was not installed yet, so tapping
     * it failed instead of opening the installer.
     */
    val downloads: StateFlow<List<DownloadEntity>> = repository.observeAll()
        .catch { error -> if (error is CancellationException) throw error; emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Completed downloads already recovery-checked in this session, by
    // identity + file signature. Without this, every downloads emission
    // (for example each progress tick of another download) re-inspected
    // every completed APK on disk.
    private val recoveryCheckedKeys = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            runCatching { repository.reconcileStuckDownloads() }
        }
        viewModelScope.launch {
            // Recovery is best-effort: a database/file error here must not
            // close the app the moment Downloads is opened.
            repository.observeAll()
                .catch { error -> if (error is CancellationException) throw error }
                .collect { items ->
                    val unchecked = items.filter { downloadRecoveryKey(it) !in recoveryCheckedKeys }
                    if (unchecked.isNotEmpty()) {
                        recoveryCheckedKeys += unchecked.map(::downloadRecoveryKey)
                        runCatching { repository.recoverInvalidCompletedDownloads(unchecked) }
                    }
                }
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
     * Checks the source GitHub repository's latest release for this APK and
     * queues the newer APK in Downloads when an update is available.
     */
    fun checkForDownloadUpdate(
        download: DownloadEntity,
        installedVersionName: String?,
        onResult: (String) -> Unit
    ) {
        val repoFull = download.repositoryFullName?.trim().orEmpty()
        val owner = repoFull.substringBefore('/', "").trim()
        val repo = repoFull.substringAfter('/', "").trim()
        if (owner.isBlank() || repo.isBlank()) {
            onResult("No GitHub repository is linked to this download.")
            return
        }
        viewModelScope.launch {
            try {
                val release = try {
                    api.latestRelease(owner, repo)
                } catch (notFound: HttpException) {
                    if (notFound.code() != 404) throw notFound
                    GitHubAppUpdateRepository.pickRelease(api.releases(owner, repo), includePrereleases = false)
                        ?: throw IllegalStateException("No published release found for $repoFull.")
                }
                val asset = GitHubAppUpdateRepository.selectApkAsset(release.assets)
                    ?: run {
                        onResult("Latest release ${release.tagName} has no Android APK asset.")
                        return@launch
                    }
                val latestVersion = release.tagName.ifBlank { release.name.orEmpty() }
                val currentVersion = installedVersionName?.takeIf(String::isNotBlank)
                    ?: download.versionName?.takeIf(String::isNotBlank)
                    ?: download.releaseName?.takeIf(String::isNotBlank)
                // A different asset id alone is not an update: it only counts
                // as a rebuilt file when the version is the same. Otherwise an
                // older latest release would be queued as a downgrade "update".
                val isNewer = currentVersion == null ||
                    GitHubAppUpdateRepository.isNewerVersion(latestVersion, currentVersion) ||
                    (GitHubAppUpdateRepository.sameVersion(latestVersion, currentVersion) &&
                        asset.id != 0L && download.assetId != null && asset.id != download.assetId)
                if (!isNewer) {
                    onResult("$repo is already up to date ($currentVersion).")
                    return@launch
                }
                val apkUrl = asset.browserDownloadUrl?.takeIf(String::isNotBlank)
                    ?: asset.downloadUrl?.takeIf(String::isNotBlank)
                    ?: run {
                        onResult("Latest release $latestVersion has no downloadable APK link.")
                        return@launch
                    }
                withContext(NonCancellable) {
                    repository.enqueue(
                        url = apkUrl,
                        fileName = asset.name.ifBlank { "$repo-$latestVersion.apk" },
                        expectedPackage = download.packageName,
                        repositoryFullName = repoFull,
                        releaseName = latestVersion,
                        releaseUrl = release.htmlUrl ?: "https://github.com/$repoFull/releases/tag/$latestVersion",
                        assetId = asset.id.takeIf { it != 0L },
                        assetDigest = asset.digest
                    )
                }
                onResult("Update $latestVersion queued in Downloads. Tap Install when it finishes.")
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                onResult(error.message ?: "Unable to check GitHub for updates.")
            }
        }
    }

    /** Queues pending tracked-app updates from the in-Downloads update popup. */
    fun queuePendingUpdates(apps: List<TrackedAppEntity>, onResult: (String) -> Unit) {
        viewModelScope.launch {
            var queued = 0
            var alreadyReady = 0
            var alreadyActive = 0
            withContext(NonCancellable) {
                apps.forEach { app ->
                    val url = app.latestApkUrl ?: return@forEach
                    runCatching {
                        repository.enqueue(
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
                    }.onSuccess { result ->
                        when (result) {
                            com.sayanthrock.githubrock.data.repository.DownloadEnqueueResult.Queued -> queued++
                            is com.sayanthrock.githubrock.data.repository.DownloadEnqueueResult.AlreadyDownloaded -> alreadyReady++
                            com.sayanthrock.githubrock.data.repository.DownloadEnqueueResult.AlreadyActive -> alreadyActive++
                            com.sayanthrock.githubrock.data.repository.DownloadEnqueueResult.InvalidUrl -> Unit
                            is com.sayanthrock.githubrock.data.repository.DownloadEnqueueResult.NotEnoughStorage -> Unit
                        }
                    }
                }
            }
            onResult(
                when {
                    queued > 0 && alreadyReady > 0 ->
                        "Downloading $queued update${if (queued == 1) "" else "s"}; $alreadyReady already downloaded and ready to install."
                    queued > 0 ->
                        "Downloading $queued update${if (queued == 1) "" else "s"} — tap Install when complete."
                    alreadyReady > 0 ->
                        "$alreadyReady update${if (alreadyReady == 1) " is" else "s are"} already downloaded. Tap Install in Downloads."
                    alreadyActive > 0 ->
                        "$alreadyActive update${if (alreadyActive == 1) " is" else "s are"} already downloading."
                    else -> "No downloadable update URLs found."
                }
            )
        }
    }

    /**
     * Install from an explicit user tap only. Consults InstallGate first, then
     * routes through InstallerService so the chosen installer mode (standard /
     * Shizuku / Sui) is honoured. [onMessage] receives gate blocks, fallback
     * reasons, authorization prompts and failures; a started install shows
     * the fresh-install vs update runtime-permissions note.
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
                is InstallOutcome.Started -> onMessage(
                    InstallPermissionsNote.forInstall(
                        outcome.wasInstalledBeforeInstall))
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

/**
 * Identity of a completed download for one-time recovery checking. A
 * re-download that changes the file (path, size or hash) gets a new key
 * and is checked again; unrelated list updates keep the same key.
 */
internal fun downloadRecoveryKey(download: DownloadEntity): String =
    listOf(
        download.id.toString(),
        download.status,
        download.localPath.orEmpty(),
        download.downloadedBytes.toString(),
        download.sha256.orEmpty()
    ).joinToString("|")
