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
        assertTrue("read:discussion" in scopes)
        assertTrue("read:project" in scopes)
        assertTrue("read:packages" in scopes)
        // Full classic permission list requested at the owner's explicit
        // instruction, including dangerous delete/admin scopes.
        assertEquals(
            listOf("repo", "workflow", "notifications", "user", "admin:org", "gist", "project", "write:packages", "delete:packages", "delete_repo", "admin:org_hook", "admin:public_key", "admin:ssh_signing_key", "admin:gpg_key", "admin:repo_hook", "codespace", "read:audit_log", "copilot", "read:org", "read:discussion", "read:project", "read:packages", "write:discussion"),
            scopes
        )
    }

    @Test fun classicTokenCreationUrlPrefillsAllScopes() {
        val url = ClassicTokenCreation.url()
        assertTrue(url.startsWith("https://github.com/settings/tokens/new?scopes="))
        assertTrue(url.endsWith("&description=GitHub-Rock"))
        // Notifications and dangerous scopes are pre-selected for the user
        // to review or uncheck on GitHub itself.
        assertTrue("notifications" in url)
        assertTrue("delete_repo" in url)
        assertTrue("admin%3Aorg" in url)
        assertEquals(
            GITHUB_OAUTH_SCOPES.split(' ').size,
            url.substringAfter("scopes=").substringBefore("&").split(',').size
        )
    }
}
