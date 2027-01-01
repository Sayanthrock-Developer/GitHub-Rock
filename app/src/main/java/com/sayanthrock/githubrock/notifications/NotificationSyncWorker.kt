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
    /**
     * A GitHub notification thread keeps the same id when new activity
     * arrives on the same issue/PR/discussion; only updated_at changes.
     * Keying seen state by id alone therefore swallowed every follow-up
     * notification. The seen key is id + updated_at.
     */
    fun seenKey(notification: GitHubNotification): String =
        notification.id + "@" + notification.updatedAt

    fun newNotifications(seenKeys: Set<String>, unread: List<GitHubNotification>): List<GitHubNotification> =
        unread.filter { it.unread && seenKey(it) !in seenKeys && it.id !in seenKeys }

    /** True when stored seen state predates id@updated_at keys. */
    fun hasLegacySeenKeys(seenKeys: Set<String>): Boolean = seenKeys.any { "@" !in it }

    /**
     * Seen state after a run. Only threads that were really posted (or
     * covered by a posted summary) become seen; unposted new threads stay
     * eligible for the next run instead of being silently swallowed when
     * more than the individual-post cap arrived at once.
     */
    fun nextSeenKeys(
        previousSeenKeys: Set<String>,
        unread: List<GitHubNotification>,
        postedKeys: Set<String>
    ): Set<String> {
        val currentKeys = unread.map(::seenKey).toSet()
        return (previousSeenKeys.filter { it in currentKeys } + postedKeys)
            .filter { it in currentKeys }
            .toSet()
    }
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
            val postedKeys = mutableSetOf<String>()
            val posted = when {
                seenForAccount.isEmpty() -> {
                    // First sync for this account: one summary instead of a
                    // burst of notifications for every old unread thread.
                    val summaryPosted = unread.isEmpty() || notifications.showSummary(unread.size, unread)
                    if (summaryPosted) postedKeys += unread.map(NotificationSyncPolicy::seenKey)
                    summaryPosted
                }
                NotificationSyncPolicy.hasLegacySeenKeys(seenForAccount) -> {
                    // Upgrade from id-only seen state: adopt the current
                    // unread threads at their current updated_at without a
                    // burst, so the next activity on any of them (new
                    // updated_at) notifies normally.
                    postedKeys += unread.map(NotificationSyncPolicy::seenKey)
                    true
                }
                else -> {
                    val fresh = NotificationSyncPolicy.newNotifications(seenForAccount, unread)
                    val individual = fresh.take(MAX_INDIVIDUAL)
                    var allPosted = true
                    for (notification in individual) {
                        if (notifications.show(notification, unread.size)) {
                            postedKeys += NotificationSyncPolicy.seenKey(notification)
                        } else {
                            allPosted = false
                            break
                        }
                    }
                    // Anything past the individual cap gets one summary so
                    // it is announced, not swallowed.
                    if (allPosted && fresh.size > individual.size) {
                        if (notifications.showSummary(fresh.size - individual.size, fresh.drop(individual.size))) {
                            postedKeys += fresh.drop(individual.size)
                                .map(NotificationSyncPolicy::seenKey)
                        } else {
                            allPosted = false
                        }
                    }
                    allPosted
                }
            }
            if (posted || postedKeys.isNotEmpty()) {
                val nextForAccount = NotificationSyncPolicy.nextSeenKeys(
                    previousSeenKeys = seenForAccount,
                    unread = unread,
                    postedKeys = postedKeys
                )
                val updated = (seen.filterNot { it.startsWith(prefix) } +
                    nextForAccount.map { prefix + it }).takeLast(MAX_SEEN)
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
