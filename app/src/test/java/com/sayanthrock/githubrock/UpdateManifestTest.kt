package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.updates.UpdateCheckOutcome
import com.sayanthrock.githubrock.updates.UpdateManifests
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Shared-IP fallback: manifest validation, feed, rate-limit states. */
class UpdateManifestTest {
    private val digest = "a".repeat(64)

    @Test
    fun validManifestIsAccepted() {
        val manifest = UpdateManifests.parse(
            """{"version":"v1.2.3","asset":"app-1.2.3.apk","size":12345,"sha256":"$digest"}"""
        )
        assertEquals("v1.2.3", manifest?.version)
        assertEquals(digest, manifest?.sha256)
        assertEquals(
            "https://github.com/o/r/releases/latest/download/github-rock-update.json",
            UpdateManifests.latestDownloadUrl("o", "r", UpdateManifests.manifestNames("r").first())
        )
    }

    @Test
    fun truncatedOrMismatchedDigestIsRejected() {
        assertNull(UpdateManifests.parse(
            """{"version":"1.0","asset":"app.apk","size":10,"sha256":"abc123"}"""
        ))
        assertNull(UpdateManifests.parse(
            """{"version":"1.0","asset":"app.apk","size":10,"sha256":"${"g".repeat(64)}"}"""
        ))
        assertNull(UpdateManifests.parse(
            """{"version":"1.0","asset":"../evil.apk","size":10,"sha256":"$digest"}"""
        ))
        assertNull(UpdateManifests.parse(
            """{"version":"1.0","asset":"app.apk","size":0,"sha256":"$digest"}"""
        ))
        assertNull(UpdateManifests.parse("not json"))
    }

    @Test
    fun redirectsRestrictedToPermittedHttpsGitHubHosts() {
        assertTrue(UpdateManifests.isPermittedRedirect("https://github.com/o/r/releases/latest/download/app.apk"))
        assertTrue(UpdateManifests.isPermittedRedirect("https://release-assets.githubusercontent.com/x"))
        assertFalse(UpdateManifests.isPermittedRedirect("http://github.com/o/r"))
        assertFalse(UpdateManifests.isPermittedRedirect("https://github.com.example.com/o/r"))
        assertFalse(UpdateManifests.isPermittedRedirect("https://evil.example/app.apk"))
    }

    @Test
    fun rateLimitNeedsEvidence() {
        assertTrue(UpdateManifests.isRateLimited(429, null, null))
        assertTrue(UpdateManifests.isRateLimited(403, "API rate limit exceeded", null))
        assertTrue(UpdateManifests.isRateLimited(403, null, "0"))
        assertFalse(UpdateManifests.isRateLimited(403, "Forbidden", "59"))
        assertFalse(UpdateManifests.isRateLimited(404, "rate limit", "0"))
    }

    @Test
    fun atomFeedLatestTagAndFailedStateStayDistinct() {
        val feed = """
            <feed><entry><link href="https://github.com/o/r/releases/tag/v2.0"/></entry>
            <entry><link href="https://github.com/o/r/releases/tag/v1.0"/></entry></feed>
        """.trimIndent()
        assertEquals("v2.0", UpdateManifests.latestTagFromAtom(feed))
        assertNull(UpdateManifests.latestTagFromAtom("<feed></feed>"))
        // Stable channel skips prerelease entries in the feed.
        val betaFeed = """
            <feed><entry><link href="https://github.com/o/r/releases/tag/v2.1-beta1"/></entry>
            <entry><link href="https://github.com/o/r/releases/tag/v2.0"/></entry></feed>
        """.trimIndent()
        assertEquals("v2.1-beta1", UpdateManifests.latestTagFromAtom(betaFeed, includePrereleases = true))
        assertEquals("v2.0", UpdateManifests.latestTagFromAtom(betaFeed, includePrereleases = false))
        // Simulated rate-limited API with no manifest/feed: failed, not up to date.
        assertEquals(UpdateCheckOutcome.CheckFailed, UpdateManifests.outcome(null, checkFailed = true))
        assertEquals(UpdateCheckOutcome.UpToDate, UpdateManifests.outcome(false, checkFailed = false))
        assertEquals(UpdateCheckOutcome.UpdateAvailable, UpdateManifests.outcome(true, checkFailed = false))
    }
}
