package com.sayanthrock.githubrock.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubAppConfigTest {
    @Test
    fun `github app client id is detected`() {
        assertTrue(GitHubAppConfig.isGitHubAppClientId("Iv23liBz9KwjI8S24igW"))
        assertFalse(GitHubAppConfig.isGitHubAppClientId("Ov23lim8WhLjeUMqvuMj"))
        assertFalse(GitHubAppConfig.isGitHubAppClientId(""))
    }

    @Test
    fun `device flow scope is offline access for github app only`() {
        assertEquals(
            "offline_access",
            GitHubAppConfig.deviceFlowScope("Iv23liBz9KwjI8S24igW", "repo workflow")
        )
        assertEquals(
            "repo workflow",
            GitHubAppConfig.deviceFlowScope("Ov23lim8WhLjeUMqvuMj", "repo workflow")
        )
    }

    @Test
    fun `authorize url uses account chooser pkce and callback`() {
        val url = GitHubAppConfig.authorizeUrl("state-value", "challenge-value")
        assertTrue(url.startsWith("https://github.com/login/oauth/authorize?"))
        assertTrue(url.contains("redirect_uri=githubrock%3A%2F%2Foauth%2Fcallback"))
        assertTrue(url.contains("state=state-value"))
        assertTrue(url.contains("scope=offline_access"))
        assertTrue(url.contains("code_challenge=challenge-value"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("prompt=select_account"))
    }

    @Test
    fun `install urls point at sayanth rock mobile`() {
        assertEquals("https://github.com/apps/sayanth-rock-mobile", GitHubAppConfig.publicPageUrl)
        assertEquals(
            "https://github.com/apps/sayanth-rock-mobile/installations/new",
            GitHubAppConfig.installUrl
        )
    }
}
