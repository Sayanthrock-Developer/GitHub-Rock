package com.sayanthrock.githubrock.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubLoginOptionsTest {
    @Test
    fun pkceChallengeIsS256OfVerifier() {
        // RFC 7636 appendix B test vector.
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        assertEquals(
            "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM",
            GitHubPkce.codeChallenge(verifier)
        )
    }

    @Test
    fun generatedVerifierAndStateAreUrlSafeAndUnique() {
        val first = GitHubPkce.generateCodeVerifier()
        val second = GitHubPkce.generateCodeVerifier()
        assertTrue(first.length in 43..128)
        assertTrue(first.all { it.isLetterOrDigit() || it == '-' || it == '_' })
        assertNotEquals(first, second)
        assertNotEquals(GitHubPkce.generateState(), GitHubPkce.generateState())
    }

    @Test
    fun callbackParserReadsCodeStateAndErrors() {
        val ok = GitHubOAuthCallbackParser.parse("githubrock://oauth/callback?code=abc123&state=xyz")
        assertEquals("abc123", ok.code)
        assertEquals("xyz", ok.state)
        assertNull(ok.error)

        val denied = GitHubOAuthCallbackParser.parse(
            "githubrock://oauth/callback?error=access_denied&error_description=User+denied&state=xyz"
        )
        assertNull(denied.code)
        assertEquals("access_denied", denied.error)
        assertEquals("User denied", denied.errorDescription)

        val duplicate = GitHubOAuthCallbackParser.parse(
            "githubrock://oauth/callback?code=one&code=two&state=xyz"
        )
        assertEquals(false, duplicate.isWellFormed)
        assertNull(duplicate.code)
    }

    @Test
    fun personalAccessTokenNormalization() {
        assertEquals("ghp_12345678901234567890", PersonalAccessTokens.normalize("  ghp_12345678901234567890  "))
        assertEquals("github_pat_12345678901234567890", PersonalAccessTokens.normalize("Bearer github_pat_12345678901234567890"))
        assertNull(PersonalAccessTokens.normalize("short"))
        assertNull(PersonalAccessTokens.normalize("has spaces in the middle of token"))
        assertNull(PersonalAccessTokens.normalize(""))
    }

    @Test
    fun personalAccessTokenValidationParsing() {
        val validation = PersonalAccessTokens.parseValidation(
            """{"login":"octocat","name":"The Octocat","avatar_url":"https://example.com/a.png"}""",
            "repo, workflow, read:user"
        )
        assertEquals("octocat", validation?.login)
        assertEquals("The Octocat", validation?.name)
        assertEquals(listOf("repo", "workflow", "read:user"), validation?.scopes)
        assertNull(PersonalAccessTokens.parseValidation("""{"message":"Bad credentials"}""", null))
        assertEquals(emptyList<String>(), PersonalAccessTokens.parseScopes(null))
    }
}
