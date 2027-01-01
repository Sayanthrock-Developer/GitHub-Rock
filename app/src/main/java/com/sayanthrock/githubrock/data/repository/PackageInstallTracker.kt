package com.sayanthrock.githubrock.data.repository

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import com.sayanthrock.githubrock.core.security.ApkSigningInspector
import com.sayanthrock.githubrock.core.security.SigningDriftPolicy
import com.sayanthrock.githubrock.data.local.DownloadDao
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.local.UpdateHistoryDao
import com.sayanthrock.githubrock.data.local.UpdateHistoryAction
import com.sayanthrock.githubrock.data.local.UpdateHistoryEntity
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Returns true when a tracked app has a real, unignored update ready. */
fun hasPendingAppUpdate(app: TrackedAppEntity): Boolean =
    app.enabled &&
        !app.permanentlyIgnored &&
        app.latestApkUrl != null &&
        !GitHubAppUpdateRepository.sameVersion(app.latestVersionName, app.ignoredVersion) &&
        (GitHubAppUpdateRepository.isNewerVersion(app.latestVersionName, app.installedVersionName) ||
            (app.rebuiltUpdateAvailable &&
                GitHubAppUpdateRepository.sameVersion(app.latestVersionName, app.installedVersionName) &&
                GitHubAppUpdateRepository.assetIdentity(app) != app.skippedAssetIdentity))

/**
 * Tracked source with a downloadable APK but no installed version linked:
 * not an "update", yet the user must still be able to download/install it.
 * Previously these showed as 0 updates and, with hide-non-installed on,
 * were invisible entirely ("can't download another app").
 */
fun isInstallableDownload(app: TrackedAppEntity): Boolean =
    app.enabled && !app.permanentlyIgnored && app.latestApkUrl != null &&
        app.installedVersionName.isNullOrBlank()

/**
 * Classifies a completed install from real before/after versions only.
 * Version codes win; names are the fallback; nothing is guessed — with no
 * previous version it is an install, with an equal version a reinstall.
 */
internal fun classifyUpdateHistoryAction(
    previousVersionName: String?,
    previousVersionCode: Long?,
    newVersionName: String,
    newVersionCode: Long?,
    deliberateDowngrade: Boolean = false
): String = when {
    previousVersionCode != null && newVersionCode != null && newVersionCode < previousVersionCode ->
        UpdateHistoryAction.DOWNGRADE
    previousVersionCode != null && newVersionCode != null && newVersionCode > previousVersionCode ->
        UpdateHistoryAction.UPDATE
    previousVersionCode != null && newVersionCode != null ->
        UpdateHistoryAction.REINSTALL
    deliberateDowngrade && !previousVersionName.isNullOrBlank() ->
        UpdateHistoryAction.DOWNGRADE
    previousVersionName.isNullOrBlank() -> UpdateHistoryAction.INSTALL
    GitHubAppUpdateRepository.sameVersion(previousVersionName, newVersionName) ->
        UpdateHistoryAction.REINSTALL
    GitHubAppUpdateRepository.isNewerVersion(newVersionName, previousVersionName) ->
        UpdateHistoryAction.UPDATE
    GitHubAppUpdateRepository.isNewerVersion(previousVersionName, newVersionName) ->
        UpdateHistoryAction.DOWNGRADE
    else -> UpdateHistoryAction.UPDATE
}

/**
 * Reconciles downloaded APKs against Android's PackageManager after an install/update
 * finishes: updates tracked-app state, records Update History, and optionally cleans up
 * the internal APK when "Delete APK after install" is enabled.
 */
