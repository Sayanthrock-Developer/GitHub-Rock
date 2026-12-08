package com.sayanthrock.githubrock.notifications

import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.GitHubNotificationOwner
import com.sayanthrock.githubrock.core.model.GitHubNotificationRepository
import com.sayanthrock.githubrock.core.model.GitHubNotificationSubject
import com.sayanthrock.githubrock.core.model.htmlUrl
import org.junit.Assert.assertEquals
import org.junit.Test

class GitHubNotificationSyncTest {
    private fun notification(id: String, unread: Boolean = true, subjectUrl: String? = null) = GitHubNotification(
        id = id,
        unread = unread,
        reason = "mention",
        updatedAt = "2026-12-09T00:00:00Z",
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
        val fresh = NotificationSyncPolicy.newNotifications(setOf("1"), unread)
        assertEquals(listOf("2"), fresh.map { it.id })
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
