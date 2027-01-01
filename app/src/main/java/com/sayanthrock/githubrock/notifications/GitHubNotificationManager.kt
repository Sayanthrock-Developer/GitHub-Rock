package com.sayanthrock.githubrock.notifications

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.app.RemoteInput
import com.sayanthrock.githubrock.MainActivity
import com.sayanthrock.githubrock.R
import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.target
import dagger.hilt.android.qualifiers.ApplicationContext
import java.net.HttpURLConnection
import java.net.URL
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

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
    /**
     * One grouped notification per thread, like a real inbox app: repository
     * as the sub-text, subject title, an honest reason line (the thread API
     * does not name the actor, so none is invented), the thread's updated
     * time, the repository owner's avatar when it can be fetched, and real
     * Mark as done / Mark as read actions. Reply (inline) is added only for
     * issues and pull requests, where a comment can really be posted.
     * Returns true only when the notification was actually posted.
     */
    suspend fun show(notification: GitHubNotification, unreadTotal: Int): Boolean {
        if (!canNotify()) return false
        createChannel()
        val body = NotificationActionPolicy.reasonText(notification)
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(notification.subject.title)
            .setContentText(body)
            .setSubText(notification.repository.fullName)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(notificationIntent(notification))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setGroup(GROUP_KEY)
            .setNumber(unreadTotal)
            .setAutoCancel(true)
        NotificationActionPolicy.updatedAtMillis(notification.updatedAt)?.let { whenMillis ->
            builder.setWhen(whenMillis).setShowWhen(true)
        }
        fetchAvatar(notification.repository.owner.avatarUrl)?.let { builder.setLargeIcon(it) }
        builder.addAction(0, "Mark as done", actionIntent(NotificationActionReceiver.ACTION_DONE, notification))
        builder.addAction(0, "Mark as read", actionIntent(NotificationActionReceiver.ACTION_READ, notification))
        NotificationActionPolicy.replyNumber(notification)?.let { number ->
            val remoteInput = RemoteInput.Builder(NotificationActionReceiver.KEY_REPLY)
                .setLabel("Reply")
                .build()
            val replyAction = NotificationCompat.Action.Builder(
                0, "Reply",
                actionIntent(NotificationActionReceiver.ACTION_REPLY, notification, number)
            ).addRemoteInput(remoteInput).build()
            builder.addAction(replyAction)
        }
        manager.notify(notificationId(notification.id), builder.build())
        return true
    }

    @SuppressLint("MissingPermission")
    /** Group summary; lists the covered threads when they are known. */
    fun showSummary(unreadTotal: Int, covered: List<GitHubNotification> = emptyList()): Boolean {
        if (!canNotify() || unreadTotal <= 0) return false
        createChannel()
        val content = if (unreadTotal == 1) "1 unread GitHub notification" else "$unreadTotal unread GitHub notifications"
        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("GitHub notifications")
            .setContentText(content)
            .setContentIntent(notificationsIntent(SUMMARY_ID))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setGroup(GROUP_KEY)
            .setGroupSummary(true)
            .setNumber(unreadTotal)
            .setAutoCancel(true)
        if (covered.isNotEmpty()) {
            val inbox = NotificationCompat.InboxStyle().setSummaryText(content)
            covered.take(6).forEach { inbox.addLine("${it.repository.fullName}  ${it.subject.title}") }
            builder.setStyle(inbox)
        }
        manager.notify(SUMMARY_ID, builder.build())
        return true
    }

    private fun actionIntent(action: String, notification: GitHubNotification, replyNumber: Int? = null): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("githubrock://notification-action/${Uri.encode(notification.id)}/$action")
            putExtra(NotificationActionReceiver.EXTRA_THREAD_ID, notification.id)
            putExtra(NotificationActionReceiver.EXTRA_OWNER, notification.repository.owner.login)
            putExtra(NotificationActionReceiver.EXTRA_REPO, notification.repository.name)
            replyNumber?.let { putExtra(NotificationActionReceiver.EXTRA_NUMBER, it) }
        }
        val requestCode = ("$action-${notification.id}").hashCode()
        // RemoteInput needs a mutable PendingIntent on Android 12+.
        val flags = if (action == NotificationActionReceiver.ACTION_REPLY) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        }
        return PendingIntent.getBroadcast(context, requestCode, intent, flags)
    }

    /** Repository owner avatar, best effort; no avatar rather than a fake one. */
    private suspend fun fetchAvatar(avatarUrl: String?): Bitmap? {
        val url = avatarUrl?.takeIf { it.startsWith("https://") } ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 3000
                connection.readTimeout = 3000
                connection.inputStream.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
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
        const val GROUP_KEY = "github_notifications_group"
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

/** Pure notification presentation rules, unit-testable without Android. */
object NotificationActionPolicy {
    /**
     * Honest body line from the thread reason. The notifications API does
     * not say who acted, so this never invents an actor or an action.
     */
    fun reasonText(notification: GitHubNotification): String {
        val type = when (notification.subject.type) {
            "PullRequest" -> "pull request"
            "Issue" -> "issue"
            "Release" -> "release"
            "Discussion" -> "discussion"
            "Commit" -> "commit"
            "CheckSuite" -> "check suite"
            else -> notification.subject.type.replace('_', ' ').lowercase()
        }
        return when (notification.reason) {
            "mention" -> "You were mentioned in this $type"
            "team_mention" -> "Your team was mentioned in this $type"
            "review_requested" -> "Your review was requested on this $type"
            "assign" -> "You were assigned to this $type"
            "author" -> "New activity on your $type"
            "comment" -> "New comment on this $type"
            "state_change" -> "This $type changed state"
            "ci_activity" -> "CI activity on this $type"
            "security_alert" -> "Security alert for ${notification.repository.fullName}"
            "subscribed" -> "New activity in ${notification.repository.fullName}"
            "manual" -> "You are subscribed to this $type"
            else -> "New activity on this $type"
        }
    }

    /** Issue/PR number when an inline Reply can really post a comment. */
    fun replyNumber(notification: GitHubNotification): Int? {
        if (notification.subject.type != "Issue" && notification.subject.type != "PullRequest") return null
        return notification.target().targetId?.toIntOrNull()
    }

    fun updatedAtMillis(updatedAt: String): Long? =
        runCatching { Instant.parse(updatedAt).toEpochMilli() }.getOrNull()
}
