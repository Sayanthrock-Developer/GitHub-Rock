package com.sayanthrock.githubrock.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import com.sayanthrock.githubrock.core.model.ReleaseAsset

class GitHubAppUpdateRepositoryTest {
    @Test fun parsesStandardRepositoryUrl() {
        assertEquals("owner" to "project", GitHubAppUpdateRepository.parseGitHubRepository("https://github.com/owner/project"))
    }

    @Test fun parsesGitSuffixAndTrailingReleasePath() {
        assertEquals("owner" to "project", GitHubAppUpdateRepository.parseGitHubRepository("https://github.com/owner/project.git/releases"))
    }

    @Test fun parsesGitLabNamespacesIncludingSubgroupsAndReleaseUrls() {
        assertEquals("group/subgroup" to "project", GitHubAppUpdateRepository.parseGitLabRepository("https://gitlab.com/group/subgroup/project"))
        assertEquals("group/subgroup" to "project", GitHubAppUpdateRepository.parseGitLabRepository("https://gitlab.com/group/subgroup/project/-/releases"))
        assertEquals("group" to "project", GitHubAppUpdateRepository.parseGitLabRepository("https://gitlab.com/group/project.git"))
    }

    @Test fun rejectsNonGitHubAndMalformedUrls() {
        assertNull(GitHubAppUpdateRepository.parseGitLabRepository("http://gitlab.com/group/project"))
        assertNull(GitHubAppUpdateRepository.parseGitLabRepository("https://gitlab.com/group"))
        assertNull(GitHubAppUpdateRepository.parseGitHubRepository("https://gitlab.com/owner/project"))
        assertNull(GitHubAppUpdateRepository.parseGitHubRepository("https://github.com/owner"))
        assertNull(GitHubAppUpdateRepository.parseGitHubRepository("http://github.com/owner/project"))
    }

    @Test fun comparesNumericSemanticVersions() {
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("v2.10.0", "2.9.9"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("1.2.1", "1.2"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("1.2.0", "1.2"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("1.1.9", "1.2"))
    }

    @Test fun comparesPrefixedReleaseTags() {
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("release-1.3.0", "1.2.9"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("app-v2.0", "1.9"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("release-1.2.0", "1.2.0"))
    }

    @Test fun selectsInstallableApkAsset() {
        fun asset(name: String, size: Long) =
            ReleaseAsset(id = size, name = name, size = size, downloadUrl = "https://example.com/$name", browserDownloadUrl = "https://example.com/$name")
        val selected = GitHubAppUpdateRepository.selectApkAsset(
            listOf(
                asset("app-x86_64.apk", 900),
                asset("app-arm64-v8a.apk", 500),
                asset("app-alpine.apk", 100),
                asset("notes.txt", 10)
            )
        )
        assertEquals("app-arm64-v8a.apk", selected?.name)
        assertNull(GitHubAppUpdateRepository.selectApkAsset(listOf(asset("notes.txt", 10))))
    }

    @Test fun unknownVersionsDoNotTriggerAnUpdate() {
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("nightly", "1.0"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("1.1", null))
    }

    @Test fun prereleaseNumbersCompareNaturally() {
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("1.2.3-beta10", "1.2.3-beta2"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("1.2.3-rc10", "1.2.3-rc2"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("1.2.3-beta2", "1.2.3-beta10"))
    }

    @Test fun sameVersionIgnoresTrailingZeroComponents() {
        assertTrue(GitHubAppUpdateRepository.sameVersion("v1.2", "1.2.0"))
        assertTrue(GitHubAppUpdateRepository.sameVersion("1.2.0", "v1.2"))
        assertFalse(GitHubAppUpdateRepository.sameVersion("1.2.1", "1.2"))
    }

    @Test fun selectsApkForDeviceAbiNotAlwaysArm64() {
        fun asset(name: String) = ReleaseAsset(
            id = name.length.toLong(), name = name, size = 100,
            downloadUrl = "https://example.com/$name",
            browserDownloadUrl = "https://example.com/$name"
        )
        val assets = listOf(
            asset("app-arm64-v8a.apk"),
            asset("app-armeabi-v7a.apk"),
            asset("app-universal.apk")
        )
        assertEquals(
            "app-armeabi-v7a.apk",
            GitHubAppUpdateRepository.selectApkAsset(assets, null, listOf("armeabi-v7a"))?.name
        )
        assertEquals(
            "app-universal.apk",
            GitHubAppUpdateRepository.selectApkAsset(assets, null, listOf("x86_64"))?.name
        )
        assertEquals(
            "app-arm64-v8a.apk",
            GitHubAppUpdateRepository.selectApkAsset(assets, null, listOf("arm64-v8a"))?.name
        )
    }

    @Test fun debugAndSplitApksDoNotBeatReleaseApk() {
        fun asset(name: String) = ReleaseAsset(
            id = name.length.toLong(), name = name, size = 100,
            downloadUrl = "https://example.com/$name",
            browserDownloadUrl = "https://example.com/$name"
        )
        val selected = GitHubAppUpdateRepository.selectApkAsset(
            listOf(
                asset("app-arm64-v8a-debug.apk"),
                asset("config.arm64_v8a.apk"),
                asset("app-arm64-v8a-release.apk")
            ),
            null,
            listOf("arm64-v8a")
        )
        assertEquals("app-arm64-v8a-release.apk", selected?.name)
    }
}
