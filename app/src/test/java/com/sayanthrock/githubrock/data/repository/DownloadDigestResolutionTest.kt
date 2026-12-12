package com.sayanthrock.githubrock.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadDigestResolutionTest {

    private val validSha = "529fd561e17e6941665bf20fb69f7aa7ea42357f27b65174abb39161d1518608"
    private val otherSha = "0".repeat(64)

    @Test
    fun resolveExpectedSha256_fallsBackToGitHubAssetDigest() {
        assertEquals(validSha, resolveExpectedSha256(null, "sha256:$validSha"))
        assertEquals(validSha, resolveExpectedSha256("  ", "SHA256:${validSha.uppercase()}"))
    }

    @Test
    fun resolveExpectedSha256_prefersExplicitChecksumOverAssetDigest() {
        assertEquals(otherSha, resolveExpectedSha256("sha256:$otherSha", "sha256:$validSha"))
        assertEquals(otherSha, resolveExpectedSha256(otherSha.uppercase(), "sha256:$validSha"))
    }

    @Test
    fun resolveExpectedSha256_ignoresNonSha256AssetDigest() {
        assertNull(resolveExpectedSha256(null, "sha512:${"a".repeat(128)}"))
        assertNull(resolveExpectedSha256(null, null))
    }

    @Test
    fun parseGitHubReleaseLookup_parsesWebReleaseUrlWithoutRepositoryFullName() {
        val lookup = parseGitHubReleaseLookup(
            sourceUrl = "https://github.com/Sayanthrock-Developer/GitHub-Rock/releases/download/v1.0.0/app.apk",
            repositoryFullName = null,
            assetId = null
        )
        assertEquals(
            GitHubReleaseLookup.ByTag("Sayanthrock-Developer", "GitHub-Rock", "v1.0.0"),
            lookup
        )
    }

    @Test
    fun parseGitHubReleaseLookup_parsesApiAssetAndCdnUrls() {
        assertEquals(
            GitHubReleaseLookup.ByAsset("owner", "repo"),
            parseGitHubReleaseLookup(
                sourceUrl = "https://api.github.com/repos/owner/repo/releases/assets/42",
                repositoryFullName = null,
                assetId = 42L
            )
        )
        assertEquals(
            GitHubReleaseLookup.ByAsset("owner", "repo"),
            parseGitHubReleaseLookup(
                sourceUrl = "https://objects.githubusercontent.com/github-production-release-asset/123",
                repositoryFullName = "owner/repo",
                assetId = 42L
            )
        )
    }

    @Test
    fun parseGitHubReleaseLookup_rejectsNonGitHubHosts() {
        assertNull(
            parseGitHubReleaseLookup(
                sourceUrl = "https://codeberg.org/owner/repo/releases/download/v1.0/app.apk",
                repositoryFullName = "owner/repo",
                assetId = null
            )
        )
        assertNull(
            parseGitHubReleaseLookup(
                sourceUrl = "https://gitlab.com/owner/repo/-/releases/v1.0/downloads/app.apk",
                repositoryFullName = "owner/repo",
                assetId = null
            )
        )
    }
}
