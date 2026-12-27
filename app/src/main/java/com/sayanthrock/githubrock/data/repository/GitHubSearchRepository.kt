package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.CodeSearchItem
import com.sayanthrock.githubrock.core.model.CommitSearchItem
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubUser
import com.sayanthrock.githubrock.core.model.IssueSearchItem
import com.sayanthrock.githubrock.core.model.RepositoryPaging
import com.sayanthrock.githubrock.core.forge.ForgeApiClient
import com.sayanthrock.githubrock.core.forge.ForgeHosts
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.settings.AppPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

data class RepositorySearchPage(val repositories: List<GitHubRepositoryModel>, val hasMore: Boolean)
data class OwnerSearchPage(val owners: List<GitHubUser>, val hasMore: Boolean)
data class CodeSearchPage(val items: List<CodeSearchItem>, val hasMore: Boolean)
data class IssueSearchPage(val items: List<IssueSearchItem>, val hasMore: Boolean)
data class CommitSearchPage(val items: List<CommitSearchItem>, val hasMore: Boolean)
data class UnifiedSearchPage(
    val repositories: RepositorySearchPage,
    val code: CodeSearchPage,
    val issues: IssueSearchPage,
    val pullRequests: IssueSearchPage,
    val owners: OwnerSearchPage,
    val commits: CommitSearchPage
) {
    val hasMore: Boolean
        get() = repositories.hasMore || code.hasMore || issues.hasMore || pullRequests.hasMore || owners.hasMore || commits.hasMore
}

@Singleton
class GitHubSearchRepository @Inject constructor(
    private val api: GitHubRestApi,
    private val preferences: AppPreferences,
    // AppModule-provided client: per-host forge PAT attached only on exact host match.
    private val forgeApi: ForgeApiClient
) {

    suspend fun repositories(query: String, page: Int, perPage: Int = 30): RepositorySearchPage =
        withContext(Dispatchers.IO) {
            val response = api.searchRepositories(query, perPage = perPage, page = page)
            // Merge Codeberg + self-hosted Forgejo/Gitea results on the first page;
            // forge failures never break GitHub search.
            val forgeResults = if (page == 1 && query.isNotBlank()) {
                val hosts = (ForgeHosts.known + preferences.forgeHosts.first()).distinct()
                hosts.flatMap { host ->
                    runCatching { forgeApi.search(host, query, limit = 10) }.getOrDefault(emptyList())
                }
            } else {
                emptyList()
            }
            RepositorySearchPage(response.items + forgeResults, RepositoryPaging.hasMore(page, perPage, response.totalCount, response.items.size))
        }

    suspend fun owners(query: String, page: Int, perPage: Int = 30): OwnerSearchPage =
        withContext(Dispatchers.IO) {
            val response = api.searchUsers(query, perPage = perPage, page = page)
            OwnerSearchPage(response.items, RepositoryPaging.hasMore(page, perPage, response.totalCount, response.items.size))
        }

    suspend fun code(query: String, page: Int, perPage: Int = 30): CodeSearchPage =
        withContext(Dispatchers.IO) {
            val response = api.searchCode(query, perPage = perPage, page = page)
            CodeSearchPage(response.items, RepositoryPaging.hasMore(page, perPage, response.totalCount, response.items.size))
        }

    suspend fun issues(query: String, page: Int, perPage: Int = 30): IssueSearchPage =
        withContext(Dispatchers.IO) {
            val response = api.searchIssues(issueSearchQuery(query), perPage = perPage, page = page)
            IssueSearchPage(response.items, RepositoryPaging.hasMore(page, perPage, response.totalCount, response.items.size))
        }

    suspend fun pullRequests(query: String, page: Int, perPage: Int = 30): IssueSearchPage =
        withContext(Dispatchers.IO) {
            val response = api.searchIssues("$query type:pr", perPage = perPage, page = page)
            IssueSearchPage(response.items, RepositoryPaging.hasMore(page, perPage, response.totalCount, response.items.size))
        }

    suspend fun commits(query: String, page: Int, perPage: Int = 30): CommitSearchPage =
        withContext(Dispatchers.IO) {
            val response = api.searchCommits(query, perPage = perPage, page = page)
            CommitSearchPage(response.items, RepositoryPaging.hasMore(page, perPage, response.totalCount, response.items.size))
        }

    suspend fun topics(query: String, page: Int, perPage: Int = 30): RepositorySearchPage =
        repositories("topic:$query", page, perPage)

    suspend fun all(query: String, page: Int, perPage: Int = 30): UnifiedSearchPage = withContext(Dispatchers.IO) {
        coroutineScope {
            val repositoriesCall = async { repositories(query, page, perPage) }
            val codeCall = async { code(query, page, perPage) }
            val issuesCall = async { issues(query, page, perPage) }
            val pullRequestsCall = async { pullRequests(query, page, perPage) }
            val ownersCall = async { owners(query, page, perPage) }
            val commitsCall = async { commits(query, page, perPage) }

            UnifiedSearchPage(
                repositories = repositoriesCall.await(),
                code = codeCall.await(),
                issues = issuesCall.await(),
                pullRequests = pullRequestsCall.await(),
                owners = ownersCall.await(),
                commits = commitsCall.await()
            )
        }
    }
}


/** GitHub search/issues also returns pull requests; force issue-only results. */
internal fun issueSearchQuery(query: String): String {
    val cleaned = query.split(Regex("\\s+")).filterNot { it.startsWith("type:", ignoreCase = true) }
        .joinToString(" ").trim()
    return listOf(cleaned, "type:issue").filter { it.isNotBlank() }.joinToString(" ")
}
