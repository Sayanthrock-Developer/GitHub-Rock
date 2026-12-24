package com.sayanthrock.githubrock.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.sayanthrock.githubrock.MainActivity
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.model.GitHubNotification
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** System notifications for new GitHub notification threads. */
@Singleton
class GitHubNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val manager = NotificationManagerCompat.from(context)

    fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "GitHub notifications", NotificationManager.IMPORTANCE_DEFAULT).apply {
                    description = "New GitHub notifications for the signed-in account"
                }
            )
        }
    }

    fun canNotify(): Boolean =
        manager.areNotificationsEnabled() &&
            (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)

    @SuppressLint("MissingPermission")
    fun show(notification: GitHubNotification, unreadTotal: Int) {
        if (!canNotify()) return
        createChannel()
        val content = "${notification.repository.fullName} • ${notification.reason.replace('_', ' ')}"
        val built = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notification.subject.title)
            .setContentText(content)
            .setStyle(NotificationCompat.BigTextStyle().bigText(content))
            .setContentIntent(notificationIntent(notification))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setNumber(unreadTotal)
            .setAutoCancel(true)
            .build()
        manager.notify(notificationId(notification.id), built)
    }

    @SuppressLint("MissingPermission")
    fun showSummary(unreadTotal: Int) {
        if (!canNotify() || unreadTotal <= 0) return
        createChannel()
        val content = if (unreadTotal == 1) "1 unread GitHub notification" else "$unreadTotal unread GitHub notifications"
        val built = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("GitHub notifications")
            .setContentText(content)
            .setContentIntent(notificationsIntent(SUMMARY_ID))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setNumber(unreadTotal)
            .setAutoCancel(true)
            .build()
        manager.notify(SUMMARY_ID, built)
    }

    fun cancel(threadId: String) = manager.cancel(notificationId(threadId))

    /** Cancel only this channel's notifications, leaving build/download ones alone. */
    fun cancelAllGitHub() {
        val system = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        system.activeNotifications
            .filter { it.notification.channelId == CHANNEL_ID }
            .forEach { manager.cancel(it.id) }
    }

    /**
     * Tapping one notification opens its exact repository inside the app
     * (the existing `githubrock://repo/{owner}/{repo}` deep link), not just
     * the inbox. The subject type/URL ride along as extras for the exact
     * issue/pull-request subject; there is no native issue/PR deep-link
     * route yet, so the repository is the deepest in-app destination that
     * really exists today. Falls back to the inbox if the repository name
     * is somehow malformed.
     */
    private fun notificationIntent(notification: GitHubNotification): PendingIntent {
        val owner = notification.repository.owner.login.trim()
        val repo = notification.repository.name.trim()
        val uri = if (owner.isNotBlank() && repo.isNotBlank()) {
            "githubrock://repo/${Uri.encode(owner)}/${Uri.encode(repo)}"
        } else {
            "githubrock://notifications"
        }
        return PendingIntent.getActivity(
            context,
            notification.id.hashCode(),
            Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_VIEW
                data = Uri.parse(uri)
                putExtra(EXTRA_NOTIFICATION_ID, notification.id)
                putExtra(EXTRA_SUBJECT_TYPE, notification.subject.type)
                notification.subject.url?.let { putExtra(EXTRA_SUBJECT_URL, it) }
                flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun notificationsIntent(requestCode: Int): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            data = Uri.parse("githubrock://notifications")
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        },
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun notificationId(threadId: String): Int =
        ("github-notification-$threadId".hashCode() and Int.MAX_VALUE).coerceAtLeast(1)

    private companion object {
        const val CHANNEL_ID = "github_notifications"
        const val EXTRA_NOTIFICATION_ID = "github_notification_id"
        const val EXTRA_SUBJECT_TYPE = "github_notification_subject_type"
        const val EXTRA_SUBJECT_URL = "github_notification_subject_url"
        const val SUMMARY_ID = 0x47484E01
    }
}
