package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.RepositorySearchOptions
import com.sayanthrock.githubrock.core.model.RepositoryPaging
import com.sayanthrock.githubrock.core.model.RepositorySort
import com.sayanthrock.githubrock.core.model.RepositoryTypeFilter
import com.sayanthrock.githubrock.core.model.parseRepositoryFullName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositorySearchOptionsTest {
    @Test fun queryIncludesLanguageAndTypeQualifiers() {
        val query = RepositorySearchOptions(
            query = "mobile app",
            language = "C++",
            type = RepositoryTypeFilter.Forks,
            sort = RepositorySort.Stars
        ).githubQuery()

        assertEquals("mobile app language:C++ fork:only", query)
    }

    @Test fun localFilteringAndSortingStayDeterministic() {
        val repositories = listOf(
            repository(1, "Kotlin", stars = 2, fork = false),
            repository(2, "Kotlin", stars = 9, fork = false),
            repository(3, "Java", stars = 20, fork = true)
        )
        val result = RepositorySearchOptions(
            language = "Kotlin",
            type = RepositoryTypeFilter.Sources,
            sort = RepositorySort.Stars
        ).applyLocally(repositories)

        assertEquals(listOf(2L, 1L), result.map { it.id })
        assertTrue(result.none(GitHubRepositoryModel::fork))
    }

    @Test fun blankSearchLoadsAllGlobalPublicRepositories() {
        assertEquals("is:public", RepositorySearchOptions().githubQuery())
        assertEquals("is:public", RepositorySearchOptions(query = "  ").githubQuery())
    }

    @Test fun pagingStopsAtGitHubSearchLimit() {
        // 33 full pages of 30 = 990, one more page reaches the 1,000 cap.
        assertTrue(RepositoryPaging.hasMore(page = 33, perPage = 30, totalCount = 500_000, rawItemCount = 30))
        assertFalse(RepositoryPaging.hasMore(page = 34, perPage = 30, totalCount = 500_000, rawItemCount = 10))
        assertFalse(RepositoryPaging.hasMore(page = 1, perPage = 30, totalCount = 30, rawItemCount = 30))
        assertTrue(RepositoryPaging.hasMore(page = 1, perPage = 30, totalCount = 31, rawItemCount = 30))
        assertFalse(RepositoryPaging.hasMore(page = 2, perPage = 30, totalCount = 100, rawItemCount = 0))
    }

    @Test fun mergingPagesNeverDuplicatesRepositories() {
        val first = listOf(repository(1, "Kotlin", stars = 1, fork = false), repository(2, "Kotlin", stars = 2, fork = false))
        val next = listOf(repository(2, "Kotlin", stars = 2, fork = false), repository(3, "Java", stars = 3, fork = false))
        assertEquals(listOf(1L, 2L, 3L), RepositoryPaging.merge(first, next).map { it.id })
        assertEquals(listOf(3L, 1L, 2L), RepositoryPaging.mergeRefresh(listOf(next[1]), first).map { it.id })
    }

    @Test fun cleanResultsHideArchivedAndDisabledRepositories() {
        val options = RepositorySearchOptions(query = "app", hideArchived = true)
        assertEquals("app archived:false", options.githubQuery())
        val repositories = listOf(
            repository(1, "Kotlin", stars = 1, fork = false),
            repository(2, "Kotlin", stars = 2, fork = false).copy(archived = true),
            repository(3, "Kotlin", stars = 3, fork = false).copy(disabled = true)
        )
        assertEquals(listOf(1L), options.applyLocally(repositories).map { it.id })
        // Without the clean-results option nothing is hidden.
        assertEquals(3, RepositorySearchOptions().applyLocally(repositories).size)
    }

    @Test fun pastedGitHubLinkSearchesExactRepository() {
        assertEquals("SayanthRock/rockchat", parseRepositoryFullName("https://github.com/SayanthRock/rockchat"))
        assertEquals("SayanthRock/rockchat", parseRepositoryFullName("github.com/SayanthRock/rockchat.git"))
        assertEquals("SayanthRock/rockchat", parseRepositoryFullName("git@github.com:SayanthRock/rockchat.git"))
        assertEquals("SayanthRock/rockchat", parseRepositoryFullName("https://github.com/SayanthRock/rockchat/releases"))
        assertEquals("SayanthRock/rockchat", parseRepositoryFullName("SayanthRock/rockchat"))
        assertNull(parseRepositoryFullName("rockchat"))
        assertNull(parseRepositoryFullName("mobile app"))
        assertNull(parseRepositoryFullName("https://example.com/SayanthRock/rockchat"))
        assertEquals(
            "repo:SayanthRock/rockchat",
            RepositorySearchOptions(query = "https://github.com/SayanthRock/rockchat").githubQuery()
        )
    }

    private fun repository(id: Long, language: String, stars: Int, fork: Boolean) = GitHubRepositoryModel(
        id = id,
        name = "repo-$id",
        fullName = "owner/repo-$id",
        owner = Owner("owner"),
        language = language,
        stars = stars,
        fork = fork
    )
}
