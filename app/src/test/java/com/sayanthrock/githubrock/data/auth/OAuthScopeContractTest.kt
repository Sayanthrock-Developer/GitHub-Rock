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
        assertTrue("read:org" in scopes)
        assertTrue("notifications" in scopes)
        // Discussions/packages are list/open only in-app; Projects board
        // editing (status moves, add item, draft item) needs project write.
        assertTrue("read:discussion" in scopes)
        assertTrue("project" in scopes)
        assertTrue("read:packages" in scopes)
        // Broader write/admin/delete scopes are never requested.
        assertTrue(scopes.none {
            it in setOf("write:org", "write:discussion", "write:packages", "delete_repo", "delete:packages") ||
                it.startsWith("admin:")
        })
    }
}
