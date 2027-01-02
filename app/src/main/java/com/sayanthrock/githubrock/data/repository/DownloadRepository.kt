package com.sayanthrock.githubrock.data.repository

import android.content.Context
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.core.util.ApkInspection
import com.sayanthrock.githubrock.core.util.ChecksumVerifier
import com.sayanthrock.githubrock.core.util.ReleaseChecksumResolver
import com.sayanthrock.githubrock.core.util.inspectApk
import com.sayanthrock.githubrock.data.local.DownloadDao
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.core.download.DownloadMirror
import com.sayanthrock.githubrock.core.security.AssetDigest
import com.sayanthrock.githubrock.core.security.ChecksumSource
import com.sayanthrock.githubrock.core.security.ChecksumVerificationResult
import com.sayanthrock.githubrock.core.security.ChecksumVerificationStatus
import com.sayanthrock.githubrock.core.security.SigningAssessment
import com.sayanthrock.githubrock.core.security.normaliseCertificateSha256
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.download.DownloadWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.net.URI
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface DownloadEnqueueResult {
    data object Queued : DownloadEnqueueResult
    data object AlreadyActive : DownloadEnqueueResult
    data class AlreadyDownloaded(val download: DownloadEntity) : DownloadEnqueueResult
    data object InvalidUrl : DownloadEnqueueResult
    data class NotEnoughStorage(val neededBytes: Long, val freeBytes: Long) : DownloadEnqueueResult
}

