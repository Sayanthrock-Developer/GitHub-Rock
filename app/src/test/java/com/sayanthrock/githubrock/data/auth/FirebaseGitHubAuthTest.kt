package com.sayanthrock.githubrock.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseGitHubAuthTest {
    @Test
    fun `firebase config requires project id, app id, and api key`() {
        assertTrue(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock-5c804", "1:1094044672698:android:788d68bbc7f67b05469883", "AIzaSyTestKeyTestKeyTestKeyTestKey12"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock", "1:123:android:abc", "AIzaTestKey"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("YOUR_PROJECT", "1:123:android:abc123", "AIzaSyTestKeyTestKeyTestKeyTestKey12"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock-5c804", "placeholder", "AIzaSyTestKeyTestKeyTestKeyTestKey12"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("", "1:123:android:abc", "AIzaTestKey"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock", "", "AIzaTestKey"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock", "1:123:android:abc", ""))
    }

    @Test
    fun `firebase auth domain uses trimmed project id`() {
        assertEquals("github-rock.firebaseapp.com", FirebaseGitHubAuthConfig.authDomainFor(" github-rock "))
        assertEquals(
            "github-rock-5c804.firebaseapp.com",
            FirebaseGitHubAuthConfig.authDomainFor("github-rock-5c804")
        )
    }

    @Test
    fun `firebase auth handler url is exact github oauth callback`() {
        assertEquals(
            "https://github-rock-5c804.firebaseapp.com/__/auth/handler",
            FirebaseGitHubAuthConfig.authHandlerUrlFor(" github-rock-5c804 ")
        )
    }

    @Test
    fun `pending delivery guard delivers same result only once`() {
        val guard = PendingDeliveryGuard()
        val first = Any()
        val second = Any()
        assertTrue(guard.tryClaim(first))
        // Duplicate resume while in flight, and after completion, is ignored
        // so cancel/error is shown once instead of looping.
        assertFalse(guard.tryClaim(first))
        assertFalse(guard.tryClaim(second))
        guard.release()
        assertFalse(guard.tryClaim(first))
        // A genuinely new sign-in attempt can still be delivered.
        assertTrue(guard.tryClaim(second))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `firebase options require complete configuration`() {
        FirebaseGitHubAuthConfig.buildOptions("", "1:123:android:abc123", "AIzaSyTestKeyTestKeyTestKeyTestKey12")
    }

    @Test
    fun `firebase provider targets github with full requested scopes`() {
        assertEquals("github.com", FirebaseGitHubAuthClient.GITHUB_PROVIDER_ID)
        assertEquals(
            listOf("repo", "workflow", "notifications", "user", "admin:org", "gist", "project", "write:packages", "delete:packages", "delete_repo", "admin:org_hook", "admin:public_key", "admin:ssh_signing_key", "admin:gpg_key", "admin:repo_hook", "codespace", "read:audit_log", "copilot", "read:org", "read:discussion", "read:project", "read:packages", "write:discussion"),
            FirebaseGitHubAuthClient.GITHUB_SCOPES
        )
        assertTrue("delete_repo" in FirebaseGitHubAuthClient.GITHUB_SCOPES)
    }

    @Test
    fun `cancellation and network messages are user-friendly`() {
        assertEquals(
            "GitHub sign-in was cancelled.",
            FirebaseGitHubAuthClient.formatErrorMessage(IllegalStateException("The web operation was canceled by the user."))
        )
        assertEquals(
            "Network error while contacting Firebase Authentication. Check your connection and try again.",
            FirebaseGitHubAuthClient.formatErrorMessage(IllegalStateException("A network error occurred"))
        )
    }

    @Test
    fun `invalid api key message explains latest build and one-time code fallback`() {
        val msg = FirebaseGitHubAuthClient.formatErrorMessage(
            IllegalStateException("An internal error has occurred. [ API key not valid. Please pass a valid API key. ]")
        )
        assertTrue(msg.contains("latest build"))
        assertTrue(msg.contains("One-time code"))
    }

    @Test
    fun `invalid app id and cert hash messages explain firebase setup and one-time code fallback`() {
        val appIdMsg = FirebaseGitHubAuthClient.formatErrorMessage(
            IllegalStateException("An internal error has occurred. [ INVALID_APP_ID ]")
        )
        assertTrue(appIdMsg.contains("com.sayanthrock.githubrock"))
        assertTrue(appIdMsg.contains("One-time code"))

        val certMsg = FirebaseGitHubAuthClient.formatErrorMessage(
            IllegalStateException("An internal error has occurred. [ INVALID_CERT_HASH ]")
        )
        assertTrue(certMsg.contains("SHA-1"))
        assertTrue(certMsg.contains("One-time code"))

        val localizedCertMsg = FirebaseGitHubAuthClient.formatErrorMessage(
            IllegalStateException("There was an error while trying to get your package certificate hash.")
        )
        assertTrue(localizedCertMsg.contains("SHA-1"))
        assertTrue(localizedCertMsg.contains("One-time code"))
    }

    @Test
    fun `provider disabled and redirect errors explain firebase setup`() {
        val disabled = FirebaseGitHubAuthClient.formatErrorMessage(
            IllegalStateException("This operation is not allowed.")
        )
        assertTrue(disabled.contains("not enabled in Firebase"))
        assertTrue(disabled.contains("One-time code"))
        val redirect = FirebaseGitHubAuthClient.formatErrorMessage(
            IllegalStateException("redirect_uri mismatch")
        )
        assertTrue(redirect.contains("/__/auth/handler"))
    }
}
