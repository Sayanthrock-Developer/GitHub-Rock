package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.notifications.NotificationDeepLink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationDeepLinkTest {
    @Test fun subjectsOpenNativeSections() {
        assertEquals("issues", NotificationDeepLink.sectionFor("Issue", "https://api.github.com/repos/o/r/issues/1"))
        assertEquals("pulls", NotificationDeepLink.sectionFor("PullRequest", null))
        assertEquals("releases", NotificationDeepLink.sectionFor("Release", null))
        assertEquals("code", NotificationDeepLink.sectionFor("Discussion", null))
        assertEquals("code", NotificationDeepLink.sectionFor("Commit", null))
        assertEquals("actions", NotificationDeepLink.sectionFor("CheckSuite", null))
        assertNull(NotificationDeepLink.sectionFor("RepositoryVulnerabilityAlert", null))
    }
}