@Singleton
class DownloadRepository @Inject constructor(
    private val dao: DownloadDao,
    private val trackedAppDao: TrackedAppDao,
    @ApplicationContext context: Context,
    @Named("downloadClient") private val downloadClient: OkHttpClient,
    private val json: Json,
    private val preferences: AppPreferences
) {
    private val applicationContext = context.applicationContext
    private val downloadsDirectory = File(applicationContext.filesDir, "downloads")
    private val enqueueMutex = Mutex()

    // Release-context lookup is optional metadata (digest/checksum/browser
    // URL). It must never gate queueing: with the download client's long
    // timeouts a hung api.github.com call held the enqueue mutex for
    // minutes, so tapping Update did nothing and every later download
    // queued silently behind it. Bound it tightly; on failure the caller
    // supplied URL/asset/digest are used as-is.
    private val releaseLookupClient: OkHttpClient by lazy {
        downloadClient.newBuilder()
            .connectTimeout(5, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(8, java.util.concurrent.TimeUnit.SECONDS)
            .callTimeout(10, java.util.concurrent.TimeUnit.SECONDS)
            .build()
    }

    fun observeAll(): Flow<List<DownloadEntity>> = dao.observeAll()

    suspend fun enqueue(
        url: String,
        fileName: String,
        expectedPackage: String? = null,
        repositoryFullName: String? = null,
        releaseName: String? = null,
        releaseUrl: String? = null,
        assetId: Long? = null,
        expectedSha256: String? = null,
        fallbackUrl: String? = null,
        checksumUrl: String? = null,
        /** Raw asset digest, e.g. GitHub/Forge `sha256:<hex>`; parsed strictly. */
        assetDigest: String? = null,
        assetDigestSource: ChecksumSource = ChecksumSource.GITHUB_ASSET_DIGEST,
        /** True only from the separate, explicitly confirmed Downgrade flow. */
        deliberateDowngrade: Boolean = false
    ): DownloadEnqueueResult = enqueueMutex.withLock {
        val requestedUrl = url.trim().takeIf(String::isNotBlank) ?: return@withLock DownloadEnqueueResult.InvalidUrl
        val repositoryName = repositoryFullName?.trim()?.takeIf(String::isNotBlank)
        val releaseContext = resolveReleaseContext(requestedUrl, fileName, repositoryName, assetId)
        val resolvedAsset = releaseContext?.asset
        val resolvedAssetId = assetId ?: resolvedAsset?.id
        // Play-Store-style storage precheck: never start a download that
        // cannot fit. Unknown size (0) is not guessed; the worker still
        // fails honestly if storage fills mid-download.
        val assetSize = resolvedAsset?.size ?: 0L
        if (assetSize > 0) {
            downloadsDirectory.mkdirs()
            val freeBytes = downloadsDirectory.usableSpace
            if (freeBytes in 1 until assetSize) {
                return@withLock DownloadEnqueueResult.NotEnoughStorage(assetSize, freeBytes)
            }
        }
        val browserAssetUrl = resolvedAsset?.browserDownloadUrl?.trim()?.takeIf(String::isNotBlank)
        val releaseAssetUrl = resolvedAsset?.downloadUrl?.trim()?.takeIf(String::isNotBlank)
        val resolvedUrl = browserAssetUrl ?: releaseAssetUrl ?: requestedUrl
        val resolvedChecksumUrl = checksumUrl?.trim()?.takeIf(String::isNotBlank)
            ?: releaseContext?.checksumUrl
        // Automatic SHA-256 (#437 already resolved the asset digest; this adds
        // source tracking + strict parsing): explicit caller digest wins, then
        // the digest the forge published on the asset itself, then a release
        // checksum file (fetched by the worker). Unparseable digests are
        // discarded, never treated as verification.
        val callerDigest = AssetDigest.parse(expectedSha256)
        val publishedDigest = AssetDigest.parse(assetDigest) ?: AssetDigest.parse(resolvedAsset?.digest)
        val resolvedExpectedSha256 = callerDigest ?: publishedDigest
        val resolvedChecksumSource = when {
            callerDigest != null -> ChecksumSource.CALLER_SUPPLIED
            publishedDigest != null -> assetDigestSource
            resolvedChecksumUrl != null -> ChecksumSource.RELEASE_CHECKSUM_FILE
            else -> ChecksumSource.NONE
        }
        val initialVerificationStatus = if (resolvedExpectedSha256 != null ||
            resolvedChecksumSource == ChecksumSource.RELEASE_CHECKSUM_FILE
        ) ChecksumVerificationStatus.PENDING else ChecksumVerificationStatus.UNAVAILABLE
        // Download Mirror (Tweaks > Network, Direct GitHub by default): a
        // selected mirror is tried first for GitHub release assets, with the
        // original URL as fallback when the mirror fails. The mirror is built
        // from the public browser download URL when available — never from an
        // api.github.com URL, which needs auth and stays direct. Private
        // assets therefore fail over to the authenticated original. Tokens
        // never go to mirrors: MirrorSafeDownloadInterceptor strips
        // credentials per redirect hop. Checksum URL stays original/direct.
        val mirrorSettings = preferences.downloadMirror.first()
        val mirrorOriginUrl = browserAssetUrl ?: resolvedUrl
        val mirrorUrl = DownloadMirror.buildMirrorUrl(mirrorOriginUrl, mirrorSettings)
        val primaryUrl = mirrorUrl ?: resolvedUrl
        val resolvedFallbackUrl = fallbackUrl?.trim()?.takeIf { it.isNotBlank() && it != primaryUrl }
            ?: if (mirrorUrl != null) resolvedUrl
            else releaseAssetUrl?.takeIf { it != primaryUrl }
            ?: requestedUrl.takeIf { it != primaryUrl }
        val downloadSource = DownloadMirror.sourceLabel(
            resolvedUrl,
            mirrorUrl,
            resolvedExpectedSha256,
            resolvedChecksumUrl
        )

        // Snapshot the version installed right now (before this download
        // installs) so Update history can tell install / update / downgrade
        // apart later, including GitHub Rock updating itself.
        val previousInstalled = expectedPackage?.takeIf(String::isNotBlank)
            ?.let { installedVersionSnapshot(it) }
        val existing = findExistingDownload(dao, resolvedAssetId, resolvedUrl, mirrorUrl, repositoryName)
        if (existing != null) {
            if (existing.status in ACTIVE_STATES && hasLiveDownloadWork(existing.id)) {
                return@withLock DownloadEnqueueResult.AlreadyActive
            }
            // An active row with no live WorkManager work is stuck forever
            // (work lost across an app update/force-stop, or a worker that
            // died before writing a terminal state): every Update tap used
            // to return AlreadyActive and download nothing. Fall through
            // and reschedule it below instead.
            val existingFile = existing.localPath?.let(::File)
            // A completed file at the same URL is only "already downloaded"
            // when it is the same release file. Stable URLs (direct APK
            // links, releases/latest/download/app.apk) serve a new version
            // at the identical URL; returning the old file there made such
            // updates impossible to download. A changed digest or release
            // name means supersede and re-download.
            val superseded = existing.status in TERMINAL_STATES && (
                // Branch archives, raw repository files and other stable
                // URLs have no immutable asset id, digest or release name.
                // Their bytes can change at the same URL, so an explicit
                // new download must fetch the current file instead of
                // returning the old completed copy forever.
                (resolvedAssetId == null && resolvedExpectedSha256 == null && releaseName.isNullOrBlank()) ||
                (resolvedExpectedSha256 != null &&
                    !resolvedExpectedSha256.equals(existing.sha256, ignoreCase = true) &&
                    !resolvedExpectedSha256.equals(existing.expectedSha256, ignoreCase = true)) ||
                    (!releaseName.isNullOrBlank() && !existing.releaseName.isNullOrBlank() &&
                        releaseName != existing.releaseName)
                )
            // A row blocked as a non-deliberate downgrade must be re-checked
            // when the user now deliberately chooses that same downgrade;
            // returning the blocked file as "already downloaded" would keep
            // it blocked forever. Re-queue it so the worker reassesses with
            // the deliberate intent recorded.
            val deliberateRequeue = deliberateDowngrade && !existing.deliberateDowngrade &&
                existing.installBlocked
            if (!superseded && !deliberateRequeue && existing.status in TERMINAL_STATES &&
                existingFile?.isFile == true && existingFile.length() > 0L
            ) {
                return@withLock DownloadEnqueueResult.AlreadyDownloaded(existing)
            }
            if (superseded || deliberateRequeue) deleteOwnedFile(existing.localPath)
            val resetProgress = superseded || deliberateRequeue ||
                existing.status == DownloadState.CANCELLED.wireValue ||
                (existing.status in TERMINAL_STATES && (existingFile == null || !existingFile.isFile || existingFile.length() <= 0L))
            val resumed = existing.copy(
                fileName = fileName,
                sourceUrl = primaryUrl,
                // A superseded row's fallback belongs to the old release and
                // would otherwise let the worker fetch the old APK unverified.
                fallbackUrl = resolvedFallbackUrl ?: if (superseded) null else existing.fallbackUrl,
                downloadSource = downloadSource,
                checksumUrl = resolvedChecksumUrl,
                localPath = if (resetProgress) null else existing.localPath,
                downloadedBytes = if (resetProgress) 0L else existing.downloadedBytes,
                totalBytes = if (resetProgress) 0L else existing.totalBytes,
                status = DownloadState.QUEUED.wireValue,
                // A superseded row must not keep the old release's digest: the
                // worker would compare the new APK against it and fail it.
                expectedSha256 = resolvedExpectedSha256 ?: if (superseded) null else existing.expectedSha256,
                checksumVerificationStatus = if (resolvedExpectedSha256 != null || superseded) {
                    initialVerificationStatus.wireValue
                } else existing.checksumVerificationStatus,
                checksumSource = if (resolvedExpectedSha256 != null || superseded) {
                    resolvedChecksumSource.wireValue
                } else existing.checksumSource,
                checksumVerifiedAt = null,
                sha256 = if (resetProgress) null else existing.sha256,
                installBlocked = false,
                signingReviewable = false,
                packageName = expectedPackage ?: existing.packageName,
                repositoryFullName = repositoryName ?: existing.repositoryFullName,
                releaseName = releaseName ?: existing.releaseName,
                releaseUrl = releaseUrl ?: existing.releaseUrl,
                assetId = resolvedAssetId ?: existing.assetId,
                deliberateDowngrade = deliberateDowngrade,
                // Exact notes for this release; a superseded row must not
                // keep the old release's notes.
                releaseNotes = releaseContext?.releaseNotes
                    ?: if (superseded) null else existing.releaseNotes,
                previousVersionName = previousInstalled?.first ?: existing.previousVersionName,
                previousVersionCode = previousInstalled?.second ?: existing.previousVersionCode,
                errorMessage = null
            )
            dao.upsert(resumed)
            schedule(resumed)
            return@withLock DownloadEnqueueResult.Queued
        }

        val queued = DownloadEntity(
            fileName = fileName,
            sourceUrl = primaryUrl,
            fallbackUrl = resolvedFallbackUrl,
            checksumUrl = resolvedChecksumUrl,
            downloadSource = downloadSource,
            status = DownloadState.QUEUED.wireValue,
            expectedSha256 = resolvedExpectedSha256,
            checksumVerificationStatus = initialVerificationStatus.wireValue,
            checksumSource = resolvedChecksumSource.wireValue,
            packageName = expectedPackage,
            repositoryFullName = repositoryName,
            releaseName = releaseName,
            releaseUrl = releaseUrl,
            assetId = resolvedAssetId,
            deliberateDowngrade = deliberateDowngrade,
            releaseNotes = releaseContext?.releaseNotes,
            previousVersionName = previousInstalled?.first,
            previousVersionCode = previousInstalled?.second
        )
        val id = dao.upsert(queued)
        schedule(queued.copy(id = id))
        DownloadEnqueueResult.Queued
    }

    suspend fun downloadAgain(download: DownloadEntity) {
        cancelJob(download.id)
        deleteOwnedFile(download.localPath)
        val queued = download.copy(
            localPath = null,
            totalBytes = 0,
            downloadedBytes = 0,
            sha256 = null,
            checksumVerificationStatus = if (download.expectedSha256 != null || download.checksumUrl != null) {
                ChecksumVerificationStatus.PENDING.wireValue
            } else ChecksumVerificationStatus.UNAVAILABLE.wireValue,
            checksumVerifiedAt = null,
            signingDriftStatus = "unavailable",
            signingWarning = null,
            installBlocked = false,
            signingReviewable = false,
            status = DownloadState.QUEUED.wireValue,
            speedBytesPerSecond = 0,
            etaSeconds = null,
            errorMessage = null
        )
        dao.upsert(queued)
        schedule(queued)
    }

    /**
     * Active rows whose WorkManager job is gone (force-stop, app update,
     * OEM battery kill, scheduling failure) otherwise stay DOWNLOADING
     * forever and Resume rejects active states. Mark them PAUSED so the
     * user can resume from the partial file. Checked twice with a short
     * delay so a just-enqueued download is never mistaken for stuck.
     */
    suspend fun reconcileStuckDownloads() {
        val items = runCatching { dao.observeAll().first() }.getOrDefault(emptyList())
        items.filter { it.status in ACTIVE_STATES }.forEach { download ->
            if (hasLiveDownloadWork(download.id)) return@forEach
            kotlinx.coroutines.delay(1_500)
            if (hasLiveDownloadWork(download.id)) return@forEach
            val partial = partialFile(download)
            val downloaded = partial.takeIf(File::isFile)?.length() ?: download.downloadedBytes
            dao.updateProgress(
                download.id, DownloadState.PAUSED.wireValue, downloaded,
                download.totalBytes,
                partial.takeIf(File::isFile)?.absolutePath ?: download.localPath,
                download.sha256, 0, null,
                "Download was interrupted. Tap Resume to continue."
            )
        }
    }

    suspend fun pause(download: DownloadEntity) {
        // Verifying/finalizing is deliberately not pausable: pausing there
        // used to delete the fully downloaded file and leave no partial to
        // resume. It finishes quickly, then the completed file can be removed.
        if (download.status == DownloadState.VERIFYING.wireValue) return
        if (download.status !in ACTIVE_STATES) return
        // Persist PAUSED first: guarded worker updates can then no longer overwrite
        // it while WorkManager cancellation is still in flight.
        dao.updateStatus(download.id, DownloadState.PAUSED.wireValue, null)
        cancelJob(download.id)
        val partial = partialFile(download)
        val downloaded = partial.takeIf(File::isFile)?.length() ?: download.downloadedBytes
        dao.updateProgress(download.id, DownloadState.PAUSED.wireValue, downloaded,
            download.totalBytes, partial.takeIf(File::isFile)?.absolutePath ?: download.localPath,
            download.sha256, 0, null, null)
    }

    suspend fun resume(download: DownloadEntity) {
        if (download.status !in RESUMABLE_STATES) return
        val queued = download.copy(status = DownloadState.QUEUED.wireValue, errorMessage = null)
        dao.upsert(queued)
        schedule(queued)
    }

    suspend fun cancel(download: DownloadEntity) {
        if (download.status !in ACTIVE_STATES && download.status != DownloadState.PAUSED.wireValue) return
        dao.updateStatus(download.id, DownloadState.CANCELLED.wireValue, null)
        cancelJob(download.id)
        deleteOwnedFile(download.localPath)
        deleteOwnedFile(partialFile(download).absolutePath)
        dao.updateProgress(download.id, DownloadState.CANCELLED.wireValue, 0, 0, null, null, 0, null, null)
    }

    /**
     * Remove one download completely: cancel any live transfer first, then
     * delete its record and both the finished and partial local files.
     */
    suspend fun delete(download: DownloadEntity) {
        cancelJob(download.id)
        dao.delete(download.id)
        deleteOwnedFile(download.localPath)
        deleteOwnedFile(partialFile(download).absolutePath)
    }

    suspend fun inspectApk(file: File): Result<ApkInspection> = withContext(Dispatchers.IO) {
        runCatching {
            val firstPass = inspectApk(applicationContext, file)
            val previous = dao.latestCompletedForPackage(firstPass.packageName)
            inspectApk(applicationContext, file, expectedPackage = firstPass.packageName,
                previousVersionCode = previous?.versionCode,
                previousPermissions = previous?.permissions?.split("\n")?.filter(String::isNotBlank).orEmpty(),
                previousCertificateSha256 = previous?.certificateSha256)
        }
    }

    suspend fun recoverInvalidCompletedDownloads(items: List<DownloadEntity>) {
        items.filter { it.status == DownloadState.COMPLETED.wireValue || it.status == DownloadState.INSTALLABLE.wireValue }
            .forEach { download ->
                val file = download.localPath?.let(::File)
                val valid = file?.takeIf(File::isFile)?.let { candidate ->
                    if (download.isApkDownload()) {
                        withContext(Dispatchers.IO) { runCatching { inspectApk(applicationContext, candidate) }.isSuccess }
                    } else candidate.length() > 0L
                } == true
                if (!valid) downloadAgain(download)
            }
    }

    suspend fun updateProgress(
        id: Long,
        state: DownloadState,
        downloaded: Long,
        total: Long,
        path: String?,
        sha: String?,
        speedBytesPerSecond: Long = 0,
        etaSeconds: Long? = null,
        errorMessage: String? = null
    ): Int = dao.updateWorkerProgress(id, state.wireValue, downloaded, total, path, sha,
        speedBytesPerSecond.coerceAtLeast(0), etaSeconds?.coerceAtLeast(0), errorMessage)

    suspend fun updateSecurity(
        id: Long, packageName: String, versionCode: Long, versionName: String?, minSdk: Int, targetSdk: Int,
        permissions: String, certificateSha256: String?, signatureSchemes: String, architectures: String,
        securityRisk: String, securityReasons: String
    ) = dao.updateSecurity(id, packageName, versionCode, versionName, minSdk, targetSdk, permissions,
        certificateSha256, signatureSchemes, architectures, securityRisk, securityReasons)

    suspend fun latestCompletedForPackage(packageName: String): DownloadEntity? = dao.latestCompletedForPackage(packageName)

    suspend fun recordChecksumVerification(id: Long, result: ChecksumVerificationResult) {
        dao.updateChecksumVerification(
            id = id,
            expectedSha256 = result.expectedSha256,
            calculatedSha256 = result.calculatedSha256,
            status = result.status.wireValue,
            source = result.source.wireValue,
            verifiedAt = if (result.isVerified) System.currentTimeMillis() else null
        )
    }

    suspend fun recordSigningAssessment(id: Long, assessment: SigningAssessment) {
        dao.updateSigningDrift(
            id = id,
            status = assessment.status.wireValue,
            trustedCertificateSha256 = assessment.trustedCertificateSha256,
            warning = assessment.warning,
            installBlocked = assessment.isBlocked,
            reviewable = assessment.canBeApprovedByUser
        )
    }

    /** Trusted cert for [packageName] from tracked apps, if established. */
    suspend fun trustedCertificateFor(packageName: String): String? =
        trackedAppDao.findByPackageName(packageName)?.trustedCertificateSha256
            ?.let(::normaliseCertificateSha256)

    /**
     * Records [certificateSha256] as trusted for the tracked app owning
     * [packageName] (no-op when the app is not tracked; the download row
     * still carries the assessment). Previous trusted certs are kept in the
     * history so later lineage checks can recognise rotations back.
     */
    suspend fun establishTrust(packageName: String, certificateSha256: String, source: String) {
        val normalised = normaliseCertificateSha256(certificateSha256) ?: return
        val tracked = trackedAppDao.findByPackageName(packageName) ?: return
        if (tracked.trustedCertificateSha256 == normalised) return
        val history = (listOfNotNull(tracked.trustedCertificateSha256) +
            tracked.trustedCertificateHistory.orEmpty().split("\n"))
            .mapNotNull(::normaliseCertificateSha256)
            .filter { it != normalised }.distinct()
        trackedAppDao.updateTrustedCertificate(
            id = tracked.id,
            certificateSha256 = normalised,
            history = history.takeIf { it.isNotEmpty() }?.joinToString("\n"),
            establishedAt = System.currentTimeMillis(),
            source = source
        )
    }

    /**
     * Explicit user approval after reviewing a signing change. Only
     * reviewable blocks can be approved; hard blocks (package mismatch,
     * non-deliberate downgrade, checksum failure) stay blocked. A deliberate
     * downgrade with a matching certificate is reviewable; approving it
     * makes the APK installable, and the installer pre-check still refuses
     * until the newer app is uninstalled. On approval the downloaded
     * certificate becomes trusted and the APK becomes installable again.
     */
    suspend fun approveSigningChange(download: DownloadEntity): Boolean {
        val current = dao.findById(download.id) ?: return false
        if (!current.installBlocked || !current.signingReviewable) return false
        if (current.checksumVerificationStatus == ChecksumVerificationStatus.FAILED.wireValue) return false
        val packageName = current.packageName ?: return false
        val certificate = current.certificateSha256?.let(::normaliseCertificateSha256) ?: return false
        establishTrust(packageName, certificate, "user_approved")
        dao.updateSigningDrift(
            id = current.id,
            status = "match",
            trustedCertificateSha256 = certificate,
            warning = null,
            installBlocked = false,
            reviewable = false
        )
        val file = current.localPath?.let(::File)
        if (file?.isFile == true && current.isApkDownload()) {
            dao.updateStatus(current.id, DownloadState.INSTALLABLE.wireValue, null)
        }
        return true
    }

    /** Best-effort export of completed APKs to Download/GitHubRock when enabled by user preference. */
    suspend fun exportApkIfConfigured(file: File, displayName: String) {
        val folderUri = preferences.downloadsExportFolderUri.first()
        if (folderUri.isNullOrBlank() && !preferences.downloadsSaveToPublicFolder.first()) return
        withContext(Dispatchers.IO) {
            val exporter = com.sayanthrock.githubrock.core.util.PublicDownloadExporter
            val result = if (!folderUri.isNullOrBlank()) {
                exporter.exportToTreeFolder(
                    context = applicationContext,
                    treeUri = android.net.Uri.parse(folderUri),
                    sourceFile = file,
                    displayName = displayName
                )
            } else {
                exporter.exportToDownloads(
                    context = applicationContext,
                    sourceFile = file,
                    displayName = displayName
                )
            }
            if (result.isFailure && !folderUri.isNullOrBlank()) {
                // Chosen folder may have been deleted or permission revoked:
                // fall back to the default Download/GitHubRock export.
                exporter.exportToDownloads(
                    context = applicationContext,
                    sourceFile = file,
                    displayName = displayName
                ).onFailure { error ->
                    android.util.Log.w("DownloadRepository", "Failed to export $displayName to Downloads", error)
                }
            } else {
                result.onFailure { error ->
                    android.util.Log.w("DownloadRepository", "Failed to export $displayName to Downloads", error)
                }
            }
        }
    }

    private suspend fun hasLiveDownloadWork(id: Long): Boolean = runCatching {
        val infos = WorkManager.getInstance(applicationContext)
            .getWorkInfosForUniqueWorkFlow(DownloadWorker.workName(id)).first()
        hasLiveDownloadWork(infos.map { it.state })
    }.getOrDefault(true) // On doubt, do not double-schedule.

    /**
     * Hands the transfer to [DownloadWorker] through WorkManager: the download keeps
     * running in the background with a progress notification, resumes with an HTTP
     * Range request from the partial file, tries the fallback (mirror) URL when the
     * primary source fails, and retries automatically with backoff.
     */
    private suspend fun schedule(download: DownloadEntity) {
        // Third candidate for GitHub release assets: when a mirror is primary
        // and the public browser URL is the fallback, a private repository
        // still needs the authenticated api.github.com asset URL. Derive it
        // from the persisted asset id + repository so retries keep it too.
        // Only for github.com fallbacks, never for forge (Codeberg/Gitea)
        // assets whose ids belong to another host.
        val apiFallbackUrl = gitHubApiAssetFallbackUrl(
            download.assetId, download.repositoryFullName, download.sourceUrl, download.fallbackUrl
        )
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(
                workDataOf(
                    DownloadWorker.KEY_ID to download.id,
                    DownloadWorker.KEY_URL to download.sourceUrl,
                    DownloadWorker.KEY_FALLBACK_URL to download.fallbackUrl,
                    DownloadWorker.KEY_API_FALLBACK_URL to apiFallbackUrl,
                    DownloadWorker.KEY_NAME to download.fileName,
                    DownloadWorker.KEY_SHA256 to download.expectedSha256,
                    DownloadWorker.KEY_CHECKSUM_SOURCE to download.checksumSource,
                    DownloadWorker.KEY_CHECKSUM_URL to download.checksumUrl,
                    DownloadWorker.KEY_PARTIAL_PATH to download.localPath?.takeIf { it.endsWith(".part") },
                    DownloadWorker.KEY_EXPECTED_TOTAL to download.totalBytes,
                    DownloadWorker.KEY_EXPECTED_PACKAGE to download.packageName,
                    DownloadWorker.KEY_DELIBERATE_DOWNGRADE to download.deliberateDowngrade
                )
            )
            .setConstraints(
                Constraints.Builder().setRequiredNetworkType(downloadNetworkType(preferences.downloadsWifiOnly.first())).build()
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.LINEAR, 15, java.util.concurrent.TimeUnit.SECONDS)
            .addTag(DOWNLOAD_WORK_TAG)
            .build()
        WorkManager.getInstance(applicationContext)
            .enqueueUniqueWork(DownloadWorker.workName(download.id), ExistingWorkPolicy.REPLACE, request)
    }

    private fun partialFile(download: DownloadEntity): File =
        File(downloadsDirectory, "${download.id}-${download.fileName.safeFileName()}.part")

    private fun installedVersionSnapshot(packageName: String): Pair<String?, Long?>? =
        runCatching {
            val pm = applicationContext.packageManager
            val info = if (android.os.Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(packageName, android.content.pm.PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION") pm.getPackageInfo(packageName, 0)
            }
            val code = if (android.os.Build.VERSION.SDK_INT >= 28) {
                info.longVersionCode
            } else {
                @Suppress("DEPRECATION") info.versionCode.toLong()
            }
            info.versionName to code
        }.getOrNull()

    private suspend fun resolveReleaseContext(
        sourceUrl: String,
        fileName: String,
        repositoryFullName: String?,
        assetId: Long?
    ): ResolvedReleaseAsset? = withContext(Dispatchers.IO) {
        runCatching {
            val release = releaseFromDownloadUrl(sourceUrl, repositoryFullName, assetId) ?: return@runCatching null
            val target = release.assets.firstOrNull { asset ->
                (assetId != null && asset.id == assetId) ||
                    asset.name == fileName ||
                    asset.downloadUrl == sourceUrl ||
                    asset.browserDownloadUrl == sourceUrl
            } ?: return@runCatching null
            // SHA-256 checksum files verify every release asset type (APK,
            // AAB, ZIP, tar.gz, ...), not only packages. A checksum asset
            // itself is never verified against another checksum asset.
            val checksumUrl = if (!ReleaseChecksumResolver.isSha256Asset(target.name)) {
                ReleaseChecksumResolver.findFor(target, release.assets)?.browserDownloadUrl?.takeIf(String::isNotBlank)
            } else null
            ResolvedReleaseAsset(
                asset = target,
                checksumUrl = checksumUrl,
                releaseNotes = release.body?.takeIf(String::isNotBlank),
                releaseTag = release.tagName.takeIf(String::isNotBlank),
                releaseUrl = release.htmlUrl?.takeIf(String::isNotBlank)
            )
        }.getOrNull()
    }

    private fun releaseFromDownloadUrl(sourceUrl: String, repositoryFullName: String?, assetId: Long?): Release? {
        return when (val lookup = parseGitHubReleaseLookup(sourceUrl, repositoryFullName, assetId)) {
            is GitHubReleaseLookup.ByTag -> {
                val tag = tagSegment(lookup.tag)
                fetchRelease("https://api.github.com/repos/${lookup.owner}/${lookup.repo}/releases/tags/$tag")
            }
            is GitHubReleaseLookup.ByAsset -> {
                val request = Request.Builder()
                    .url("https://api.github.com/repos/${lookup.owner}/${lookup.repo}/releases?per_page=100")
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "GitHub-Rock/1.0")
                    .build()
                releaseLookupClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return null
                    val body = response.body?.string() ?: return null
                    val releases = json.decodeFromString<List<Release>>(body)
                    releases.firstOrNull { release ->
                        release.assets.any { it.id == assetId || it.downloadUrl == sourceUrl }
                    }
                }
            }
            null -> null
        }
    }

    private fun fetchRelease(url: String): Release? {
        val request = Request.Builder().url(url).header("Accept", "application/vnd.github+json").header("User-Agent", "GitHub-Rock/1.0").build()
        releaseLookupClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) return null
            return json.decodeFromString<Release>(response.body?.string() ?: return null)
        }
    }

    private fun tagSegment(tag: String): String = java.net.URLEncoder.encode(tag, Charsets.UTF_8.name()).replace("+", "%20")
    private fun cancelJob(id: Long) {
        WorkManager.getInstance(applicationContext).cancelUniqueWork(DownloadWorker.workName(id))
    }
    private fun deleteOwnedFile(path: String?) { path?.let(::File)?.takeIf { it.parentFile?.canonicalFile == downloadsDirectory.canonicalFile }?.delete() }
    private fun DownloadEntity.isApkDownload(): Boolean = fileName.endsWith(".apk", ignoreCase = true)
    private fun String.safeFileName(): String = replace(Regex("[^A-Za-z0-9._-]"), "_")
    private fun isPublicGitHubReleaseUrl(url: String): Boolean = runCatching { val uri = URI(url); uri.host.equals("github.com", true) && uri.path?.contains("/releases/download/", true) == true }.getOrDefault(false)

    companion object {
        const val DOWNLOAD_WORK_TAG = "github-rock-downloads"
        private val ACTIVE_STATES = setOf(
            DownloadState.QUEUED.wireValue,
            DownloadState.DOWNLOADING.wireValue,
            DownloadState.RETRYING.wireValue,
            DownloadState.VERIFYING.wireValue
        )
        private val RESUMABLE_STATES = setOf(DownloadState.PAUSED.wireValue, DownloadState.FAILED.wireValue, DownloadState.CANCELLED.wireValue)
        private val TERMINAL_STATES = setOf(DownloadState.COMPLETED.wireValue, DownloadState.INSTALLABLE.wireValue)
    }
}

