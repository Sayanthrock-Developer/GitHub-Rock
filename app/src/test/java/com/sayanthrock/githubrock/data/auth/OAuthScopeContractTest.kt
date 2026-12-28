package com.sayanthrock.githubrock.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OAuthScopeContractTest {
    @Test fun deviceFlowRequestsTheScopesRequiredByNativeFeatures() {
        val scopes = GITHUB_OAUTH_SCOPES.split(' ')

        assertEquals(scopes.distinct(), scopes)
        assertTrue("repo" in scopes)
        assertTrue("workflow" in scopes)
        assertTrue("gist" in scopes)
        // `user` includes read:user, user:email and user:follow.
        assertTrue("user" in scopes)
        // `write:org` includes read:org.
        assertTrue("write:org" in scopes)
        assertTrue("notifications" in scopes)
        assertTrue("write:discussion" in scopes)
        assertTrue("project" in scopes)
        // `write:packages` includes read:packages.
        assertTrue("write:packages" in scopes)
        // Dangerous scopes are never requested.
        assertTrue(scopes.none { it == "delete_repo" || it.startsWith("admin:") })
    }
}
