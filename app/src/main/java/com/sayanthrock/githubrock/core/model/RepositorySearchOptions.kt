package com.sayanthrock.githubrock.core.model

enum class RepositoryTypeFilter(val label: String) {
    All("All types"),
    Sources("Sources"),
    Forks("Forks"),
    Public("Public"),
    Private("Private")
}

enum class RepositorySort(val label: String, val apiValue: String) {
    Updated("Recently updated", "updated"),
    Stars("Most stars", "stars"),
    Forks("Most forks", "forks")
}

enum class RepositorySourceFilter(val label: String) {
    AllGitHub("All GitHub"),
    Public("Public repositories"),
    ConnectedAccount("My account"),
    Organization("Organization"),
    User("Other account")
}

enum class RepositoryPlatformFilter(val label: String, val topic: String?) {
    All("All platforms", null),
    Android("Android", "android"),
    Web("Web", "web"),
    Desktop("Desktop", "desktop"),
    Multiplatform("Multiplatform", "multiplatform")
}

data class RepositorySearchOptions(
    val query: String = "",
    val language: String? = null,
    val type: RepositoryTypeFilter = RepositoryTypeFilter.All,
    val sort: RepositorySort = RepositorySort.Updated,
    val source: RepositorySourceFilter = RepositorySourceFilter.AllGitHub,
    val platform: RepositoryPlatformFilter = RepositoryPlatformFilter.All,
    val sourceOwner: String? = null,
    /** Clean-results purification: hide archived/disabled repositories. */
    val hideArchived: Boolean = false,
    val page: Int = 1,
    val perPage: Int = 30
) {
    fun githubQuery(): String = buildList {
        query.trim().takeIf(String::isNotBlank)?.let(::add)
        language?.trim()?.takeIf(String::isNotBlank)?.let { add("language:${it.asQualifierValue()}") }
        platform.topic?.let { add("topic:${it.asQualifierValue()}") }
        if (hideArchived) add("archived:false")
        when (type) {
            RepositoryTypeFilter.All -> Unit
            RepositoryTypeFilter.Sources -> add("fork:false")
            RepositoryTypeFilter.Forks -> add("fork:only")
            RepositoryTypeFilter.Public -> add("is:public")
            RepositoryTypeFilter.Private -> add("is:private")
        }
        when (source) {
            RepositorySourceFilter.AllGitHub -> Unit
            RepositorySourceFilter.Public -> add("is:public")
            RepositorySourceFilter.ConnectedAccount,
            RepositorySourceFilter.User -> sourceOwner.normalizedOwner()?.let { add("user:${it.asQualifierValue()}") }
            RepositorySourceFilter.Organization -> sourceOwner.normalizedOwner()?.let { add("org:${it.asQualifierValue()}") }
        }
    }.distinct().joinToString(" ").ifBlank { "is:public" }

    fun applyLocally(repositories: List<GitHubRepositoryModel>): List<GitHubRepositoryModel> {
        val owner = sourceOwner.normalizedOwner()
        val filtered = repositories.filter { repository ->
            val languageMatches = language.isNullOrBlank() || repository.language.equals(language, ignoreCase = true)
            val typeMatches = when (type) {
                RepositoryTypeFilter.All -> true
                RepositoryTypeFilter.Sources -> !repository.fork
                RepositoryTypeFilter.Forks -> repository.fork
                RepositoryTypeFilter.Public -> !repository.private
                RepositoryTypeFilter.Private -> repository.private
            }
            val sourceMatches = when (source) {
                RepositorySourceFilter.AllGitHub -> true
                RepositorySourceFilter.Public -> !repository.private
                RepositorySourceFilter.ConnectedAccount,
                RepositorySourceFilter.User,
                RepositorySourceFilter.Organization -> owner == null || repository.owner.login.equals(owner, ignoreCase = true)
            }
            val platformMatches = platform.topic == null || repository.topics.any {
                it.equals(platform.topic, ignoreCase = true)
            }
            val archivedMatches = !hideArchived || (!repository.archived && !repository.disabled)
            languageMatches && typeMatches && sourceMatches && platformMatches && archivedMatches
        }
        return when (sort) {
            RepositorySort.Updated -> filtered.sortedByDescending(GitHubRepositoryModel::updatedAt)
            RepositorySort.Stars -> filtered.sortedByDescending(GitHubRepositoryModel::stars)
            RepositorySort.Forks -> filtered.sortedByDescending(GitHubRepositoryModel::forks)
        }
    }

    private fun String.asQualifierValue(): String {
        val safe = replace("\\", "").replace("\"", "")
        return if (safe.any(Char::isWhitespace)) "\"$safe\"" else safe
    }

    private fun String?.normalizedOwner(): String? = this
        ?.trim()
        ?.removePrefix("@")
        ?.takeIf { it.isNotBlank() && it.length <= 39 && it.all { character -> character.isLetterOrDigit() || character == '-' } }
}


/** One page of global repository search results. */
data class RepositoryPage(
    val repositories: List<GitHubRepositoryModel>,
    val page: Int,
    val perPage: Int,
    val totalCount: Int,
    val hasMore: Boolean
)

/**
 * Paging rules for automatic global repository loading.
 *
 * GitHub's search API returns at most the first 1,000 results of any search,
 * so automatic loading stops cleanly at that cap instead of requesting a
 * page GitHub would reject. Refining the search or filters starts a new
 * search with its own 1,000 results.
 */
object RepositoryPaging {
    const val GITHUB_SEARCH_RESULT_LIMIT = 1000
    const val PAGE_SIZE = 30

    fun hasMore(page: Int, perPage: Int, totalCount: Int, rawItemCount: Int): Boolean {
        if (rawItemCount <= 0 || perPage <= 0) return false
        val reachable = minOf(totalCount, GITHUB_SEARCH_RESULT_LIMIT)
        return page.coerceAtLeast(1) * perPage < reachable
    }

    /** Append a page without ever showing the same repository twice. */
    fun merge(
        existing: List<GitHubRepositoryModel>,
        next: List<GitHubRepositoryModel>
    ): List<GitHubRepositoryModel> = (existing + next).distinctBy { it.id }

    /** Refresh puts the newest first page first, keeping loaded pages. */
    fun mergeRefresh(
        fresh: List<GitHubRepositoryModel>,
        existing: List<GitHubRepositoryModel>
    ): List<GitHubRepositoryModel> = (fresh + existing).distinctBy { it.id }
}
