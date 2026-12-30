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

    @Test fun dangerousScopesAreFlaggedAndNotRequested() {
        assertTrue(OAuthScopes.isDangerous("delete_repo"))
        assertTrue(OAuthScopes.isDangerous("admin:org"))
        assertFalse(OAuthScopes.isDangerous("repo"))
        val requested = GITHUB_OAUTH_SCOPES.split(' ')
        assertTrue(requested.none { OAuthScopes.isDangerous(it) })
        assertTrue("gist" in requested)
        assertFalse("delete_repo" in requested)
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
        // Full grant, including via broader normalized scopes.
        assertNull(OAuthScopes.reducedGrantNote(requested, requested))
        assertNull(
            OAuthScopes.reducedGrantNote(
                listOf("repo", "workflow", "gist", "user", "read:org", "notifications", "write:discussion", "read:project", "read:packages"),
                requested
            )
        )
        val note = OAuthScopes.reducedGrantNote(listOf("repo", "read:user"), requested)
        assertTrue(note!!.contains("workflow"))
        assertTrue(note.contains("read:org"))
    }

    @Test fun dangerousGrantedScopesWarnEvenWhenNothingIsMissing() {
        val requested = GITHUB_OAUTH_SCOPES.split(' ')
        val note = OAuthScopes.reducedGrantNote(requested + listOf("delete_repo", "admin:org"), requested)
        assertTrue(note!!.contains("dangerous permissions"))
        assertTrue(note.contains("delete_repo"))
        assertTrue(note.contains("admin:org"))
        assertEquals(listOf("delete:packages"), OAuthScopes.dangerousScopes(listOf("repo", "delete:packages")))
    }
}
