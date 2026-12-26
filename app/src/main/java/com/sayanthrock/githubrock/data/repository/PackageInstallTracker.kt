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
                val previousVersion = trackedList
                    .mapNotNull { it.installedVersionName }
                    .firstOrNull { it.isNotBlank() && it != (download.versionName ?: installed.versionName) }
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

                val latestHistory = updateHistoryDao.latestForPackage(pkg)
                val alreadyLoggedSameVersion = latestHistory != null &&
                    latestHistory.newVersionName == newVersion &&
                    (System.currentTimeMillis() - latestHistory.installedAt) < 10 * 60 * 1000L

                if (!alreadyLoggedSameVersion) {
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
                            previousVersionName = previousVersion,
                            newVersionName = newVersion,
                            releaseNotes = tracked?.releaseNotes,
                            installedAt = System.currentTimeMillis()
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
