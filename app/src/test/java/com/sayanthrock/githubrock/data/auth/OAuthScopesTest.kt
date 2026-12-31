package com.sayanthrock.githubrock.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OAuthScopesTest {
    @Test fun normalizedScopesSatisfyNarrowerOnes() {
        assertTrue(OAuthScopes.satisfies(listOf("user"), "user:email"))
        assertTrue(OAuthScopes.satisfies(listOf("user"), "user:follow"))
        assertTrue(OAuthScopes.satisfies(listOf("repo"), "public_repo"))
        assertTrue(OAuthScopes.satisfies(listOf("repo"), "security_events"))
        assertTrue(OAuthScopes.satisfies(listOf("write:org"), "read:org"))
        assertTrue(OAuthScopes.satisfies(listOf("project"), "read:project"))
        assertFalse(OAuthScopes.satisfies(listOf("public_repo"), "repo"))
        assertFalse(OAuthScopes.satisfies(listOf("read:user"), "user:email"))
    }

    @Test fun missingScopesReportsReducedGrant() {
        assertEquals(
            listOf("workflow", "gist"),
            OAuthScopes.missingScopes(listOf("repo", "read:user"), listOf("repo", "workflow", "gist"))
        )
        assertEquals(
            emptyList<String>(),
            OAuthScopes.missingScopes(listOf("user", "repo"), listOf("user:email", "public_repo"))
        )
    }

    @Test fun dangerousScopesAreFlaggedAndRequestedInFullList() {
        assertTrue(OAuthScopes.isDangerous("delete_repo"))
        assertTrue(OAuthScopes.isDangerous("admin:org"))
        assertFalse(OAuthScopes.isDangerous("repo"))
        val requested = GITHUB_OAUTH_SCOPES.split(' ')
        assertTrue("gist" in requested)
        assertTrue("delete_repo" in requested)
        assertTrue("delete:packages" in requested)
        assertTrue("admin:org" in requested)
        assertTrue("codespace" in requested)
        assertTrue("copilot" in requested)
        assertTrue("write:discussion" in requested)
    }

    @Test fun grantedScopesParseSpaceAndCommaForms() {
        assertEquals(
            listOf("repo", "user:email"),
            OAuthScopes.parseGrantedScopes("repo user:email")
        )
        assertEquals(
            listOf("repo", "user:email"),
            OAuthScopes.parseGrantedScopes("repo, user:email")
        )
        assertEquals(emptyList<String>(), OAuthScopes.parseGrantedScopes(null))
        assertEquals(emptyList<String>(), OAuthScopes.parseGrantedScopes("  "))
    }

    @Test fun reducedGrantNoteOnlyForClassicReducedGrants() {
        val requested = GITHUB_OAUTH_SCOPES.split(' ')
        // GitHub App / fine-grained tokens report no classic scopes.
        assertNull(OAuthScopes.reducedGrantNote(emptyList(), requested))
        assertNull(OAuthScopes.reducedGrantNote(listOf("offline_access"), requested))
        // A reduced classic grant (old narrower list) is reported, with
        // the dangerous-permission warning when those scopes are present.
        val reduced = OAuthScopes.reducedGrantNote(
            listOf("repo", "workflow", "gist", "user", "read:org", "notifications", "read:discussion", "read:project", "read:packages"),
            requested
        )
        assertTrue(reduced!!.contains("admin:org"))
        val note = OAuthScopes.reducedGrantNote(listOf("repo", "read:user"), requested)
        assertTrue(note!!.contains("workflow"))
        assertTrue(note.contains("read:org"))
    }

    @Test fun requestedDangerousScopesDoNotWarnAfterApproval() {
        val requested = GITHUB_OAUTH_SCOPES.split(' ')
        // The full permission list is requested by the app and approved on
        // GitHub during sign-in, so it must not alarm again on Home.
        assertNull(OAuthScopes.reducedGrantNote(requested, requested))
        assertEquals(listOf("delete:packages"), OAuthScopes.dangerousScopes(listOf("repo", "delete:packages")))
    }

    @Test fun unexpectedDangerousScopesStillWarn() {
        val note = OAuthScopes.reducedGrantNote(
            listOf("repo", "read:user", "delete_repo", "admin:org"),
            listOf("repo", "read:user")
        )
        assertTrue(note!!.contains("extra dangerous permissions"))
        assertTrue(note.contains("delete_repo"))
        assertTrue(note.contains("admin:org"))
    }
}
