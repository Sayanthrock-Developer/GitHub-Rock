package com.sayanthrock.githubrock.data.repository

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubAppUpdateRepositoryTest {
    @Test fun parsesStandardRepositoryUrl() {
        assertEquals("owner" to "project", GitHubAppUpdateRepository.parseGitHubRepository("https://github.com/owner/project"))
    }

    @Test fun parsesGitSuffixAndTrailingReleasePath() {
        assertEquals("owner" to "project", GitHubAppUpdateRepository.parseGitHubRepository("https://github.com/owner/project.git/releases"))
    }

    @Test fun rejectsNonGitHubAndMalformedUrls() {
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

    @Test fun unknownVersionsDoNotTriggerAnUpdate() {
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("nightly", "1.0"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("1.1", null))
    }
}
