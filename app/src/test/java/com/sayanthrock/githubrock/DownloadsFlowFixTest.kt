package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.gitHubApiAssetFallbackUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DownloadsFlowFixTest {
    @Test
    fun privateRepoBrowserUrlWithoutFallbackGetsApiCandidate() {
        assertEquals(
            "https://api.github.com/repos/owner/repo/releases/assets/42",
            gitHubApiAssetFallbackUrl(
                42L, "owner/repo",
                "https://github.com/owner/repo/releases/download/v1/app.apk", null
            )
        )
    }

    @Test
    fun forgeAssetNeverGetsGitHubApiCandidate() {
        assertNull(
            gitHubApiAssetFallbackUrl(
                42L, "owner/repo",
                "https://codeberg.org/owner/repo/releases/download/v1/app.apk", null
            )
        )
    }

    @Test
    fun apiUrlAlreadyCandidateIsNotDuplicated() {
        assertNull(
            gitHubApiAssetFallbackUrl(
                42L, "owner/repo",
                "https://github.com/owner/repo/releases/download/v1/app.apk",
                "https://api.github.com/repos/owner/repo/releases/assets/42"
            )
        )
    }
}
