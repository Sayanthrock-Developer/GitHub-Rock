package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.util.ForkOptions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForkOptionsTest {
    @Test fun validNames() {
        assertTrue(ForkOptions.isValidRepositoryName("GitHub-Rock"))
        assertTrue(ForkOptions.isValidRepositoryName("my.repo_2"))
        assertFalse(ForkOptions.isValidRepositoryName(""))
        assertFalse(ForkOptions.isValidRepositoryName(".."))
        assertFalse(ForkOptions.isValidRepositoryName("bad name"))
        assertFalse(ForkOptions.isValidRepositoryName("repo.git"))
    }

    @Test fun cloneUrls() {
        assertEquals("https://github.com/o/r.git", ForkOptions.httpsCloneUrl("o/r", ""))
        assertEquals("git@github.com:o/r.git", ForkOptions.sshCloneUrl("o/r", ""))
        assertEquals("gh repo clone o/r", ForkOptions.cliCloneCommand("o/r"))
    }
}
