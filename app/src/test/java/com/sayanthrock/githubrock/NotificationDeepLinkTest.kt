package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.GitHubNotificationOwner
import com.sayanthrock.githubrock.core.model.GitHubNotificationRepository
import com.sayanthrock.githubrock.core.model.GitHubNotificationSubject
import com.sayanthrock.githubrock.core.model.NotificationTarget
import com.sayanthrock.githubrock.core.model.target
import com.sayanthrock.githubrock.notifications.NotificationDeepLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationDeepLinkTest {
    @Test fun subjectsOpenNativeSections() {
        assertEquals("issues", NotificationDeepLink.sectionFor("Issue", "https://api.github.com/repos/o/r/issues/1"))
        assertEquals("pulls", NotificationDeepLink.sectionFor("PullRequest", null))
        assertEquals("releases", NotificationDeepLink.sectionFor("Release", null))
        assertEquals("discussions", NotificationDeepLink.sectionFor("Discussion", null))
        assertEquals("commits", NotificationDeepLink.sectionFor("Commit", null))
        assertEquals("actions", NotificationDeepLink.sectionFor("CheckSuite", null))
        assertNull(NotificationDeepLink.sectionFor("RepositoryVulnerabilityAlert", null))
    }

    @Test fun exactTargetsParseFromSubjectUrl() {
        fun notif(type: String, url: String) = GitHubNotification(
            id = "1", unread = true, reason = "mention", updatedAt = "",
            subject = GitHubNotificationSubject("t", url, type = type),
            repository = GitHubNotificationRepository(1, "r", "o/r", GitHubNotificationOwner("o"))
        )
        assertEquals(NotificationTarget("issues", "42"), notif("Issue", "https://api.github.com/repos/o/r/issues/42").target())
        assertEquals(NotificationTarget("pulls", "7"), notif("PullRequest", "https://api.github.com/repos/o/r/pulls/7").target())
        assertEquals(NotificationTarget("releases", "99"), notif("Release", "https://api.github.com/repos/o/r/releases/99").target())
        assertEquals(NotificationTarget("discussions", "3"), notif("Discussion", "https://api.github.com/repos/o/r/discussions/3").target())
        assertEquals(NotificationTarget("commits", "abc123"), notif("Commit", "https://api.github.com/repos/o/r/commits/abc123").target())
        // Trailing slash / query must not lose the exact item.
        assertEquals(NotificationTarget("issues", "42"), notif("Issue", "https://api.github.com/repos/o/r/issues/42/?x=1").target())
        // Check suites open the exact checks reader, not only Actions.
        assertEquals(NotificationTarget("actions", "555"), notif("CheckSuite", "https://api.github.com/repos/o/r/check-suites/555").target())
        // A github.com page URL still resolves to the exact item.
        assertEquals(NotificationTarget("pulls", "7"), notif("PullRequest", "https://github.com/o/r/pull/7").target())
        assertEquals(NotificationTarget("commits", "abc123"), notif("Commit", "https://github.com/o/r/commit/abc123").target())
    }
}
