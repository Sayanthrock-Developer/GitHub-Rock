package com.sayanthrock.githubrock.core.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GitHubInAppRouteTest {
    @Test fun homeAndQueuesStayInApp() {
        assertEquals("home", gitHubInAppRoute("https://github.com/"))
        assertEquals("notifications", gitHubInAppRoute("https://github.com/notifications"))
        assertEquals("explore", gitHubInAppRoute("https://github.com/explore"))
        assertEquals("explore", gitHubInAppRoute("https://github.com/trending"))
    }

    @Test fun repositoryAndSectionsStayInApp() {
        assertEquals("repo/SayanthRock/rockchat", gitHubInAppRoute("https://github.com/SayanthRock/rockchat"))
        assertEquals("repo/o/r/issues/12", gitHubInAppRoute("https://github.com/o/r/issues/12"))
        assertEquals("repo/o/r/pulls/3", gitHubInAppRoute("https://github.com/o/r/pull/3"))
        assertEquals("release/o/r/v1.0", gitHubInAppRoute("https://github.com/o/r/releases/tag/v1.0"))
        assertEquals("build-details/o/r/99", gitHubInAppRoute("https://github.com/o/r/actions/runs/99"))
        assertEquals("repo/o/r/code", gitHubInAppRoute("https://github.com/o/r/blob/main/README.md"))
    }

    @Test fun profileStaysInApp() {
        assertEquals("native-profile/SayanthRock/repositories", gitHubInAppRoute("https://github.com/SayanthRock"))
        assertEquals("native-profile/SayanthRock/followers", gitHubInAppRoute("https://github.com/SayanthRock?tab=followers"))
    }

    @Test fun webOnlyPagesStayOnWeb() {
        assertNull(gitHubInAppRoute("https://github.com/settings/security"))
        assertNull(gitHubInAppRoute("https://github.com/settings/billing"))
        assertNull(gitHubInAppRoute("https://github.com/codespaces"))
        assertNull(gitHubInAppRoute("https://github.com/marketplace"))
        assertNull(gitHubInAppRoute("https://example.com/o/r"))
        assertNull(gitHubInAppRoute("https://github.com/o/r/wiki"))
    }
}
