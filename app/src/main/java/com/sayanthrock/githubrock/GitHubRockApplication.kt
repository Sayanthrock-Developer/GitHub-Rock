package com.sayanthrock.githubrock

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.sayanthrock.githubrock.build.BuildNotificationManager
import com.sayanthrock.githubrock.data.repository.PackageInstallTracker
import com.sayanthrock.githubrock.notifications.GitHubNotificationManager
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.notifications.NotificationSyncScheduler
import com.sayanthrock.githubrock.core.diagnostics.DiagnosticsStore
import com.sayanthrock.githubrock.updates.UpdateCheckScheduler
import com.sayanthrock.githubrock.updates.UpdateNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import dagger.hilt.android.HiltAndroidApp
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.svg.SvgDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class GitHubRockApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {
    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var buildNotifications: BuildNotificationManager
    @Inject lateinit var gitHubNotifications: GitHubNotificationManager
    @Inject lateinit var notificationSyncScheduler: NotificationSyncScheduler
    @Inject lateinit var appPreferences: AppPreferences
    @Inject lateinit var githubClient: OkHttpClient
    @Inject lateinit var packageInstallTracker: PackageInstallTracker
    @Inject lateinit var updateCheckScheduler: UpdateCheckScheduler
    @Inject lateinit var updateNotificationManager: UpdateNotificationManager

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pkg = intent?.data?.schemeSpecificPart?.takeIf(String::isNotBlank) ?: return
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { packageInstallTracker.reconcileInstalledDownloads(pkg) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Redacted crash capture for share-only diagnostics (idempotent).
        DiagnosticsStore.installCrashHandler(this)
        updateNotificationManager.createChannel()
        buildNotifications.createChannel()
        gitHubNotifications.createChannel()
        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(
            this,
            packageChangeReceiver,
            packageFilter,
            ContextCompat.RECEIVER_EXPORTED
        )
        // Periodic new-notification checks; the worker no-ops for guests and
        // signed-out users, and scheduling respects the Settings toggle.
        CoroutineScope(Dispatchers.IO).launch {
            if (appPreferences.notificationsEnabled.first()) {
                notificationSyncScheduler.ensureScheduled()
            }
            // Scheduled tracked-app update checks (on by default; Settings can turn off).
            updateCheckScheduler.syncFromPreferences()
            // Refresh on launch: a release published while the app was closed
            // shows in the badge/popup/notification without waiting a period.
            if (appPreferences.scheduledUpdateChecks.first().enabled) {
                updateCheckScheduler.checkNow()
            }
        }
    }

    /**
     * A single app-wide image loader shared by every Compose image component.
     * Reuses GitHub's OkHttp connection pool and applies consistent request headers.
     */
    override fun newImageLoader(context: Context): ImageLoader =
        ImageLoader.Builder(context)
            .components {
                add(SvgDecoder.Factory())
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = {
                            githubClient.newBuilder()
                                .addInterceptor { chain ->
                                    chain.proceed(
                                        chain.request().newBuilder()
                                            .header("User-Agent", "GitHub-Rock/1.0 (Android; +https://github.com/Sayanthrock-Developer/GitHub-Rock)")
                                            .header("Accept", "image/avif,image/webp,image/apng,image/svg+xml,image/*,*/*;q=0.8")
                                            .build()
                                    )
                                }
                                .build()
                        }
                    )
                )
            }
            .build()

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.INFO else android.util.Log.WARN)
            .build()
}
