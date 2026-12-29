package com.sayanthrock.githubrock.notifications

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.data.repository.GitHubNotificationsRepository
import com.sayanthrock.githubrock.data.settings.AppPreferences
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first

/** Pure diff logic so new-thread detection is unit-testable. */
object NotificationSyncPolicy {
    fun newNotifications(seenIds: Set<String>, unread: List<GitHubNotification>): List<GitHubNotification> =
        unread.filter { it.unread && it.id !in seenIds }
}

/**
 * Background check for new GitHub notifications. Runs periodically (see
 * [NotificationSyncScheduler]); no-ops for guests, signed-out users, and when
 * the user turned app notifications off in Settings.
 */
@HiltWorker
class NotificationSyncWorker @AssistedInject constructor(
    @Assisted context: Context,
    @Assisted params: WorkerParameters,
    private val repository: GitHubNotificationsRepository,
    private val preferences: AppPreferences,
    private val tokenStore: TokenStore,
    private val notifications: GitHubNotificationManager
) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        if (!preferences.notificationsEnabled.first()) return Result.success()
        if (tokenStore.guestMode() || tokenStore.read()?.accessToken.isNullOrBlank()) return Result.success()
        if (!notifications.canNotify()) return Result.success()
        return try {
            val unread = repository.loadUnread()
            val accountKey = tokenStore.accounts()
                .firstOrNull { it.id == tokenStore.activeAccountId() }?.login
                ?.lowercase() ?: "account"
            val prefix = "$accountKey:"
            val seen = preferences.notificationSeenIds.first()
            val seenForAccount = seen.filter { it.startsWith(prefix) }
                .map { it.removePrefix(prefix) }.toSet()
            // Only mark threads as seen when their notification was really
            // posted. If permission/channel state changed mid-run and a post
            // was blocked, leave the seen set untouched so the next run can
            // still notify instead of silently swallowing the threads.
            val posted = if (seenForAccount.isEmpty()) {
                // First sync for this account: one summary instead of a burst
                // of notifications for every old unread thread.
                unread.isEmpty() || notifications.showSummary(unread.size)
            } else {
                NotificationSyncPolicy.newNotifications(seenForAccount, unread)
                    .take(MAX_INDIVIDUAL)
                    .all { notifications.show(it, unread.size) }
            }
            if (posted) {
                val updated = (seen.filterNot { it.startsWith(prefix) } +
                    unread.map { prefix + it.id }).takeLast(MAX_SEEN)
                preferences.setNotificationSeenIds(updated.toSet())
            }
            Result.success()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Throwable) {
            if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.success()
        }
    }

    private companion object {
        const val MAX_INDIVIDUAL = 5
        const val MAX_SEEN = 300
        const val MAX_ATTEMPTS = 3
    }
}
