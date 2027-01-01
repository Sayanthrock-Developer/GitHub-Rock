package com.sayanthrock.githubrock

import android.app.Application
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.ContextCompat
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.sayanthrock.githubrock.build.BuildNotificationManager
import com.sayanthrock.githubrock.data.repository.PackageInstallTracker
import com.sayanthrock.githubrock.notifications.GitHubNotificationManager
import com.sayanthrock.githubrock.core.network.RemoteImageInterceptor
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.data.settings.RemoteImageSettings
import com.sayanthrock.githubrock.notifications.NotificationSyncScheduler
import com.sayanthrock.githubrock.core.diagnostics.DiagnosticsStore
import com.sayanthrock.githubrock.updates.UpdateCheckScheduler
import com.sayanthrock.githubrock.updates.UpdateNotificationManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import dagger.Lazy
import dagger.hilt.android.HiltAndroidApp
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.svg.SvgDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import kotlinx.coroutines.delay
import okhttp3.OkHttpClient
import javax.inject.Inject

@HiltAndroidApp
class GitHubRockApplication : Application(), Configuration.Provider, SingletonImageLoader.Factory {
    @Inject lateinit var workerFactory: Lazy<HiltWorkerFactory>
    @Inject lateinit var buildNotifications: Lazy<BuildNotificationManager>
    @Inject lateinit var gitHubNotifications: Lazy<GitHubNotificationManager>
    @Inject lateinit var notificationSyncScheduler: Lazy<NotificationSyncScheduler>
    @Inject lateinit var appPreferences: Lazy<AppPreferences>
    @Inject lateinit var githubClient: Lazy<OkHttpClient>
    @Inject lateinit var packageInstallTracker: Lazy<PackageInstallTracker>
    @Inject lateinit var updateCheckScheduler: Lazy<UpdateCheckScheduler>
    @Inject lateinit var updateNotificationManager: Lazy<UpdateNotificationManager>

    /** Latest saved remote-image settings, read by the Coil interceptor. */
    @Volatile private var remoteImageSettings: RemoteImageSettings = RemoteImageSettings()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val packageChangeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val pkg = intent?.data?.schemeSpecificPart?.takeIf(String::isNotBlank) ?: return
            appScope.launch {
                runCatching { packageInstallTracker.get().reconcileInstalledDownloads(pkg) }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        // Redacted crash capture for share-only diagnostics (idempotent).
        DiagnosticsStore.installCrashHandler(this)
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
        // Fast cold start: keep Application.onCreate() feather-light and push
        // notification channels, preference migration and image policy off the
        // main thread so the first Compose frame renders immediately.
        appScope.launch {
            runCatching { updateNotificationManager.get().createChannel() }
            runCatching { buildNotifications.get().createChannel() }
            runCatching { gitHubNotifications.get().createChannel() }
            val prefs = appPreferences.get()
            runCatching { prefs.migrateDesignLanguageIfNeeded() }
            runCatching { prefs.appearance.collect { remoteImageSettings = it.remoteImages } }
        }
        // Delay periodic background WorkManager/update checks past first frame
        // so cold-start CPU and disk belong completely to opening the UI.
        appScope.launch {
            delay(1_800L)
            val prefs = appPreferences.get()
            runCatching {
                if (prefs.notificationsEnabled.first()) {
                    notificationSyncScheduler.get().ensureScheduled()
                }
            }
            runCatching { updateCheckScheduler.get().syncFromPreferences() }
            runCatching {
                if (prefs.scheduledUpdateChecks.first().enabled) {
                    updateCheckScheduler.get().checkNow()
                }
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
                            githubClient.get().newBuilder()
                                .addInterceptor(
                                    RemoteImageInterceptor(
                                        settings = { remoteImageSettings },
                                        onUnmeteredNetwork = { isOnUnmeteredNetwork(context) },
                                    )
                                )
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

    /** True on Wi-Fi/Ethernet, or when the network type cannot be read. */
    private fun isOnUnmeteredNetwork(context: Context): Boolean = runCatching {
        val manager = context.getSystemService(ConnectivityManager::class.java)
            ?: return@runCatching true
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork)
            ?: return@runCatching true
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
    }.getOrDefault(true)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory.get())
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.INFO else android.util.Log.WARN)
            .build()
}

