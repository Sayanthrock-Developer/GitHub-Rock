package com.sayanthrock.githubrock.notifications

import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.GitHubNotificationOwner
import com.sayanthrock.githubrock.core.model.GitHubNotificationRepository
import com.sayanthrock.githubrock.core.model.GitHubNotificationSubject
import com.sayanthrock.githubrock.core.model.htmlUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubNotificationSyncTest {
    private fun notification(
        id: String,
        unread: Boolean = true,
        subjectUrl: String? = null,
        updatedAt: String = "2026-12-09T00:00:00Z"
    ) = GitHubNotification(
        id = id,
        unread = unread,
        reason = "mention",
        updatedAt = updatedAt,
        subject = GitHubNotificationSubject(title = "Title $id", url = subjectUrl, type = "Issue"),
        repository = GitHubNotificationRepository(
            id = 1,
            name = "GitHub-Rock",
            fullName = "Sayanthrock-Developer/GitHub-Rock",
            owner = GitHubNotificationOwner(login = "Sayanthrock-Developer"),
            htmlUrl = "https://github.com/Sayanthrock-Developer/GitHub-Rock"
        )
    )

    @Test
    fun newNotificationsOnlyReturnsUnseenUnreadThreads() {
        val unread = listOf(notification("1"), notification("2"), notification("3", unread = false))
        val fresh = NotificationSyncPolicy.newNotifications(
            setOf(NotificationSyncPolicy.seenKey(notification("1"))), unread
        )
        assertEquals(listOf("2"), fresh.map { it.id })
    }

    @Test
    fun updatedThreadWithSameIdNotifiesAgain() {
        // Same thread id, newer updated_at: new activity must notify again.
        val seen = setOf(NotificationSyncPolicy.seenKey(notification("1")))
        val updated = notification("1", updatedAt = "2026-12-10T00:00:00Z")
        assertEquals(listOf("1"), NotificationSyncPolicy.newNotifications(seen, listOf(updated)).map { it.id })
        // Same id and same updated_at: already notified, stay quiet.
        assertEquals(emptyList<String>(), NotificationSyncPolicy.newNotifications(seen, listOf(notification("1"))).map { it.id })
    }

    @Test
    fun legacyIdOnlySeenStateIsDetectedForMigration() {
        org.junit.Assert.assertTrue(NotificationSyncPolicy.hasLegacySeenKeys(setOf("1", "2")))
        org.junit.Assert.assertFalse(NotificationSyncPolicy.hasLegacySeenKeys(setOf("1@2026-12-09T00:00:00Z")))
    }

    @Test
    fun unpostedThreadsStayEligibleForNextRun() {
        val unread = (1..8).map { notification(it.toString()) }
        val posted = unread.take(5).map(NotificationSyncPolicy::seenKey).toSet()
        val next = NotificationSyncPolicy.nextSeenKeys(emptySet(), unread, posted)
        assertEquals(posted, next)
        // The three unposted threads are still new next run.
        assertEquals(
            listOf("6", "7", "8"),
            NotificationSyncPolicy.newNotifications(next, unread).map { it.id }
        )
    }

    @Test
    fun htmlUrlConvertsApiSubjectUrlsToGitHubPages() {
        assertEquals(
            "https://github.com/Sayanthrock-Developer/GitHub-Rock/issues/12",
            notification("1", subjectUrl = "https://api.github.com/repos/Sayanthrock-Developer/GitHub-Rock/issues/12").htmlUrl()
        )
        assertEquals(
            "https://github.com/Sayanthrock-Developer/GitHub-Rock/pull/34",
            notification("2", subjectUrl = "https://api.github.com/repos/Sayanthrock-Developer/GitHub-Rock/pulls/34").htmlUrl()
        )
        assertEquals(
            "https://github.com/Sayanthrock-Developer/GitHub-Rock/commit/abc123",
            notification("3", subjectUrl = "https://api.github.com/repos/Sayanthrock-Developer/GitHub-Rock/commits/abc123").htmlUrl()
        )
        assertEquals(
            "https://github.com/Sayanthrock-Developer/GitHub-Rock",
            notification("4", subjectUrl = null).htmlUrl()
        )
    }
}
