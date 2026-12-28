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
import com.sayanthrock.githubrock.core.network.RemoteImagePolicy
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.data.settings.RemoteImageSettings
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
import coil3.intercept.Interceptor
import coil3.request.CachePolicy
import coil3.svg.SvgDecoder
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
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

    /**
     * Latest saved remote-image settings, read by the Coil interceptors. Stays null
     * until the saved value has been read, so image requests fail closed meanwhile.
     */
    @Volatile private var remoteImageSettings: RemoteImageSettings? = null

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
            // Keep the image-loader policy in step with Settings, so
            // "Show remote images" OFF (and Wi-Fi-only / animation choices)
            // apply to every screen, not only the ones that check locally.
            appPreferences.appearance.collect { remoteImageSettings = it.remoteImages }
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
                // Skip Coil's memory and disk caches for requests the saved settings block
                // (or any request before they load), so cached images are not served either.
                // "Cache images" OFF applies the same way to every request.
                add(
                    Interceptor { chain ->
                        val settings = remoteImageSettings
                        val url = chain.request.data.toString().toHttpUrlOrNull()
                        val cacheAllowed = settings != null && settings.cacheImages &&
                            (url == null || !RemoteImagePolicy.shouldBlock(settings, url, isOnUnmeteredNetwork(context)))
                        if (cacheAllowed) {
                            chain.proceed()
                        } else {
                            chain.withRequest(
                                chain.request.newBuilder()
                                    .memoryCachePolicy(CachePolicy.DISABLED)
                                    .diskCachePolicy(CachePolicy.DISABLED)
                                    .build()
                            ).proceed()
                        }
                    }
                )
                add(
                    OkHttpNetworkFetcherFactory(
                        callFactory = {
                            githubClient.newBuilder()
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
            .setWorkerFactory(workerFactory)
            .setMinimumLoggingLevel(if (BuildConfig.DEBUG) android.util.Log.INFO else android.util.Log.WARN)
            .build()
}
