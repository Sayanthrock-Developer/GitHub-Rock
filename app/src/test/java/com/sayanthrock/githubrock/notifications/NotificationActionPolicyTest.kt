package com.sayanthrock.githubrock.notifications

import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.GitHubNotificationOwner
import com.sayanthrock.githubrock.core.model.GitHubNotificationRepository
import com.sayanthrock.githubrock.core.model.GitHubNotificationSubject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationActionPolicyTest {
    private fun notification(type: String, url: String?, reason: String = "subscribed") =
        GitHubNotification(
            id = "1",
            unread = true,
            reason = reason,
            updatedAt = "2027-01-01T09:00:00Z",
            subject = GitHubNotificationSubject(title = "Release v0.4.7", url = url, type = type),
            repository = GitHubNotificationRepository(
                id = 1,
                name = "GitHub-Rock",
                fullName = "Sayanthrock-Developer/GitHub-Rock",
                owner = GitHubNotificationOwner(login = "Sayanthrock-Developer")
            )
        )

    @Test fun replyOnlyForIssuesAndPullRequests() {
        assertEquals(
            12,
            NotificationActionPolicy.replyNumber(
                notification("Issue", "https://api.github.com/repos/o/r/issues/12")
            )
        )
        assertEquals(
            34,
            NotificationActionPolicy.replyNumber(
                notification("PullRequest", "https://api.github.com/repos/o/r/pulls/34")
            )
        )
        // A release thread cannot take a comment reply, so no Reply action.
        assertNull(
            NotificationActionPolicy.replyNumber(
                notification("Release", "https://api.github.com/repos/o/r/releases/56")
            )
        )
    }

    @Test fun reasonTextNeverInventsAnActor() {
        assertEquals(
            "New activity in Sayanthrock-Developer/GitHub-Rock",
            NotificationActionPolicy.reasonText(notification("Release", null))
        )
        assertEquals(
            "You were mentioned in this pull request",
            NotificationActionPolicy.reasonText(notification("PullRequest", null, reason = "mention"))
        )
    }

    @Test fun updatedAtParsesToMillis() {
        assertEquals(1798794000000L, NotificationActionPolicy.updatedAtMillis("2027-01-01T09:00:00Z"))
        assertNull(NotificationActionPolicy.updatedAtMillis("not-a-date"))
    }
}
