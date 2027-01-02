package com.sayanthrock.githubrock.download

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.FileProvider
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.download.ForgeDownloadTag
import com.sayanthrock.githubrock.core.forge.ForgeAuth
import com.sayanthrock.githubrock.core.forge.ForgeCredentialStore
import com.sayanthrock.githubrock.core.forge.ForgeHosts
import com.sayanthrock.githubrock.core.security.ApkSigningInspector
import com.sayanthrock.githubrock.core.security.AssetDigest
import com.sayanthrock.githubrock.core.security.ChecksumSource
import com.sayanthrock.githubrock.core.security.ChecksumVerificationResult
import com.sayanthrock.githubrock.core.security.ChecksumVerificationStatus
import com.sayanthrock.githubrock.core.security.InstallDecision
import com.sayanthrock.githubrock.core.security.SigningDriftPolicy
import com.sayanthrock.githubrock.core.security.SigningDriftStatus
import com.sayanthrock.githubrock.core.util.ChecksumVerifier
import com.sayanthrock.githubrock.core.util.ReleaseChecksumResolver
import com.sayanthrock.githubrock.core.util.inspectApk
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.notifications.NotificationPermission
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import javax.inject.Named
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import okhttp3.OkHttpClient
import okhttp3.Response

/** Single download engine for GitHub release assets and Actions artifacts. */
@HiltWorker
class DownloadWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    @Named("downloadClient") private val client: OkHttpClient,
    private val repository: DownloadRepository,
    private val forgeCredentials: ForgeCredentialStore
) : CoroutineWorker(context, params) {

    override suspend fun getForegroundInfo(): ForegroundInfo {
        val id = inputData.getLong(KEY_ID, -1)
        val name = inputData.getString(KEY_NAME)?.safeFileName()?.takeIf(String::isNotBlank) ?: "download"
        return downloadForegroundInfo(id, name, 0L, 0L)
    }

    override suspend fun doWork(): Result {
        val id = inputData.getLong(KEY_ID, -1)
        val url = inputData.getString(KEY_URL)?.trim()?.takeIf(String::isNotBlank) ?: return Result.failure()
        val fallbackUrl = inputData.getString(KEY_FALLBACK_URL)?.trim()?.takeIf(String::isNotBlank)
        val apiFallbackUrl = inputData.getString(KEY_API_FALLBACK_URL)?.trim()?.takeIf(String::isNotBlank)
        val checksumUrl = inputData.getString(KEY_CHECKSUM_URL)?.trim()?.takeIf(String::isNotBlank)
        val name = inputData.getString(KEY_NAME)?.safeFileName()?.takeIf(String::isNotBlank) ?: return Result.failure()
        // Total size recorded when this download was paused/queued. A resume
        // whose Content-Range total differs means the file changed on the
        // server (stable URLs serve new builds), so appending would mix
        // bytes from two different files.
        val expectedTotal = inputData.getLong(KEY_EXPECTED_TOTAL, 0L)
        // Strictly parse the published digest (`sha256:<hex>` or bare hex).
        // An unparseable digest is treated as unavailable, never as verified.
        var expectedSha = AssetDigest.parse(inputData.getString(KEY_SHA256))
        var checksumSource = ChecksumSource.fromWire(inputData.getString(KEY_CHECKSUM_SOURCE))
        if (expectedSha != null && checksumSource == ChecksumSource.NONE) {
            checksumSource = ChecksumSource.CALLER_SUPPLIED
        }
        val expectedPackage = inputData.getString(KEY_EXPECTED_PACKAGE)?.takeIf(String::isNotBlank)
        val deliberateDowngrade = inputData.getBoolean(KEY_DELIBERATE_DOWNGRADE, false)
        val directory = File(applicationContext.filesDir, "downloads").apply { mkdirs() }
        val resumedPath = inputData.getString(KEY_PARTIAL_PATH)?.let(::File)
            ?.takeIf { it.canonicalFile.parentFile == directory.canonicalFile && it.name.endsWith(".part") }
        val partial = resumedPath ?: File(directory, "$id-$name.part")
        val final = File(directory, "$id-$name")
        var knownTotal = 0L

        runCatching { setForeground(downloadForegroundInfo(id, name, 0L, 0L)) }

        return try {
            // Checksum lookup must never gate the binary transfer. A valid release
            // APK/AAB starts downloading immediately using the selected asset URL.
            var existing = partial.takeIf(File::exists)?.length() ?: 0L
            // Publish a live DOWNLOADING state immediately (Komi #1479/#1453):
            // a slow first byte must read as waiting for the server, not as a
            // stuck 0 B download with no state change.
            repository.updateProgress(id, DownloadState.DOWNLOADING, existing, 0L, partial.absolutePath, expectedSha, 0L, null, null)
            runCatching { setForeground(downloadForegroundInfo(id, name, existing, 0L, waitingForServer = true)) }
            var resolvedResponse: Response? = null
            var restarted = false
            var alreadyComplete = false

            while (true) {
                resolvedResponse?.close()
                val attempt = executeDownloadWithFallback(url, fallbackUrl, apiFallbackUrl, existing, isPackageAsset(name), name)
                resolvedResponse = attempt
                when {
                    attempt.code == 416 && existing > 0L -> {
                        // 416 with Content-Range: bytes */total where total
                        // equals the partial length means the partial is
                        // already complete: verify/finalize it instead of
                        // deleting and re-downloading the whole file.
                        val total = attempt.header("Content-Range")
                            ?.substringAfter("*/")?.trim()?.toLongOrNull()
                        attempt.close(); resolvedResponse = null
                        if (total != null && total == existing) {
                            alreadyComplete = true; knownTotal = total; break
                        }
                        if (restarted) error("Download server rejected resume range")
                        partial.delete(); existing = 0L; restarted = true
                    }
                    attempt.code == 206 && existing > 0L -> {
                        val range = attempt.header("Content-Range")?.let(::parseContentRange)
                        if (range == null || !isValidResumeRange(range.first, range.second, range.third, existing, expectedTotal)) {
                            attempt.close(); resolvedResponse = null; partial.delete(); existing = 0L
                            if (restarted) error("Server returned an invalid byte range")
                            restarted = true
                        } else break
                    }
                    attempt.code == 200 -> {
                        // Mirror/CDN ignored Range and sent the whole file.
                        // Use this body from byte zero (copy truncates the
                        // partial) instead of closing a good response,
                        // deleting the partial and re-requesting, which
                        // restarted large downloads and could then fail.
                        existing = 0L
                        break
                    }
                    attempt.isSuccessful -> {
                        if (existing > 0L) {
                            attempt.close(); resolvedResponse = null; partial.delete(); existing = 0L
                            if (restarted) error("Unexpected response while resuming download")
                            restarted = true; continue
                        }
                        break
                    }
                    else -> break
                }
            }

            val finalResponse = if (alreadyComplete) null
                else resolvedResponse ?: error("Download response unavailable")
            finalResponse?.use { result ->
                if (!result.isSuccessful) {
                    val message = "Download failed: HTTP ${result.code}"
                    if (isRetryableHttpStatus(result.code)) error(message)
                    else throw NonRetryableDownloadException(message)
                }
                val body = result.body ?: error("Empty download response")
                if (isEmptyPackageResponse(result.code, body.contentLength(), isPackageAsset(name))) {
                    error("Server returned an empty file (0 B). Try again or pick another release asset.")
                }
                val contentType = body.contentType()?.toString()?.lowercase().orEmpty()
                if (isUnexpectedTextResponse(name, contentType)) {
                    error("GitHub returned a non-binary response ($contentType)")
                }
                // text/plain is NOT rejected for APKs: several forges/CDNs
                // serve real APK binaries with that content type, and
                // rejecting it failed every such download. The package
                // parser inspection after transfer is the real validity
                // gate; HTML/JSON above are still error pages, never APKs.

                val append = existing > 0L && result.code == 206
                val range = if (append) result.header("Content-Range")?.let(::parseContentRange) else null
                if (append && (range == null || range.first != existing)) error("Invalid resume range")
                if (!append && partial.exists()) partial.delete()

                val startingBytes = if (append) existing else 0L
                knownTotal = when {
                    range != null -> range.third
                    body.contentLength() >= 0L -> startingBytes + body.contentLength()
                    else -> 0L
                }
                repository.updateProgress(id, DownloadState.DOWNLOADING, startingBytes, knownTotal, partial.absolutePath, expectedSha)
                runCatching { setForeground(downloadForegroundInfo(id, name, startingBytes, knownTotal)) }
                copyResponseWithProgress(id, name, body.byteStream(), partial, append, startingBytes, knownTotal, expectedSha)
            }

            currentCoroutineContext().ensureActive()
            if (knownTotal > 0L && partial.length() != knownTotal) {
                error("Download size mismatch: ${partial.length()} of $knownTotal bytes")
            }

            // Fetch optional verification metadata only after the binary is safely
            // present. Failure here leaves the downloaded file intact and unverified.
            if (expectedSha == null && checksumUrl != null && !ReleaseChecksumResolver.isSha256Asset(name)) {
                expectedSha = AssetDigest.parse(
                    ReleaseChecksumFetcher.tryFetch(
                        // Optional metadata: bound it so a hung checksum
                        // host cannot stall a completed download (the
                        // download client itself has no call timeout).
                        client.newBuilder()
                            .callTimeout(30, java.util.concurrent.TimeUnit.SECONDS)
                            .build(),
                        checksumUrl, name
                    )
                )
                if (expectedSha != null) checksumSource = ChecksumSource.RELEASE_CHECKSUM_FILE
            }

            repository.updateProgress(id, DownloadState.VERIFYING, partial.length(), knownTotal, partial.absolutePath, expectedSha)
            repository.recordChecksumVerification(
                id,
                ChecksumVerificationResult(
                    ChecksumVerificationStatus.VERIFYING, expectedSha, null, checksumSource
                )
            )
            runCatching { setForeground(verifyingForegroundInfo(id, name, 0)) }
            var lastVerifyPercent = -1
            val verification = AssetDigest.verifyWithProgress(partial, expectedSha, checksumSource) { percent ->
                // Verification progress: throttled foreground updates while hashing.
                if (percent / 5 != lastVerifyPercent / 5 || percent == 100) {
                    lastVerifyPercent = percent
                    runCatching { setForeground(verifyingForegroundInfo(id, name, percent)) }
                }
            }
            repository.recordChecksumVerification(id, verification)
            val sha = verification.calculatedSha256
                ?: error(verification.failureReason ?: "SHA-256 could not be calculated")
            if (verification.status == ChecksumVerificationStatus.FAILED) {
                // Corrupt/tampered bytes must never reach the installer. The
                // partial is deleted so the automatic retry re-downloads from
                // scratch instead of resuming corrupt data; a user-paused
                // partial is untouched because this only runs on a complete file.
                partial.delete()
                error(verification.failureReason ?: "SHA-256 verification failed")
            }
            // UNAVAILABLE (no trusted digest published) proceeds unverified and
            // is labelled as such everywhere; it is never claimed verified.

            var signingBlocked = false
            var downloadedPackage: String? = null
            var signingBlockReason: String? = null

            if (name.endsWith(".apk", ignoreCase = true)) {
                val previous = expectedPackage?.let { repository.latestCompletedForPackage(it) }
                val inspection = inspectApk(
                    context = applicationContext,
                    file = partial,
                    expectedPackage = expectedPackage,
                    previousVersionCode = previous?.versionCode,
                    previousPermissions = previous?.permissions?.split("\n")?.filter(String::isNotBlank).orEmpty(),
                    previousCertificateSha256 = previous?.certificateSha256
                )
                downloadedPackage = inspection.packageName.takeIf(String::isNotBlank)
                repository.updateSecurity(
                    id = id,
                    packageName = inspection.packageName,
                    versionCode = inspection.versionCode,
                    versionName = inspection.versionName,
                    minSdk = inspection.minSdk,
                    targetSdk = inspection.targetSdk,
                    permissions = inspection.permissions.joinToString("\n"),
                    certificateSha256 = inspection.certificateSha256,
                    signatureSchemes = inspection.signatureSchemes.joinToString(","),
                    architectures = inspection.architectures.joinToString(","),
                    securityRisk = if (inspection.riskReasons.isEmpty()) "low" else "review",
                    securityReasons = inspection.riskReasons.joinToString("\n")
                )

                // Signing-drift gate: compare against the trusted certificate
                // (tracked apps), the installed app, and the previous download.
                val identity = ApkSigningInspector.inspectArchive(applicationContext, partial)
                val installed = ApkSigningInspector.inspectInstalled(
                    applicationContext, inspection.packageName
                )
                val trusted = repository.trustedCertificateFor(inspection.packageName)
                    ?: previous?.trustedCertificateSha256
                val assessment = SigningDriftPolicy.assess(
                    packageName = inspection.packageName,
                    expectedPackageName = expectedPackage,
                    currentCertificateSha256 = identity?.certificateSha256
                        ?: inspection.certificateSha256,
                    lineageCertificateSha256 = identity?.lineageCertificateSha256.orEmpty(),
                    trustedCertificateSha256 = trusted,
                    installedCertificateSha256 = installed?.certificateSha256,
                    versionCode = inspection.versionCode,
                    installedVersionCode = installed?.versionCode,
                    previousVersionCode = previous?.versionCode,
                    checksumVerified = verification.isVerified,
                    deliberateDowngrade = deliberateDowngrade
                )
                repository.recordSigningAssessment(id, assessment)
                if (assessment.decision == InstallDecision.ALLOW &&
                    assessment.updatesTrustAutomatically
                ) {
                    assessment.currentCertificateSha256?.let { certificate ->
                        repository.establishTrust(
                            inspection.packageName,
                            certificate,
                            when {
                                installed != null &&
                                    assessment.status == SigningDriftStatus.MATCH -> "installed_app"
                                assessment.status == SigningDriftStatus.ROTATED_WITH_LINEAGE -> "lineage_rotation"
                                else -> "verified_checksum"
                            }
                        )
                    }
                }
                signingBlocked = assessment.isBlocked
                signingBlockReason = assessment.warning
            }

            if (final.exists()) final.delete()
            check(partial.renameTo(final)) { "Unable to finalize download" }
            check(final.isFile && (final.length() > 0L || !isPackageAsset(name))) { "Final download file is unavailable" }

            // The installable state is granted only after the exact finalized file is
            // re-read and validated. This catches stale/replaced/corrupt output between
            // the download verification and the installer handoff.
            val finalizedSha = ChecksumVerifier.sha256(final)
            check(finalizedSha.equals(sha, ignoreCase = true)) {
                "Final APK bytes changed after download verification"
            }
            if (expectedSha != null) {
                check(ChecksumVerifier.matches(finalizedSha, expectedSha)) {
                    "Final APK SHA-256 verification failed"
                }
            }
            if (name.endsWith(".apk", ignoreCase = true)) {
                val finalInspection = inspectApk(
                    context = applicationContext,
                    file = final,
                    expectedPackage = expectedPackage
                )
                check(finalInspection.packageName.isNotBlank()) { "Final APK package name is missing" }
                check(finalInspection.versionCode >= 0L) { "Final APK version is invalid" }
            }

            if (signingBlocked) {
                // File is kept for detailed inspection, but it is NOT granted
                // the installable state. Terminal (no automatic retry loop):
                // only explicit user review in Security Verification, where
                // reviewable, can unblock it.
                val blockedUpdated = repository.updateProgress(
                    id, DownloadState.FAILED, final.length(), final.length(),
                    final.absolutePath, finalizedSha, 0L, 0L,
                    signingBlockReason ?: "Installing blocked by signing verification"
                )
                if (blockedUpdated == 0) {
                    // Paused/cancelled/deleted while finishing: do not resurrect it.
                    final.delete()
                    return Result.success()
                }
                notifyFinished(id, name, success = false)
                return Result.success()
            }
            val terminalState = if (name.endsWith(".apk", ignoreCase = true)) DownloadState.INSTALLABLE else DownloadState.COMPLETED
            val updated = repository.updateProgress(id, terminalState, final.length(), final.length(), final.absolutePath, finalizedSha, 0L, 0L, null)
            if (updated == 0) {
                // Paused/cancelled/deleted while finishing: do not resurrect it.
                final.delete()
                return Result.success()
            }
            if (terminalState == DownloadState.INSTALLABLE) {
                repository.exportApkIfConfigured(final, name)
            }
            notifyFinished(id, name, success = true, file = final, packageName = downloadedPackage)
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val downloaded = partial.takeIf(File::exists)?.length() ?: 0L
            val willRetry = error !is NonRetryableDownloadException && runAttemptCount < MAX_AUTOMATIC_RETRIES
            repository.updateProgress(
                id,
                if (willRetry) DownloadState.RETRYING else DownloadState.FAILED,
                downloaded,
                knownTotal,
                partial.takeIf(File::exists)?.absolutePath,
                expectedSha,
                0L,
                null,
                error.message ?: "Download failed"
            )
            if (willRetry) Result.retry() else {
                notifyFinished(id, name, success = false)
                Result.failure()
            }
        }
    }

    private fun isPackageAsset(name: String): Boolean = name.endsWith(".apk", true) || name.endsWith(".aab", true)

    private suspend fun executeDownloadWithFallback(
        primaryUrl: String,
        fallbackUrl: String?,
        apiFallbackUrl: String?,
        existing: Long,
        isPackage: Boolean,
        fileName: String
    ): Response {
        // Mirror -> public browser URL -> authenticated API asset URL. The
        // API candidate is what makes private-repository downloads succeed
        // when the mirror and the unauthenticated browser URL both fail.
        val candidates = buildList {
            add(primaryUrl)
            fallbackUrl?.takeIf { it.isNotBlank() && it !in this }?.let(::add)
            apiFallbackUrl?.takeIf { it.isNotBlank() && it !in this }?.let(::add)
        }
        var lastResponse: Response? = null
        var lastError: IOException? = null

        for ((index, candidate) in candidates.withIndex()) {
            try {
                val response = executeDownload(candidate, existing)
                lastResponse?.close()
                lastResponse = response
                // A 200 with a zero-length package body is a dead candidate
                // (Komi #1479/#1453): fail over to the next URL immediately
                // instead of sitting at 0 B until a timeout.
                val hasUsableBinaryHeaders = response.isSuccessful && response.body != null &&
                    !response.isNonBinaryResponse(fileName) &&
                    !isEmptyPackageResponse(response.code, response.body?.contentLength() ?: -1L, isPackage)
                if (hasUsableBinaryHeaders || index == candidates.lastIndex) return response
                response.close()
                lastResponse = null
            } catch (error: IOException) {
                lastError = error
                if (index == candidates.lastIndex) throw error
            }
        }

        lastResponse?.let { return it }
        throw lastError ?: IOException("Download failed")
    }

    private fun Response.isNonBinaryResponse(fileName: String): Boolean {
        val type = body?.contentType()?.toString()?.lowercase().orEmpty()
        return isUnexpectedTextResponse(fileName, type)
    }

    private suspend fun executeDownload(url: String, existing: Long): Response {
        // Private Forgejo/Gitea/Codeberg assets need the saved per-host PAT
        // on the download itself, not only on API calls (Komi #1275). The
        // header is attached only on an exact-host HTTPS match and tagged
        // with that host, so both interceptors strip it on any redirect hop
        // that leaves the host. Mirrors/other candidates get nothing.
        val forgeHost = runCatching { java.net.URI(url) }.getOrNull()
            ?.takeIf { it.scheme.equals("https", true) }
            ?.let { uri -> uri.host?.let { host -> host + if (uri.port > 0) ":${uri.port}" else "" } }
            ?.let { ForgeHosts.normalizeHost(it) }
        val forgeHeader = forgeHost?.let { host ->
            ForgeAuth.authorizationHeader(host, forgeCredentials.tokenForHost(host), url)
        }
        val request = okhttp3.Request.Builder()
            .url(url)
            .header("User-Agent", "GitHub-Rock/1.0")
            .header("Accept", "application/octet-stream")
            .header("Accept-Encoding", "identity")
            .apply {
                if (existing > 0L) header("Range", "bytes=$existing-")
                if (forgeHeader != null && forgeHost != null) {
                    header("Authorization", forgeHeader)
                    tag(ForgeDownloadTag::class.java, ForgeDownloadTag(forgeHost))
                }
            }
            .build()
        // Cancellable call: Pause/Cancel must stop the transfer now, not
        // after the next socket read (up to the 120s read timeout on a
        // stalled connection). A blocking execute() ignored WorkManager
        // cancellation, kept writing the partial file, and a quick Resume
        // then had two workers appending to the same .part file.
        val call = client.newCall(request)
        return suspendCancellableCoroutine { continuation ->
            continuation.invokeOnCancellation { call.cancel() }
            call.enqueue(object : okhttp3.Callback {
                override fun onFailure(call: okhttp3.Call, e: IOException) {
                    if (continuation.isActive) continuation.resumeWithException(e)
                }
                override fun onResponse(call: okhttp3.Call, response: Response) {
                    if (continuation.isActive) continuation.resume(response) else response.close()
                }
            })
        }
    }

    private suspend fun copyResponseWithProgress(
        id: Long,
        fileName: String,
        body: java.io.InputStream,
        target: File,
        append: Boolean,
        startingBytes: Long,
        totalBytes: Long,
        expectedSha: String?
    ) {
        var downloaded = startingBytes
        var lastPublished = startingBytes
        var lastSampleBytes = startingBytes
        var lastSampleAt = System.nanoTime()
        val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
        FileOutputStream(target, append).buffered(DOWNLOAD_BUFFER_BYTES).use { output ->
            body.use { input ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val count = input.read(buffer)
                    if (count < 0) break
                    output.write(buffer, 0, count)
                    downloaded += count
                    if (shouldPublishDownloadProgress(downloaded, lastPublished, System.nanoTime() - lastSampleAt)) {
                        val now = System.nanoTime()
                        val elapsedSeconds = (now - lastSampleAt) / 1_000_000_000.0
                        val speed = if (elapsedSeconds > 0.0) ((downloaded - lastSampleBytes) / elapsedSeconds).toLong() else 0L
                        val eta = if (speed > 0L && totalBytes > downloaded) (totalBytes - downloaded + speed - 1L) / speed else null
                        val rows = repository.updateProgress(id, DownloadState.DOWNLOADING, downloaded, totalBytes, target.absolutePath, expectedSha, speed, eta, null)
                        // 0 rows = user paused/cancelled (guarded DAO update).
                        // Stop writing immediately; the partial file stays
                        // for Resume. Continuing downloaded the whole file
                        // and then deleted it at the terminal update.
                        if (rows == 0 || isStopped) throw CancellationException("Download paused or cancelled")
                        runCatching { setForeground(downloadForegroundInfo(id, fileName, downloaded, totalBytes, speed, eta)) }
                        lastPublished = downloaded
                        lastSampleBytes = downloaded
                        lastSampleAt = now
                    }
                }
            }
        }
        val now = System.nanoTime()
        val elapsedSeconds = (now - lastSampleAt) / 1_000_000_000.0
        val speed = if (elapsedSeconds > 0.0) ((downloaded - lastSampleBytes) / max(elapsedSeconds, 0.001)).toLong() else 0L
        repository.updateProgress(id, DownloadState.DOWNLOADING, downloaded, totalBytes, target.absolutePath, expectedSha, speed, null, null)
        runCatching { setForeground(downloadForegroundInfo(id, fileName, downloaded, totalBytes, speed, null)) }
    }

    private fun parseContentRange(value: String): Triple<Long, Long, Long>? {
        val match = Regex("^bytes\\s+(\\d+)-(\\d+)/(\\d+)$", RegexOption.IGNORE_CASE).matchEntire(value.trim()) ?: return null
        val start = match.groupValues[1].toLongOrNull() ?: return null
        val end = match.groupValues[2].toLongOrNull() ?: return null
        val total = match.groupValues[3].toLongOrNull() ?: return null
        if (end < start || total <= end) return null
        return Triple(start, end, total)
    }

    private fun downloadForegroundInfo(
        downloadId: Long,
        fileName: String,
        downloadedBytes: Long,
        totalBytes: Long,
        speedBytesPerSecond: Long = 0L,
        etaSeconds: Long? = null,
        waitingForServer: Boolean = false
    ): ForegroundInfo {
        ensureDownloadChannel()
        val hasKnownTotal = totalBytes > 0
        val downloaded = downloadedBytes.coerceAtLeast(0L)
        val percent = if (hasKnownTotal) (downloaded * 100 / totalBytes).toInt().coerceIn(0, 100) else 0
        val detail = when {
            hasKnownTotal -> "$percent% \u00b7 ${formatBytes(downloaded)} of ${formatBytes(totalBytes)} \u00b7 ${formatBytes((totalBytes - downloaded).coerceAtLeast(0L))} left"
            waitingForServer -> "Waiting for server\u2026"
            downloaded > 0L -> "${formatBytes(downloaded)} downloaded"
            else -> "Preparing download"
        }
        val speedEta = listOfNotNull(
            speedBytesPerSecond.takeIf { it > 0L }?.let { "${formatBytes(it)}/s" },
            etaSeconds?.takeIf { it >= 0L }?.let { "${formatEta(it)} left" }
        ).joinToString(" \u00b7 ")
        val launchIntent = applicationContext.packageManager
            .getLaunchIntentForPackage(applicationContext.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val contentIntent = launchIntent?.let {
            PendingIntent.getActivity(
                applicationContext, notificationId(downloadId), it,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
        val notification = NotificationCompat.Builder(applicationContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Downloading $fileName")
            .setContentText(detail)
            .apply {
                if (speedEta.isNotBlank()) setSubText(speedEta)
                contentIntent?.let(::setContentIntent)
            }
            .setStyle(NotificationCompat.BigTextStyle().bigText(listOf(detail, speedEta).filter { it.isNotBlank() }.joinToString("\n")))
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(if (hasKnownTotal) 100 else 0, percent, !hasKnownTotal)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ForegroundInfo(notificationId(downloadId), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        else ForegroundInfo(notificationId(downloadId), notification)
    }

    private fun formatBytes(bytes: Long): String {
        val safe = bytes.coerceAtLeast(0L).toDouble()
        return when {
            safe >= 1024 * 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f GB", safe / (1024 * 1024 * 1024))
            safe >= 1024 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", safe / (1024 * 1024))
            safe >= 1024 -> String.format(java.util.Locale.US, "%.1f KB", safe / 1024)
            else -> "${safe.toLong()} B"
        }
    }

    private fun formatEta(seconds: Long): String = when {
        seconds < 60L -> "$seconds sec"
        seconds < 3600L -> "${seconds / 60} min ${seconds % 60} sec"
        else -> "${seconds / 3600} h ${(seconds % 3600) / 60} min"
    }

    private fun verifyingForegroundInfo(downloadId: Long, fileName: String, percent: Int): ForegroundInfo {
        ensureDownloadChannel()
        val notification = NotificationCompat.Builder(applicationContext, DOWNLOAD_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Verifying $fileName")
            .setContentText("SHA-256 verification $percent%")
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setProgress(100, percent.coerceIn(0, 100), false)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(notificationId(downloadId), notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(notificationId(downloadId), notification)
        }
    }

    /** Posts completion/failure notification; success carries Install/Open/Share actions. */
    private fun notifyFinished(downloadId: Long, fileName: String, success: Boolean, file: File? = null, packageName: String? = null) {
        runCatching {
            ensureDownloadChannel()
            // Respect the runtime permission, the app notification toggle and
            // a turned-off Downloads channel instead of posting into the void.
            // The foreground progress notification above is separate: Android
            // requires it while the download service runs, and the system
            // itself hides it when notifications are denied.
            if (!NotificationPermission.canPost(applicationContext, DOWNLOAD_CHANNEL_ID)) {
                return@runCatching
            }
            val launchIntent = applicationContext.packageManager
                .getLaunchIntentForPackage(applicationContext.packageName)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            val pendingIntent = launchIntent?.let {
                PendingIntent.getActivity(
                    applicationContext, notificationId(downloadId), it,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
            }
            val builder = NotificationCompat.Builder(applicationContext, DOWNLOAD_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(if (success) "Download complete" else "Download failed")
                .setContentText(
                    if (success) "$fileName is ready in Downloads" else "$fileName could not be downloaded. Open Downloads to retry."
                )
                .setCategory(if (success) NotificationCompat.CATEGORY_STATUS else NotificationCompat.CATEGORY_ERROR)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .apply { pendingIntent?.let(::setContentIntent) }
            if (success && file?.isFile == true) {
                val uri = FileProvider.getUriForFile(applicationContext, "${applicationContext.packageName}.files", file)
                val isApk = fileName.endsWith(".apk", ignoreCase = true)
                val mime = if (isApk) "application/vnd.android.package-archive" else "application/octet-stream"
                fun action(code: Int, intent: Intent): PendingIntent = PendingIntent.getActivity(
                    applicationContext, notificationId(downloadId) * 10 + code, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                if (isApk) {
                    val install = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, mime)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        clipData = android.content.ClipData.newRawUri(fileName, uri)
                    }
                    builder.addAction(R.drawable.ic_notification, "Install", action(1, install))
                }
                val openIntent = packageName?.let {
                    applicationContext.packageManager.getLaunchIntentForPackage(it)
                }?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) ?: Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mime)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                    clipData = android.content.ClipData.newRawUri(fileName, uri)
                }
                builder.addAction(R.drawable.ic_notification, "Open", action(2, openIntent))
                val share = Intent(Intent.ACTION_SEND).apply {
                    type = mime
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, fileName)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    clipData = android.content.ClipData.newRawUri(fileName, uri)
                }
                val chooser = Intent.createChooser(share, "Share $fileName")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
                builder.addAction(R.drawable.ic_notification, "Share", action(3, chooser))
            }
            val manager = applicationContext.getSystemService(Service.NOTIFICATION_SERVICE) as NotificationManager
            manager.notify(notificationId(downloadId), builder.build())
        }
    }

    private fun ensureDownloadChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = applicationContext.getSystemService(Service.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(DOWNLOAD_CHANNEL_ID, "Downloads", NotificationManager.IMPORTANCE_LOW).apply {
            description = "GitHub release, artifact, image, and APK download progress"
            setShowBadge(false)
        })
    }

    private fun notificationId(downloadId: Long): Int = ((downloadId xor (downloadId ushr 32)).toInt() and Int.MAX_VALUE).coerceAtLeast(1)
    private fun String.safeFileName(): String = replace(Regex("[^A-Za-z0-9._-]"), "_")

    companion object {
        const val KEY_ID = "download_id"
        const val KEY_URL = "download_url"
        const val KEY_FALLBACK_URL = "download_fallback_url"
        const val KEY_API_FALLBACK_URL = "download_api_fallback_url"
        const val KEY_NAME = "download_name"
        const val KEY_SHA256 = "download_sha256"
        const val KEY_CHECKSUM_SOURCE = "download_checksum_source"
        const val KEY_CHECKSUM_URL = "download_checksum_url"
        const val KEY_PARTIAL_PATH = "download_partial_path"
        const val KEY_EXPECTED_TOTAL = "download_expected_total"
        const val KEY_EXPECTED_PACKAGE = "download_expected_package"
        const val KEY_DELIBERATE_DOWNGRADE = "download_deliberate_downgrade"
        private const val DOWNLOAD_CHANNEL_ID = "github_rock_downloads"
        private const val DOWNLOAD_BUFFER_BYTES = 64 * 1024
        private const val MAX_AUTOMATIC_RETRIES = 2
        fun workName(id: Long): String = "github-rock-download-$id"
    }
}

/**
 * Progress is published at most about once per 750 ms. The old OR condition
 * published every 256 KiB, so a fast connection wrote Room and rebuilt the
 * notification dozens of times per second and made the whole Downloads list
 * recompose continuously. The final state is always published by the caller.
 */
internal fun shouldPublishDownloadProgress(
    downloadedBytes: Long,
    lastPublishedBytes: Long,
    elapsedNanos: Long
): Boolean = downloadedBytes > lastPublishedBytes && elapsedNanos >= 750_000_000L

/**
 * HTML/JSON is an error page for a package or archive, but it is the real
 * file content for repository and gist text files. Only reject it when the
 * requested file name says binary content is expected.
 */
internal fun isUnexpectedTextResponse(fileName: String, contentType: String): Boolean {
    val type = contentType.lowercase()
    if (!type.contains("text/html") && !type.contains("application/json")) return false
    val lowerName = fileName.lowercase()
    val textExtensions = listOf(
        ".json", ".html", ".htm", ".txt", ".md", ".markdown", ".xml", ".csv",
        ".yml", ".yaml", ".toml", ".ini", ".log", ".kt", ".kts", ".java",
        ".js", ".ts", ".css", ".py", ".rb", ".go", ".rs", ".c", ".h", ".cpp"
    )
    return textExtensions.none(lowerName::endsWith)
}

/** Deterministic failure: retrying would re-download and fail identically. */
internal class NonRetryableDownloadException(message: String) : Exception(message)

/** 408/429 and 5xx may succeed later; other 4xx (404/403/410...) will not. */
internal fun isRetryableHttpStatus(code: Int): Boolean =
    code == 408 || code == 429 || code in 500..599

/**
 * A successful response whose declared body is exactly zero bytes can never
 * be a real APK/AAB. Chunked responses report -1 and are left alone; resume
 * (206) responses are judged by their Content-Range instead.
 */
internal fun isEmptyPackageResponse(code: Int, contentLength: Long, isPackage: Boolean): Boolean =
    isPackage && code == 200 && contentLength == 0L

/**
 * A 206 resume is only safe to append when it continues exactly at the
 * partial length and, when the total recorded at pause time is known, the
 * server still reports that same total. A different total means the file
 * changed between pause and resume; the caller restarts from byte zero
 * instead of mixing bytes from two different files.
 */
internal fun isValidResumeRange(
    start: Long,
    end: Long,
    total: Long,
    existingBytes: Long,
    expectedTotal: Long
): Boolean =
    existingBytes > 0L &&
        start == existingBytes &&
        end >= start &&
        total > existingBytes &&
        (expectedTotal <= 0L || total == expectedTotal)
