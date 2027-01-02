package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.download.DownloadTokenPolicy
import com.sayanthrock.githubrock.core.navigation.MarketLink
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.data.settings.NavigationItems
import com.sayanthrock.githubrock.download.isEmptyPackageResponse
import com.sayanthrock.githubrock.download.isUnexpectedTextResponse
import com.sayanthrock.githubrock.download.shouldPublishDownloadProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Komi Store open-issue batch (#1275/#1272/#1372/#1479/#1453/#1048). */
class KomiIssuesBatchTest {

    @Test
    fun forgeTokenPreservedOnlyOnExactHttpsHost() {
        assertTrue(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "codeberg.org", "codeberg.org", 443, true, "token abc"
            )
        )
        assertTrue(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "git.example.com:8443", "git.example.com", 8443, true, "token abc"
            )
        )
        // Cross-host redirect, subdomain, port change, plaintext: strip.
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "codeberg.org", "cdn.example.net", 443, true, "token abc"
            )
        )
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "codeberg.org", "sub.codeberg.org", 443, true, "token abc"
            )
        )
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "git.example.com", "git.example.com", 8443, true, "token abc"
            )
        )
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "codeberg.org", "codeberg.org", 80, false, "token abc"
            )
        )
    }

    @Test
    fun forgeTokenNeverPreservesBearerOrUntaggedOrGitHub() {
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "codeberg.org", "codeberg.org", 443, true, "Bearer github-token"
            )
        )
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                null, "codeberg.org", 443, true, "token abc"
            )
        )
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "github.com", "github.com", 443, true, "token abc"
            )
        )
        assertFalse(
            DownloadTokenPolicy.shouldPreserveForgeToken(
                "codeberg.org", "codeberg.org", 443, true, "token "
            )
        )
    }

    @Test
    fun marketLinkParsesDetailsFormsOnly() {
        assertEquals(
            "org.example.app",
            MarketLink.parsePackageId("market://details?id=org.example.app")
        )
        assertEquals(
            "org.example.app",
            MarketLink.parsePackageId(
                "https://play.google.com/store/apps/details?id=org.example.app&hl=en"
            )
        )
        assertNull(MarketLink.parsePackageId("market://search?q=example"))
        assertNull(MarketLink.parsePackageId("market://details?id=not a package"))
        assertNull(MarketLink.parsePackageId("market://details"))
        assertNull(
            MarketLink.parsePackageId("https://example.com/store/apps/details?id=org.example.app")
        )
        assertNull(MarketLink.parsePackageId(null))
        assertTrue(MarketLink.isValidPackageId("com.example.my_app2"))
        assertFalse(MarketLink.isValidPackageId("single"))
        assertFalse(MarketLink.isValidPackageId("1com.example.app"))
    }

    @Test
    fun nightlyTagsAreNotFalseDowngrades() {
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("nightly-20261228", "nightly-20261227"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("nightly-5", "nightly-4"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("nightly-20261227", "nightly-20261228"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("dev-12", "dev-11"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("canary-3", "canary-2"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("snapshot-9", "snapshot-8"))
        assertTrue(GitHubAppUpdateRepository.sameVersion("nightly-20261228", "nightly-20261228"))
    }

    @Test
    fun emptyPackageBodyIsDeadCandidate() {
        assertTrue(isEmptyPackageResponse(200, 0L, isPackage = true))
        assertFalse(isEmptyPackageResponse(200, -1L, isPackage = true)) // chunked
        assertFalse(isEmptyPackageResponse(200, 1024L, isPackage = true))
        assertFalse(isEmptyPackageResponse(206, 0L, isPackage = true)) // resume judged by range
        assertFalse(isEmptyPackageResponse(200, 0L, isPackage = false))
    }

    @Test
    fun downloadProgressIsThrottledAndTextFilesCanDownload() {
        assertFalse(shouldPublishDownloadProgress(10_000_000L, 0L, 100_000_000L))
        assertTrue(shouldPublishDownloadProgress(1_000L, 0L, 750_000_000L))
        assertFalse(shouldPublishDownloadProgress(1_000L, 1_000L, 2_000_000_000L))
        assertFalse(isUnexpectedTextResponse("package.json", "application/json; charset=utf-8"))
        assertFalse(isUnexpectedTextResponse("index.html", "text/html"))
        assertTrue(isUnexpectedTextResponse("app.apk", "text/html"))
        assertTrue(isUnexpectedTextResponse("source.zip", "application/json"))
    }

    @Test
    fun startTabDefaultsToHomeAndValidates() {
        assertEquals("home", NavigationItems.startTabFromStored(null))
        assertEquals("home", NavigationItems.startTabFromStored(""))
        assertEquals("home", NavigationItems.startTabFromStored("bogus"))
        assertEquals("downloads", NavigationItems.startTabFromStored("downloads"))
        assertEquals("explore", NavigationItems.startTabFromStored(" explore "))
    }
}
