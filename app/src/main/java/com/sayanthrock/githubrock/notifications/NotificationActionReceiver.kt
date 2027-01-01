package com.sayanthrock.githubrock.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.RemoteInput
import com.sayanthrock.githubrock.data.repository.GitHubNotificationsRepository
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Real actions from a GitHub notification: Mark as done (DELETE thread),
 * Mark as read (PATCH thread) and inline Reply (posts a comment on the
 * issue/pull request, then marks the thread read). The notification is
 * cancelled only when GitHub confirms success; on failure it stays, so a
 * tap never silently pretends the action happened. These calls need the
 * classic OAuth `notifications` scope; a GitHub App token cannot use the
 * Notifications API, and then the action simply fails honestly.
 * Register in AndroidManifest (exported=false).
 */
class NotificationActionReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface NotificationActionEntryPoint {
        fun notificationsRepository(): GitHubNotificationsRepository
        fun gitHubNotificationManager(): GitHubNotificationManager
    }

    override fun onReceive(context: Context, intent: Intent) {
        val threadId = intent.getStringExtra(EXTRA_THREAD_ID)?.takeIf(String::isNotBlank) ?: return
        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext, NotificationActionEntryPoint::class.java
        )
        val repository = entryPoint.notificationsRepository()
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val ok = when (intent.action) {
                    ACTION_DONE -> repository.markDone(threadId)
                    ACTION_READ -> repository.markRead(threadId)
                    ACTION_REPLY -> {
                        val owner = intent.getStringExtra(EXTRA_OWNER).orEmpty()
                        val repo = intent.getStringExtra(EXTRA_REPO).orEmpty()
                        val number = intent.getIntExtra(EXTRA_NUMBER, -1)
                        val body = RemoteInput.getResultsFromIntent(intent)
                            ?.getCharSequence(KEY_REPLY)?.toString()?.trim().orEmpty()
                        if (owner.isBlank() || repo.isBlank() || number <= 0 || body.isBlank()) {
                            false
                        } else if (repository.replyToThread(owner, repo, number, body)) {
                            repository.markRead(threadId)
                            true
                        } else {
                            false
                        }
                    }
                    else -> false
                }
                if (ok) entryPoint.gitHubNotificationManager().cancel(threadId)
            } catch (_: Throwable) {
                // Leave the notification in place; nothing was confirmed.
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.sayanthrock.githubrock.action.NOTIFICATION_DONE"
        const val ACTION_READ = "com.sayanthrock.githubrock.action.NOTIFICATION_READ"
        const val ACTION_REPLY = "com.sayanthrock.githubrock.action.NOTIFICATION_REPLY"
        const val EXTRA_THREAD_ID = "notification_thread_id"
        const val EXTRA_OWNER = "notification_owner"
        const val EXTRA_REPO = "notification_repo"
        const val EXTRA_NUMBER = "notification_number"
        const val KEY_REPLY = "notification_reply_text"
    }
}
