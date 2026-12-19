package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.ui.screens.ProfileRepositoryFilter
import com.sayanthrock.githubrock.ui.screens.filterProfileRepositories
import com.sayanthrock.githubrock.ui.screens.profileRepositoryUpdatedLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ProfileRepositoriesRedesignTest {
    @Test fun updatedLabelUsesIndianTimeDate() {
        // 2026-12-18T20:00:00Z is 2026-12-19 in Asia/Kolkata.
        assertEquals(
            "Updated 19 Dec 2026",
            profileRepositoryUpdatedLabel("2026-12-18T20:00:00Z")
        )
    }

    @Test fun updatedLabelIsNullForMissingOrInvalidTimestamp() {
        assertNull(profileRepositoryUpdatedLabel(""))
        assertNull(profileRepositoryUpdatedLabel("not-a-date"))
    }

    @Test fun filterCountsMatchVisibleFiltering() {
        val repositories = listOf(
            repository(1, "Coloros-themes", fork = false, language = "Java"),
            repository(2, "Rock-battery-application-", fork = false, language = "TypeScript"),
            repository(3, "forked-lib", fork = true, language = "Kotlin")
        )

        assertEquals(3, filterProfileRepositories(repositories, "", ProfileRepositoryFilter.All).size)
        assertEquals(2, filterProfileRepositories(repositories, "", ProfileRepositoryFilter.Sources).size)
        assertEquals(1, filterProfileRepositories(repositories, "", ProfileRepositoryFilter.Forks).size)
        assertEquals(1, filterProfileRepositories(repositories, "", ProfileRepositoryFilter.Apps).size)
    }

    private fun repository(
        id: Long,
        name: String,
        fork: Boolean,
        language: String
    ) = GitHubRepositoryModel(
        id = id,
        name = name,
        fullName = "owner/$name",
        owner = Owner("owner"),
        fork = fork,
        language = language
    )
}
