package com.sayanthrock.githubrock.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OAuthCallbackSecurityTest {

    @Test
    fun `shared callback routes by independently matching state`() {
        assertEquals(
            OAuthProvider.GitHub,
            OAuthCallbackSecurity.providerForSharedCallback(
                state = "github-state",
                pendingGitHubState = "github-state",
                pendingGitLabState = "gitlab-state"
            )
        )
        assertEquals(
            OAuthProvider.GitLab,
            OAuthCallbackSecurity.providerForSharedCallback(
                state = "gitlab-state",
                pendingGitHubState = "github-state",
                pendingGitLabState = "gitlab-state"
            )
        )
        assertNull(
            OAuthCallbackSecurity.providerForSharedCallback(
                state = "unexpected-state",
                pendingGitHubState = "github-state",
                pendingGitLabState = "gitlab-state"
            )
        )
        assertNull(
            OAuthCallbackSecurity.providerForSharedCallback(
                state = null,
                pendingGitHubState = "github-state",
                pendingGitLabState = "gitlab-state"
            )
        )
    }

    @Test
    fun `state comparison rejects blank and mismatched values`() {
        assertTrue(OAuthCallbackSecurity.constantTimeEquals("state-abc", "state-abc"))
        assertFalse(OAuthCallbackSecurity.constantTimeEquals("state-abc", "state-abd"))
        assertFalse(OAuthCallbackSecurity.constantTimeEquals("state-abc", null))
        assertFalse(OAuthCallbackSecurity.constantTimeEquals(null, "state-abc"))
        assertFalse(OAuthCallbackSecurity.constantTimeEquals("", ""))
    }

    @Test
    fun `pending callback expires after ten minutes`() {
        val created = 1_000_000L
        assertTrue(OAuthCallbackSecurity.isPendingFresh(created, created))
        assertTrue(
            OAuthCallbackSecurity.isPendingFresh(
                created,
                created + OAuthCallbackSecurity.CALLBACK_TTL_MS
            )
        )
        assertFalse(
            OAuthCallbackSecurity.isPendingFresh(
                created,
                created + OAuthCallbackSecurity.CALLBACK_TTL_MS + 1
            )
        )
        assertFalse(OAuthCallbackSecurity.isPendingFresh(0L, created))
        assertFalse(OAuthCallbackSecurity.isPendingFresh(created + 1, created))
    }

    @Test
    fun `duplicate callback is acquired only once`() {
        val gate = OAuthCallbackGate()
        val fingerprint = OAuthCallbackSecurity.fingerprint(
            OAuthProvider.GitHub, "state", "code", null
        )
        assertFalse(gate.isProcessed(fingerprint, 1_000L))
        assertTrue(gate.tryAcquire(fingerprint, 1_000L))
        assertTrue(gate.isProcessed(fingerprint, 2_000L))
        assertFalse(gate.tryAcquire(fingerprint, 2_000L))

        val restored = OAuthCallbackGate()
        restored.restore(gate.snapshot(2_000L), 2_000L)
        assertFalse(restored.tryAcquire(fingerprint, 3_000L))
        assertTrue(
            restored.tryAcquire(
                fingerprint,
                1_000L + OAuthCallbackSecurity.CALLBACK_TTL_MS + 1
            )
        )
    }

    @Test
    fun `strict parser rejects duplicates fragments and malformed encoding`() {
        assertNull(
            OAuthCallbackSecurity.parseQuery(
                "githubrock://oauth/callback?code=one&code=two&state=xyz"
            )
        )
        assertNull(
            OAuthCallbackSecurity.parseQuery(
                "githubrock://oauth/callback#code=abc&state=xyz"
            )
        )
        assertNull(
            OAuthCallbackSecurity.parseQuery(
                "githubrock://oauth/callback?code=%ZZ&state=xyz"
            )
        )
        assertNull(
            OAuthCallbackSecurity.parseQuery("githubrock://oauth/callback?code")
        )
        assertEquals(
            mapOf("code" to "abc", "state" to "xyz"),
            OAuthCallbackSecurity.parseQuery(
                "githubrock://oauth/callback?code=abc&state=xyz"
            )
        )
    }

    @Test
    fun `cancellation and expired code messages are clear`() {
        assertEquals(
            "GitHub login was cancelled.",
            OAuthCallbackSecurity.gitHubCallbackError("access_denied", "ignored")
        )
        assertTrue(
            OAuthCallbackSecurity.gitHubCallbackError("bad_verification_code", null)
                .contains("expired")
        )
        assertEquals(
            "GitLab login was cancelled.",
            OAuthCallbackSecurity.gitLabCallbackError("access_denied", "ignored")
        )
        assertTrue(
            OAuthCallbackSecurity.gitLabCallbackError("invalid_grant", null)
                .contains("expired")
        )
    }

    @Test
    fun `gitlab shared redirect is supported only when explicitly configured`() {
        assertEquals(GitLabOAuth.REDIRECT_URI, GitLabOAuth.supportedRedirectUri(null))
        assertEquals(
            GitLabOAuth.SHARED_REDIRECT_URI,
            GitLabOAuth.supportedRedirectUri("githubrock://oauth/callback")
        )
        assertEquals(
            GitLabOAuth.REDIRECT_URI,
            GitLabOAuth.supportedRedirectUri("https://example.com/callback")
        )
        val url = GitLabOAuth.authorizeUrl(
            clientId = "client-123",
            state = "state-abc",
            codeChallenge = "challenge-xyz",
            redirectUri = GitLabOAuth.SHARED_REDIRECT_URI
        )
        assertTrue(url.contains("redirect_uri=githubrock%3A%2F%2Foauth%2Fcallback"))
    }
}
