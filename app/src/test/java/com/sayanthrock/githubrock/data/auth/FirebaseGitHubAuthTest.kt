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
    fun `firebase options set project auth domain and credentials`() {
        val options = FirebaseGitHubAuthConfig.buildOptions(" github-rock ", " 1:123:android:abc ", " AIzaTestKey ")
        assertEquals("github-rock", options.projectId)
        assertEquals("1:123:android:abc", options.applicationId)
        assertEquals("AIzaTestKey", options.apiKey)
    }

    @Test
    fun `firebase provider targets github with account chooser`() {
        val provider = FirebaseGitHubAuthClient.buildGitHubProvider()
        assertEquals("github.com", provider.providerId)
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
