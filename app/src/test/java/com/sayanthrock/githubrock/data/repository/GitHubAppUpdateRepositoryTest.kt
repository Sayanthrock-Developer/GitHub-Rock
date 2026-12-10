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
}
