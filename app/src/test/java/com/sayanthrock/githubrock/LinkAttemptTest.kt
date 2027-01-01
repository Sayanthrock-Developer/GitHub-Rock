package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.LinkAttemptState
import com.sayanthrock.githubrock.ui.screens.LinkFailureClassifier
import com.sayanthrock.githubrock.ui.screens.LinkFailureKind
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkAttemptTest {

    @Test fun retryEnabledAfterFailureWithSameInput() {
        val state = LinkAttemptState(
            running = false,
            error = "Could not reach the server",
            attemptedUrl = "https://github.com/owner/repository",
            attemptedPackageName = "com.owner.app"
        )
        assertTrue(state.retryEnabled)
        assertTrue(state.isRetryFor("https://github.com/owner/repository"))
        // Editing the link is a new attempt, not a retry of the old one.
        assertFalse(state.isRetryFor("https://github.com/other/repository"))
    }

    @Test fun retryDisabledWhileAttemptRunning() {
        val state = LinkAttemptState(
            running = true,
            error = "previous failure",
            attemptedUrl = "https://github.com/owner/repository"
        )
        assertFalse(state.retryEnabled)
        assertFalse(state.isRetryFor("https://github.com/owner/repository"))
    }

    @Test fun networkFailureIsNotLabelledInvalid() {
        val (kind, text) = LinkFailureClassifier.classify(
            IOException("Unable to resolve host"), linked = false
        )
        assertEquals(LinkFailureKind.Network, kind)
        assertTrue(text.contains("not rejected as invalid"))
        assertTrue(text.contains("Retry"))
    }

    @Test fun trulyInvalidLinkStaysInvalid() {
        val (kind, text) = LinkFailureClassifier.classify(
            IllegalArgumentException("Enter a valid HTTPS GitHub repository URL."),
            linked = false
        )
        assertEquals(LinkFailureKind.InvalidLink, kind)
        assertTrue(text.startsWith("Enter a valid"))
    }

    @Test fun notFoundAndRateLimitAreDistinct() {
        val notFound = LinkFailureClassifier.classify(
            message = "HTTP 404", httpCode = 404,
            isNetworkError = false, isInvalidLink = false, linked = false
        )
        assertEquals(LinkFailureKind.NotFound, notFound.first)
        assertTrue(notFound.second.contains("Retry"))

        val rateLimited = LinkFailureClassifier.classify(
            message = "Update check failed: GitHub rate limit reached",
            httpCode = null,
            isNetworkError = false, isInvalidLink = false, linked = true
        )
        assertEquals(LinkFailureKind.RateLimited, rateLimited.first)
        assertTrue(rateLimited.second.startsWith("App linked"))
        assertTrue(rateLimited.second.contains("not invalid"))
    }

    @Test fun noReleaseAfterLinkingIsNotALinkFailure() {
        val (kind, text) = LinkFailureClassifier.classify(
            IllegalStateException("No stable release found for owner/repository."),
            linked = true
        )
        assertEquals(LinkFailureKind.NoRelease, kind)
        assertTrue(text.startsWith("App linked."))
    }
}