@Singleton
class PackageInstallTracker @Inject constructor(
    @ApplicationContext private val context: Context,
    private val downloadDao: DownloadDao,
    private val downloadRepository: DownloadRepository,
    private val trackedAppDao: TrackedAppDao,
    private val updateHistoryDao: UpdateHistoryDao,
    private val preferences: AppPreferences
) {
    private val mutex = Mutex()

    suspend fun reconcileInstalledDownloads(targetPackageName: String? = null) = mutex.withLock {
        withContext(Dispatchers.IO) {
            val allDownloads = downloadDao.observeAll().first()
            val installableApks = allDownloads.filter { item ->
                item.status == DownloadState.INSTALLABLE.wireValue &&
                    item.fileName.endsWith(".apk", ignoreCase = true) &&
                    !item.packageName.isNullOrBlank() &&
                    (targetPackageName == null || item.packageName == targetPackageName)
            }
            val deleteAfterInstall = preferences.deleteApkAfterInstall.first()
            val recordedPackages = mutableSetOf<String>()

            for (download in installableApks) {
                val pkg = download.packageName ?: continue
                val installed = installedPackageInfo(pkg) ?: continue
                val installedCode = packageVersionCode(installed)
                val downloadedCode = download.versionCode
                val confirmedInstalled = when {
                    downloadedCode != null -> installedCode >= downloadedCode
                    !download.versionName.isNullOrBlank() -> installed.versionName == download.versionName
                    else -> false
                }
                if (!confirmedInstalled) continue

                val trackedList = trackedAppDao.findAllByPackageName(pkg)
                val tracked = trackedList.firstOrNull()
                val latestHistoryBefore = updateHistoryDao.latestForPackage(pkg)
                // Real previous version, best evidence first: snapshot taken
                // at download time, tracked installed version, last history.
                val previousVersion = download.previousVersionName?.takeIf(String::isNotBlank)
                    ?: trackedList.mapNotNull { it.installedVersionName }
                        .firstOrNull { it.isNotBlank() }
                    ?: latestHistoryBefore?.newVersionName?.takeIf(String::isNotBlank)
                val previousVersionCode = download.previousVersionCode
                    ?: trackedList.mapNotNull { it.installedVersionCode }.firstOrNull()
                    ?: latestHistoryBefore?.newVersionCode
                val newVersion = download.versionName
                    ?.takeIf { it.isNotBlank() }
                    ?: download.releaseName?.takeIf { it.isNotBlank() }
                    ?: installed.versionName
                    ?: installedCode.toString()

                for (entry in trackedList) {
                    trackedAppDao.updateInstalledVersion(
                        entry.id,
                        pkg,
                        installed.versionName ?: newVersion,
                        installedCode
                    )
                    // The just-installed file must not keep showing as a
                    // pending rebuilt update (same version, flag still set).
                    trackedAppDao.clearRebuiltUpdate(entry.id)
                }
                syncInstalledTrustBaseline(pkg, trackedList)

                // One entry per package per reconcile pass (several download
                // rows for the same install must not duplicate it), but a
                // genuine reinstall later is recorded again.
                if (recordedPackages.add(pkg)) {
                    val label = installed.applicationInfo
                        ?.let { runCatching { context.packageManager.getApplicationLabel(it).toString() }.getOrNull() }
                        ?.takeIf { it.isNotBlank() }
                        ?: tracked?.repository
                        ?: download.repositoryFullName?.substringAfter('/')
                        ?: pkg
                    updateHistoryDao.insert(
                        UpdateHistoryEntity(
                            packageName = pkg,
                            appName = label,
                            repositoryFullName = download.repositoryFullName
                                ?: tracked?.let { "${it.owner}/${it.repository}" },
                            previousVersionName = previousVersion
                                ?.takeIf { it != newVersion },
                            newVersionName = newVersion,
                            // Exact notes saved with this download; tracked
                            // notes only when they are for this same version
                            // (never another version's notes).
                            releaseNotes = download.releaseNotes?.takeIf(String::isNotBlank)
                                ?: tracked?.takeIf {
                                    GitHubAppUpdateRepository.sameVersion(it.latestVersionName, newVersion) ||
                                        (download.releaseUrl != null && it.latestReleaseUrl == download.releaseUrl)
                                }?.releaseNotes?.takeIf(String::isNotBlank),
                            installedAt = System.currentTimeMillis(),
                            action = classifyUpdateHistoryAction(
                                previousVersionName = previousVersion,
                                previousVersionCode = previousVersionCode,
                                newVersionName = newVersion,
                                newVersionCode = installedCode,
                                deliberateDowngrade = download.deliberateDowngrade
                            ),
                            previousVersionCode = previousVersionCode,
                            newVersionCode = installedCode,
                            releaseTag = download.releaseName?.takeIf(String::isNotBlank),
                            releaseUrl = download.releaseUrl?.takeIf(String::isNotBlank)
                                ?: tracked?.latestReleaseUrl?.takeIf {
                                    GitHubAppUpdateRepository.sameVersion(tracked.latestVersionName, newVersion)
                                }
                        )
                    )
                }

                if (deleteAfterInstall) {
                    downloadRepository.delete(download)
                } else {
                    downloadDao.updateStatus(download.id, DownloadState.COMPLETED.wireValue, null)
                }
            }

            // Also keep tracked apps' installed versions in sync for the target package
            // even if the user updated or uninstalled outside GitHub Rock.
            if (targetPackageName != null) {
                val trackedList = trackedAppDao.findAllByPackageName(targetPackageName)
                if (trackedList.isNotEmpty()) {
                    val info = installedPackageInfo(targetPackageName)
                    val versionCode = info?.let(::packageVersionCode)
                    if (info != null) {
                        for (tracked in trackedList) {
                            trackedAppDao.updateInstalledVersion(
                                tracked.id,
                                targetPackageName,
                                info.versionName,
                                versionCode
                            )
                        }
                    }
                    if (info != null) {
                        syncInstalledTrustBaseline(targetPackageName, trackedList)
                    }
                }
            }
        }
    }

    /**
     * Records the installed app's live signing certificate when a tracked app
     * has no baseline yet, or advances it when Android signing lineage proves
     * rotation. Never erases a known baseline or silently trusts an unverified
     * signer change.
     */
    private suspend fun syncInstalledTrustBaseline(
        packageName: String,
        trackedList: List<TrackedAppEntity>
    ) {
        if (trackedList.isEmpty()) return
        val identity = ApkSigningInspector.inspectInstalled(context, packageName) ?: return
        val currentTrusted = trackedList.firstOrNull()?.trustedCertificateSha256
        val update = SigningDriftPolicy.resolveInstalledTrustUpdate(
            trustedCertificateSha256 = currentTrusted,
            installedCertificateSha256 = identity.certificateSha256,
            installedLineageCertificateSha256 = identity.lineageCertificateSha256
        ) ?: return
        downloadRepository.establishTrust(packageName, update.first, update.second)
    }

    @Suppress("DEPRECATION")
    private fun installedPackageInfo(packageName: String): PackageInfo? = runCatching {
        val pm = context.packageManager
        if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
        } else {
            pm.getPackageInfo(packageName, 0)
        }
    }.getOrNull()

    @Suppress("DEPRECATION")
    private fun packageVersionCode(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else info.versionCode.toLong()
}