internal data class ResolvedReleaseAsset(
    val asset: ReleaseAsset,
    val checksumUrl: String?,
    val releaseNotes: String? = null,
    val releaseTag: String? = null,
    val releaseUrl: String? = null
)

internal sealed interface GitHubReleaseLookup {
    data class ByTag(val owner: String, val repo: String, val tag: String) : GitHubReleaseLookup
    data class ByAsset(val owner: String, val repo: String) : GitHubReleaseLookup
}

/**
 * Resolves the SHA-256 expectation for a queued download: caller-supplied
 * checksums take precedence, and otherwise GitHub's `ReleaseAsset.digest`
 * (`sha256:...`) is used automatically when valid.
 */
internal fun resolveExpectedSha256(explicitSha256: String?, assetDigest: String?): String? {
    val parsedExplicit = ChecksumVerifier.parseGitHubSha256Digest(explicitSha256)
    if (parsedExplicit != null) return parsedExplicit
    val trimmedExplicit = explicitSha256?.trim()?.takeIf(String::isNotBlank)
    if (trimmedExplicit != null) return trimmedExplicit
    return ChecksumVerifier.parseGitHubSha256Digest(assetDigest)
}

internal fun parseGitHubReleaseLookup(
    sourceUrl: String,
    repositoryFullName: String?,
    assetId: Long?
): GitHubReleaseLookup? {
    val uri = runCatching { URI(sourceUrl) }.getOrNull() ?: return null
    val host = uri.host?.lowercase().orEmpty()
    val isGitHubDownloadHost = host == "github.com" ||
        host == "api.github.com" ||
        host.endsWith(".githubusercontent.com")
    if (!isGitHubDownloadHost) return null

    val path = uri.path.orEmpty()
    val segments = path.split('/').filter(String::isNotBlank)
    val repoIndex = segments.indexOf("repos")
    val repositoryName = repositoryFullName?.trim()?.takeIf(String::isNotBlank)
    val isWebReleasePath = host == "github.com" &&
        segments.size >= 4 &&
        segments[2].equals("releases", ignoreCase = true)

    val owner = when {
        repoIndex >= 0 && segments.size > repoIndex + 2 -> segments[repoIndex + 1]
        isWebReleasePath -> segments[0]
        repositoryName != null -> repositoryName.substringBefore('/')
        else -> null
    }
    val repo = when {
        repoIndex >= 0 && segments.size > repoIndex + 2 -> segments[repoIndex + 2]
        isWebReleasePath -> segments[1]
        repositoryName != null -> repositoryName.substringAfter('/', "")
        else -> null
    }
    if (owner.isNullOrBlank() || repo.isNullOrBlank()) return null

    val tagIndex = segments.indexOf("download")
    if (tagIndex >= 0 && segments.size > tagIndex + 1) {
        return GitHubReleaseLookup.ByTag(owner, repo, segments[tagIndex + 1])
    }
    if (assetId != null || path.contains("/releases/assets/")) {
        return GitHubReleaseLookup.ByAsset(owner, repo)
    }
    return null
}

