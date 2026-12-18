package com.sayanthrock.githubrock.data.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FirebaseGitHubAuthTest {
    @Test
    fun `firebase config requires project id, app id, and api key`() {
        assertTrue(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock", "1:123:android:abc", "AIzaTestKey"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("", "1:123:android:abc", "AIzaTestKey"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock", "", "AIzaTestKey"))
        assertFalse(FirebaseGitHubAuthConfig.isConfiguredValues("github-rock", "1:123:android:abc", ""))
    }

    @Test
    fun `firebase auth domain uses trimmed project id`() {
        assertEquals("github-rock.firebaseapp.com", FirebaseGitHubAuthConfig.authDomainFor(" github-rock "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `firebase options require complete configuration`() {
        FirebaseGitHubAuthConfig.buildOptions("", "1:123:android:abc", "AIzaTestKey")
    }

    @Test
    fun `firebase provider targets github with select_account prompt`() {
        assertEquals("github.com", FirebaseGitHubAuthClient.GITHUB_PROVIDER_ID)
        assertEquals("prompt", FirebaseGitHubAuthClient.PROMPT_PARAM)
        assertEquals("select_account", FirebaseGitHubAuthClient.PROMPT_SELECT_ACCOUNT)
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
}
