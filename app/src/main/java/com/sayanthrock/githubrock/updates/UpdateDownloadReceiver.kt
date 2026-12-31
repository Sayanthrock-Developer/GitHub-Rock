package com.sayanthrock.githubrock.updates

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Handles notification actions: "Download" queues that one APK (never installs —
 * installing stays a separate tap in Downloads after SHA-256/APK inspection) and
 * "Skip this version" ignores only that release; a newer release is offered again.
 * Register in AndroidManifest (exported=false).
 */
class UpdateDownloadReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface UpdateDownloadEntryPoint {
        fun trackedAppDao(): TrackedAppDao
        fun downloadRepository(): DownloadRepository
        fun updateNotificationManager(): UpdateNotificationManager
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DOWNLOAD_UPDATE && intent.action != ACTION_SKIP_UPDATE) return
        val appId = intent.getLongExtra(EXTRA_TRACKED_APP_ID, -1L)
        if (appId <= 0L) return
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext, UpdateDownloadEntryPoint::class.java
        )
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = entryPoint.trackedAppDao().findById(appId)
                val url = app?.latestApkUrl?.takeIf(String::isNotBlank)
                // Revalidate: the notification may be stale (update ignored,
                // paused, or already installed since it was posted).
                if (intent.action == ACTION_SKIP_UPDATE) {
                    val version = intent.getStringExtra(EXTRA_SKIPPED_VERSION)
                        ?.takeIf(String::isNotBlank)
                    // Skip only the exact release the notification offered.
                    if (app != null && version != null && hasPendingAppUpdate(app) &&
                        com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
                            .sameVersion(app.latestVersionName, version)
                    ) {
                        entryPoint.trackedAppDao().ignoreVersion(app.id, app.latestVersionName)
                    }
                } else if (app != null && url != null && hasPendingAppUpdate(app)) {
                    entryPoint.downloadRepository().enqueue(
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
                }
                entryPoint.updateNotificationManager().cancel(appId)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DOWNLOAD_UPDATE = "com.sayanthrock.githubrock.action.DOWNLOAD_UPDATE"
        const val ACTION_SKIP_UPDATE = "com.sayanthrock.githubrock.action.SKIP_UPDATE"
        const val EXTRA_TRACKED_APP_ID = "tracked_app_id"
        const val EXTRA_SKIPPED_VERSION = "skipped_version"
    }
}
