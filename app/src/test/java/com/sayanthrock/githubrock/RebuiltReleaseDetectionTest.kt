package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RebuiltReleaseDetectionTest {
    private fun asset(id: Long, size: Long, digest: String?, updatedAt: String) = ReleaseAsset(
        id = id, name = "app.apk", size = size,
        downloadUrl = "https://api.github.com/assets/$id",
        browserDownloadUrl = "https://github.com/owner/app/releases/download/v1.0.0/app.apk",
        digest = digest, updatedAt = updatedAt
    )

    private val installed = TrackedAppEntity(
        id = 1L, sourceUrl = "https://github.com/owner/app", owner = "owner", repository = "app",
        packageName = "com.example.app", installedVersionName = "1.0.0",
        latestVersionName = "v1.0.0",
        latestApkUrl = "https://github.com/owner/app/releases/download/v1.0.0/app.apk",
        latestAssetId = 10L, latestAssetName = "app.apk", latestAssetSize = 1_000_000L,
        latestAssetUpdatedAt = "2026-12-01T00:00:00Z",
        latestAssetDigest = "sha256:aaaa", enabled = true
    )

    @Test
    fun changedFileSameVersionIsRebuiltUpdateWithSizeAndVerification() {
        val rebuilt = asset(11L, 1_200_000L, "sha256:bbbb", "2026-12-10T00:00:00Z")
        assertTrue(GitHubAppUpdateRepository.isRebuiltRelease(installed, "v1.0.0", rebuilt))
        val pending = installed.copy(
            latestAssetId = rebuilt.id, latestAssetSize = rebuilt.size,
            latestAssetDigest = rebuilt.digest, latestAssetUpdatedAt = rebuilt.updatedAt,
            rebuiltUpdateAvailable = true
        )
        assertTrue(hasPendingAppUpdate(pending))
        assertEquals("1.1 MB", GitHubAppUpdateRepository.formatAssetSize(pending.latestAssetSize))
        assertTrue(GitHubAppUpdateRepository.verificationLabel(pending.latestAssetDigest).contains("verified after download"))
        assertTrue(GitHubAppUpdateRepository.verificationLabel(null).contains("not verified"))
    }

    @Test
    fun unchangedFileProducesNoUpdatePrompt() {
        val same = asset(10L, 1_000_000L, "sha256:aaaa", "2026-12-01T00:00:00Z")
        assertFalse(GitHubAppUpdateRepository.isRebuiltRelease(installed, "v1.0.0", same))
        assertFalse(hasPendingAppUpdate(installed))
        // First sighting (no stored identity) never prompts.
        assertFalse(GitHubAppUpdateRepository.isRebuiltRelease(
            installed.copy(latestAssetId = null, latestAssetDigest = null, latestAssetSize = null, latestAssetUpdatedAt = null),
            "v1.0.0", asset(99L, 5L, "sha256:cccc", "2026-12-11T00:00:00Z")))
    }

    @Test
    fun skippedRebuiltFileStaysHiddenButFutureUpdateShows() {
        val rebuilt = asset(11L, 1_200_000L, "sha256:bbbb", "2026-12-10T00:00:00Z")
        val identity = GitHubAppUpdateRepository.assetIdentity(rebuilt)
        val skipped = installed.copy(
            latestAssetId = rebuilt.id, latestAssetSize = rebuilt.size,
            latestAssetDigest = rebuilt.digest, latestAssetUpdatedAt = rebuilt.updatedAt,
            rebuiltUpdateAvailable = false, skippedAssetIdentity = identity
        )
        assertFalse(GitHubAppUpdateRepository.isRebuiltRelease(skipped, "v1.0.0", rebuilt))
        assertFalse(hasPendingAppUpdate(skipped))
        // A later, different rebuild of the same version still surfaces.
        val newerRebuild = asset(12L, 1_300_000L, "sha256:dddd", "2026-12-12T00:00:00Z")
        assertTrue(GitHubAppUpdateRepository.isRebuiltRelease(skipped, "v1.0.0", newerRebuild))
        // A newer version still surfaces as a normal update.
        assertTrue(hasPendingAppUpdate(skipped.copy(latestVersionName = "v1.1.0")))
    }
}
