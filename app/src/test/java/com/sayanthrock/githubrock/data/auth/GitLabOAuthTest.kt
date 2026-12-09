package com.sayanthrock.githubrock.data.auth

import java.net.URLDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class GitLabOAuthTest {

    @Test
    fun `pkce challenge is s256 of verifier`() {
        // RFC 7636 appendix B test vector.
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            GitLabOAuth.codeChallenge(verifier)
        )
    }

    @Test
    fun `generated verifier and state are url safe and unique`() {
        val first = GitLabOAuth.generateCodeVerifier()
        val second = GitLabOAuth.generateCodeVerifier()
        assertTrue(first.length in 43..128)
        assertTrue(first.all { it.isLetterOrDigit() || it in "-._~" })
        assertNotEquals(first, second)
        assertNotEquals(GitLabOAuth.generateState(), GitLabOAuth.generateState())
    }

    @Test
    fun `authorize url carries pkce state scopes and redirect`() {
        val url = GitLabOAuth.authorizeUrl("client-123", "state-abc", "challenge-xyz")
        assertTrue(url.startsWith("https://gitlab.com/oauth/authorize?"))
        val params = url.substringAfter('?').split('&').associate { pair ->
            pair.substringBefore('=') to URLDecoder.decode(pair.substringAfter('='), "UTF-8")
        }
        assertEquals("client-123", params["client_id"])
        assertEquals("githubrock://oauth/gitlab/callback", params["redirect_uri"])
        assertEquals("code", params["response_type"])
        assertEquals("state-abc", params["state"])
        assertEquals("read_user read_api", params["scope"])
        assertEquals("challenge-xyz", params["code_challenge"])
        assertEquals("S256", params["code_challenge_method"])
    }

    @Test
    fun `authorize url rejects blank client id`() {
        try {
            GitLabOAuth.authorizeUrl(" ", "state", "challenge")
            fail("Expected blank client id to be rejected")
        } catch (expected: IllegalArgumentException) {
            assertTrue(expected.message.orEmpty().contains("GITLAB_CLIENT_ID"))
        }
    }

    @Test
    fun `callback parsing reads code and state`() {
        val callback = GitLabOAuth.parseCallback(
            "githubrock://oauth/gitlab/callback?code=abc123&state=xyz"
        )
        assertEquals("abc123", callback.code)
        assertEquals("xyz", callback.state)
        assertNull(callback.error)
    }

    @Test
    fun `callback parsing reads cancellation error`() {
        val callback = GitLabOAuth.parseCallback(
            "githubrock://oauth/gitlab/callback?error=access_denied&error_description=The+user+denied&state=xyz"
        )
        assertNull(callback.code)
        assertEquals("access_denied", callback.error)
        assertEquals("The user denied", callback.errorDescription)
        assertEquals("xyz", callback.state)

        val shared = GitLabOAuth.parseCallback(
            "githubrock://oauth/callback?code=shared-code&state=shared-state"
        )
        assertEquals("shared-code", shared.code)
        assertEquals("shared-state", shared.state)

        val duplicate = GitLabOAuth.parseCallback(
            "githubrock://oauth/callback?code=one&code=two&state=xyz"
        )
        assertEquals(false, duplicate.isWellFormed)
        assertNull(duplicate.code)
    }

    @Test
    fun `token response parsing`() {
        val token = GitLabOAuth.parseTokenResponse(
            """{"access_token":"at","token_type":"Bearer","expires_in":7200,"refresh_token":"rt","created_at":1700000000,"scope":"read_user read_api"}"""
        )
        assertEquals("at", token.accessToken)
        assertEquals("rt", token.refreshToken)
        assertEquals(7200L, token.expiresInSeconds)
        assertEquals(1700000000L, token.createdAtEpochSeconds)
        assertEquals("read_user read_api", token.scope)
    }

    @Test
    fun `token error response throws with description`() {
        try {
            GitLabOAuth.parseTokenResponse(
                """{"error":"invalid_grant","error_description":"The provided authorization grant is invalid"}"""
            )
            fail("Expected token error to throw")
        } catch (expected: GitLabAuthException) {
            assertTrue(expected.message.orEmpty().contains("authorization grant is invalid"))
        }
    }

    @Test
    fun `current user parsing`() {
        val user = GitLabOAuth.parseCurrentUser(
            """{"id":42,"username":"sayanth","name":"Sayanth Rock","avatar_url":"https://gitlab.com/avatar.png","state":"active"}"""
        )
        assertEquals(42L, user.id)
        assertEquals("sayanth", user.username)
        assertEquals("Sayanth Rock", user.name)
        assertEquals("https://gitlab.com/avatar.png", user.avatarUrl)
    }
}