internal suspend fun findExistingDownload(
    dao: DownloadDao, resolvedAssetId: Long?, resolvedUrl: String, mirrorUrl: String? = null,
    repositoryFullName: String? = null
): DownloadEntity? {
    // Asset IDs are only unique per host: GitHub, Codeberg, GitLab and
    // self-hosted forges share this column, and small forge IDs collide.
    // An asset-ID match from a different repository is a different app's
    // download and must never be returned (or overwritten) here.
    val byAsset = resolvedAssetId?.let { dao.findAllByAssetId(it) }.orEmpty()
    // The same owner/repo on another forge host (e.g. Gitea vs GitHub) is a
    // different repository, so the name match must also agree on the host.
    // Mirror rows keep the mirror host in sourceUrl, so fallbackUrl is checked too.
    // api.github.com serves the same assets as github.com; the port distinguishes self-hosted instances.
    fun forgeOf(url: String?): String? {
        val uri = url?.let { runCatching { URI(it) }.getOrNull() } ?: return null
        val host = uri.host?.lowercase() ?: return null
        val canonicalHost = if (host == "api.github.com") "github.com" else host
        return if (uri.port == -1) canonicalHost else "$canonicalHost:${uri.port}"
    }
    val requestForge = forgeOf(resolvedUrl)
    val scoped = byAsset.firstOrNull { existing ->
        val hostMatches = requestForge != null &&
            (requestForge == forgeOf(existing.sourceUrl) || requestForge == forgeOf(existing.fallbackUrl))
        // Missing repository metadata on either side cannot disprove ownership,
        // but the forge host must still agree.
        val repoMatches = repositoryFullName == null || existing.repositoryFullName == null ||
            existing.repositoryFullName.equals(repositoryFullName, ignoreCase = true)
        (hostMatches && repoMatches) || existing.sourceUrl == resolvedUrl || existing.sourceUrl == mirrorUrl
    }
    return scoped
        ?: dao.findBySourceUrl(resolvedUrl)
        ?: mirrorUrl?.let { dao.findBySourceUrl(it) }
}


