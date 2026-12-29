package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.CompareWinner
import com.sayanthrock.githubrock.ui.screens.RepositoryCompareInput
import com.sayanthrock.githubrock.ui.screens.RepositoryCompareLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RepositoryCompareTest {
    @Test
    fun parsesOwnerRepoAndLinks() {
        assertEquals("owner/repo", RepositoryCompareInput.parse("owner/repo")?.fullName)
        assertEquals(
            "owner/repo",
            RepositoryCompareInput.parse("https://github.com/owner/repo")?.fullName,
        )
        assertEquals(
            "owner/repo",
            RepositoryCompareInput.parse("https://github.com/owner/repo/releases/tag/v1")?.fullName,
        )
        assertEquals(
            "owner/repo",
            RepositoryCompareInput.parse("git@github.com:owner/repo.git")?.fullName,
        )
        assertEquals(
            "owner/repo",
            RepositoryCompareInput.parse(" owner/repo.git?tab=readme ")?.fullName,
        )
    }

    @Test
    fun rejectsIncompleteOrInvalidInput() {
        assertNull(RepositoryCompareInput.parse(""))
        assertNull(RepositoryCompareInput.parse("owner"))
        assertNull(RepositoryCompareInput.parse("https://github.com/owner"))
        assertNull(RepositoryCompareInput.parse("../repo"))
        assertNull(RepositoryCompareInput.parse("owner/repo name"))
    }

    @Test
    fun winnerLogicIsHonest() {
        assertEquals(CompareWinner.Left, RepositoryCompareLogic.higher(10, 2))
        assertEquals(CompareWinner.Right, RepositoryCompareLogic.higher(2, 10))
        assertEquals(CompareWinner.Tie, RepositoryCompareLogic.higher(5, 5))
        assertEquals(CompareWinner.Left, RepositoryCompareLogic.lower(1, 9))
        assertEquals(
            CompareWinner.Right,
            RepositoryCompareLogic.newer("2026-01-01T00:00:00Z", "2026-06-01T00:00:00Z"),
        )
        assertEquals(CompareWinner.None, RepositoryCompareLogic.newer(null, "2026-06-01T00:00:00Z"))
        assertEquals(CompareWinner.None, RepositoryCompareLogic.newer("not-a-date", "2026-06-01T00:00:00Z"))
    }
}
