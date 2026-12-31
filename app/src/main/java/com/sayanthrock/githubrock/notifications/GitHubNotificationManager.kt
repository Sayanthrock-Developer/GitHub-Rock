package com.sayanthrock.githubrock.notifications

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
import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.target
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

    /** True only when a notification on this channel will really be shown. */
    fun canNotify(): Boolean = NotificationPermission.canPost(context, CHANNEL_ID)

    @SuppressLint("MissingPermission")
    /** Returns true only when the notification was actually posted. */
    fun show(notification: GitHubNotification, unreadTotal: Int): Boolean {
        if (!canNotify()) return false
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
        return true
    }

    @SuppressLint("MissingPermission")
    /** Returns true only when the summary was actually posted. */
    fun showSummary(unreadTotal: Int): Boolean {
        if (!canNotify() || unreadTotal <= 0) return false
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
        return true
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
     * Tapping one notification opens the exact native section inside the
     * app: issue -> Issues, pull request -> Pull Requests, release ->
     * Releases, discussion/commit -> Code, otherwise the repository.
     * Browser is never used here; the inbox is only the fallback when the
     * repository name is malformed.
     */
    private fun notificationIntent(notification: GitHubNotification): PendingIntent {
        val owner = notification.repository.owner.login.trim()
        val repo = notification.repository.name.trim()
        val target = notification.target()
        val uri = if (owner.isNotBlank() && repo.isNotBlank()) {
            if (target.targetId != null) {
                "githubrock://repo/${Uri.encode(owner)}/${Uri.encode(repo)}/${target.section}/${Uri.encode(target.targetId)}"
            } else if (target.section != "overview") {
                "githubrock://repo/${Uri.encode(owner)}/${Uri.encode(repo)}/${target.section}"
            } else {
                "githubrock://repo/${Uri.encode(owner)}/${Uri.encode(repo)}"
            }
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

/** Pure subject -> native section mapping, unit-testable without Android. */
object NotificationDeepLink {
    fun sectionFor(subjectType: String?, subjectUrl: String?): String? {
        val type = subjectType.orEmpty()
        val url = subjectUrl.orEmpty()
        return when {
            type.equals("Issue", true) || url.contains("/issues/") -> "issues"
            type.equals("PullRequest", true) || url.contains("/pulls/") -> "pulls"
            type.equals("Release", true) || url.contains("/releases/") -> "releases"
            type.equals("Discussion", true) || url.contains("/discussions/") -> "discussions"
            type.equals("Commit", true) || url.contains("/commits/") -> "commits"
            type.equals("CheckSuite", true) || url.contains("/check-suites/") -> "actions"
            else -> null
        }
    }
}