/** True while WorkManager still owns the transfer (queued, running, or blocked). */
internal fun hasLiveDownloadWork(states: Collection<WorkInfo.State>): Boolean =
    states.any {
        it == WorkInfo.State.ENQUEUED || it == WorkInfo.State.RUNNING ||
            it == WorkInfo.State.BLOCKED
    }

/** Wi-Fi-only downloads wait for an unmetered network; otherwise any connection works. */
internal fun downloadNetworkType(wifiOnly: Boolean): NetworkType =
    if (wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED

/**
 * Authenticated GitHub API asset URL as a download fallback candidate.
 * Derived whenever a candidate URL is on github.com/api.github.com —
 * including the common no-mirror case where the browser URL is primary
 * and there is no fallback (private repositories 404 on the browser URL
 * and need this candidate). Forge/mirror-only downloads get null: their
 * asset ids belong to another host.
 */
internal fun gitHubApiAssetFallbackUrl(
    assetId: Long?,
    repositoryFullName: String?,
    sourceUrl: String?,
    fallbackUrl: String?
): String? {
    val id = assetId?.takeIf { it > 0L } ?: return null
    val repo = repositoryFullName?.trim()
        ?.takeIf { it.matches(Regex("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+")) } ?: return null
    val hosts = listOfNotNull(sourceUrl, fallbackUrl).mapNotNull {
        runCatching { java.net.URI(it).host?.lowercase() }.getOrNull()
    }
    if (hosts.none { it == "github.com" || it == "api.github.com" }) return null
    return "https://api.github.com/repos/$repo/releases/assets/$id"
        .takeIf { it != sourceUrl && it != fallbackUrl }
}
