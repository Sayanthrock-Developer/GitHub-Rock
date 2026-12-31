package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateChannelTest {
    private fun release(
        tag: String,
        prerelease: Boolean = false,
        draft: Boolean = false,
        assets: List<ReleaseAsset> = emptyList()
    ) = Release(
        id = tag.hashCode().toLong(), tagName = tag, draft = draft,
        prerelease = prerelease, assets = assets
    )

    private fun asset(name: String) = ReleaseAsset(
        id = name.hashCode().toLong(), name = name, size = 1000L,
        downloadUrl = "https://api.github.com/assets/1",
        browserDownloadUrl = "https://github.com/o/r/releases/download/v1/$name"
    )

    @Test
    fun stableChannelSkipsPrereleasesAndDrafts() {
        val releases = listOf(release("v2.0.0-beta.1", prerelease = true), release("v1.9.0"))
        assertEquals("v1.9.0", GitHubAppUpdateRepository.pickRelease(releases, false)?.tagName)
        assertEquals("v2.0.0-beta.1", GitHubAppUpdateRepository.pickRelease(releases, true)?.tagName)
        assertNull(GitHubAppUpdateRepository.pickRelease(listOf(release("v3", draft = true)), true))
    }

    @Test
    fun assetPatternSubstringAndWildcard() {
        assertTrue(GitHubAppUpdateRepository.matchesAssetPattern("app-arm64-v8a.apk", "ARM64"))
        assertTrue(GitHubAppUpdateRepository.matchesAssetPattern("app-universal.apk", "*universal*.apk"))
        assertFalse(GitHubAppUpdateRepository.matchesAssetPattern("app-x86.apk", "arm64"))
        assertTrue(GitHubAppUpdateRepository.matchesAssetPattern("anything.apk", null))
        assertTrue(GitHubAppUpdateRepository.matchesAssetPattern("anything.apk", "  "))
    }

    @Test
    fun filteredSelectionNeverFallsBackToNonMatchingFile() {
        val assets = listOf(asset("app-x86_64.apk"), asset("app-arm64-v8a.apk"))
        assertEquals(
            "app-arm64-v8a.apk",
            GitHubAppUpdateRepository.selectApkAsset(assets, "arm64")?.name
        )
        assertNull(GitHubAppUpdateRepository.selectApkAsset(assets, "riscv"))
    }

    @Test
    fun pinnedVariantKeyIgnoresVersionAndAppName() {
        assertEquals(
            GitHubAppUpdateRepository.assetVariantKey("app-1.2.3-arm64-v8a-foss.apk"),
            GitHubAppUpdateRepository.assetVariantKey("app-2.0.0-arm64-v8a-foss.apk")
        )
        assertFalse(
            GitHubAppUpdateRepository.assetVariantKey("app-arm64-v8a-foss.apk") ==
                GitHubAppUpdateRepository.assetVariantKey("app-arm64-v8a-play.apk")
        )
    }

    @Test
    fun pinnedVariantWinsAndFallsBackWhenGone() {
        val assets = listOf(
            asset("app-2.0.0-arm64-v8a-play.apk"),
            asset("app-2.0.0-arm64-v8a-foss.apk")
        )
        val pinned = GitHubAppUpdateRepository.assetVariantKey("app-1.0.0-arm64-v8a-foss.apk")
        assertEquals(
            "app-2.0.0-arm64-v8a-foss.apk",
            GitHubAppUpdateRepository.selectApkAsset(assets, null, pinnedVariant = pinned)?.name
        )
        // Variant disappeared: automatic choice still returns an APK.
        val gone = GitHubAppUpdateRepository.assetVariantKey("app-1.0.0-x86_64-foss.apk")
        assertTrue(GitHubAppUpdateRepository.selectApkAsset(assets, null, pinnedVariant = gone) != null)
    }

    @Test
    fun fallbackSkipsReleaseWithoutMatchingApk() {
        val releases = listOf(
            release("v2.0.0", assets = listOf(asset("source.zip"))),
            release("v1.9.0", assets = listOf(asset("app-arm64-v8a.apk"))),
            release("v1.8.0", assets = listOf(asset("app-arm64-v8a.apk")))
        )
        assertEquals(
            "v1.9.0",
            GitHubAppUpdateRepository.pickReleaseWithApk(releases, false, "arm64")?.tagName
        )
        assertNull(GitHubAppUpdateRepository.pickReleaseWithApk(releases, false, "riscv"))
    }
}
