package com.sayanthrock.githubrock.updates

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.sayanthrock.githubrock.MainActivity
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.notifications.NotificationPermission
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * "Update available" notifications. Download is a separate explicit tap (handled by
 * [UpdateDownloadReceiver], which only queues a download — installing stays a further
 * explicit tap in Downloads). Nothing is downloaded or installed silently.
 */
@Singleton
class UpdateNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "New versions of tracked apps"
                }
            )
        }
    }

    /** True only when a notification on this channel will really be shown. */
    fun canNotify(): Boolean = NotificationPermission.canPost(context, CHANNEL_ID)

    @SuppressLint("MissingPermission")
    /** Returns true only when the notification was actually posted. */
    fun showUpdateAvailable(app: TrackedAppEntity): Boolean {
        if (!canNotify()) return false
        createChannel()
        val name = app.repository
        val current = app.installedVersionName ?: "not installed"
        val available = app.latestVersionName ?: return false
        val releasedIst = releaseTimeIst(app.latestReleasePublishedAt)
        val text = "$name $available is available (current: $current)" +
            (releasedIst?.let { ". Released $it" } ?: "") +
            ". Tap Download to queue it, Skip this version to ignore this release, or open tracked apps."
        val built = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Update available: $name")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openTrackedAppsIntent(notificationId(app)))
            .addAction(0, "Download", downloadIntent(app))
            .addAction(0, "Skip this version", skipIntent(app))
            .addAction(0, "Open tracked apps", openTrackedAppsIntent(notificationId(app) + 1))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        manager.notify(notificationId(app), built)
        return true
    }

    /** Exact release time in IST, e.g. "24 Dec 2026, 11:07:22 PM IST". */
    internal fun releaseTimeIst(publishedAt: String?): String? = publishedAt?.let {
        runCatching {
            DateTimeFormatter.ofPattern("d MMM yyyy, h:mm:ss a 'IST'", Locale.ENGLISH)
                .withZone(ZoneId.of("Asia/Kolkata"))
                .format(Instant.parse(it))
        }.getOrNull()
    }

    fun cancel(appId: Long) = manager.cancel(notificationIdForId(appId))

    private fun downloadIntent(app: TrackedAppEntity): PendingIntent = PendingIntent.getBroadcast(
        context,
        notificationId(app),
        Intent(context, UpdateDownloadReceiver::class.java).apply {
            action = UpdateDownloadReceiver.ACTION_DOWNLOAD_UPDATE
            putExtra(UpdateDownloadReceiver.EXTRA_TRACKED_APP_ID, app.id)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun skipIntent(app: TrackedAppEntity): PendingIntent = PendingIntent.getBroadcast(
        context,
        notificationId(app) + 2,
        Intent(context, UpdateDownloadReceiver::class.java).apply {
            action = UpdateDownloadReceiver.ACTION_SKIP_UPDATE
            putExtra(UpdateDownloadReceiver.EXTRA_TRACKED_APP_ID, app.id)
            putExtra(UpdateDownloadReceiver.EXTRA_SKIPPED_VERSION, app.latestVersionName)
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun openTrackedAppsIntent(requestCode: Int): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            // Existing AppNavigationV2 route; extra asks Downloads hub for App updates.
            data = Uri.parse("githubrock://downloads")
            putExtra("open_tracked_apps", true)
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun notificationId(app: TrackedAppEntity): Int = notificationIdForId(app.id)
    private fun notificationIdForId(appId: Long): Int =
        (0x47525500L + (appId and 0xFFFF)).toInt().coerceAtLeast(1)

    companion object {
        const val CHANNEL_ID = "github_rock_app_updates"
    }
}
