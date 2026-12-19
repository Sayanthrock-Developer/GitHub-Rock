package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitRefRequest
import com.sayanthrock.githubrock.core.model.PullRequestRequest
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive

data class DesktopBranch(val name: String, val isProtected: Boolean, val sha: String?)
data class DesktopCommit(
    val sha: String,
    val message: String,
    val author: String?,
    val date: String?,
    val url: String?
)
data class DesktopCompare(
    val status: String?,
    val aheadBy: Int?,
    val behindBy: Int?,
    val totalCommits: Int?,
    val filesChanged: Int?,
    val url: String?
)

internal fun isValidBranchName(name: String): Boolean {
    val value = name.trim()
    if (value.isEmpty() || value.length > 200) return false
    if (value.startsWith("/") || value.endsWith("/") || value.endsWith(".lock")) return false
    if (value.contains("..") || value.contains("//") || value.contains("@{")) return false
    return value.none { it.isWhitespace() || it in "~^:?*[\\" }
}

internal fun cloneCommands(owner: String, repo: String): List<Pair<String, String>> = listOf(
    "HTTPS" to "git clone https://github.com/$owner/$repo.git",
    "SSH" to "git clone git@github.com:$owner/$repo.git",
    "GitHub CLI" to "gh repo clone $owner/$repo"
)

private fun JsonObject.strOrNull(key: String): String? =
    (this[key] as? JsonPrimitive)?.contentOrNull?.takeIf(String::isNotBlank)

internal fun parseDesktopCommits(items: List<JsonObject>): List<DesktopCommit> =
    items.mapNotNull { obj ->
        val sha = obj.strOrNull("sha") ?: return@mapNotNull null
        val commit = obj["commit"] as? JsonObject
        val author = commit?.get("author") as? JsonObject
        DesktopCommit(
            sha = sha,
            message = commit?.strOrNull("message")?.lineSequence()?.firstOrNull().orEmpty(),
            author = (obj["author"] as? JsonObject)?.strOrNull("login") ?: author?.strOrNull("name"),
            date = author?.strOrNull("date"),
            url = obj.strOrNull("html_url")
        )
    }

internal fun parseDesktopCompare(body: JsonObject): DesktopCompare = DesktopCompare(
    status = body.strOrNull("status"),
    aheadBy = body["ahead_by"]?.jsonPrimitive?.intOrNull,
    behindBy = body["behind_by"]?.jsonPrimitive?.intOrNull,
    totalCommits = body["total_commits"]?.jsonPrimitive?.intOrNull,
    filesChanged = (body["files"] as? JsonArray)?.size,
    url = body.strOrNull("html_url")
)

@Singleton
class GitHubDesktopRepository @Inject constructor(
    private val api: GitHubRestApi
) {
    suspend fun branches(owner: String, repo: String): List<DesktopBranch> =
        withContext(Dispatchers.IO) {
            api.branches(owner, repo).map {
                DesktopBranch(it.name, it.protected, null)
            }.sortedBy { it.name.lowercase(java.util.Locale.ROOT) }
        }

    suspend fun commits(owner: String, repo: String, branch: String): List<DesktopCommit> =
        withContext(Dispatchers.IO) {
            parseDesktopCommits(api.repositoryCommits(owner, repo, sha = branch, perPage = 20))
        }

    suspend fun compare(
        owner: String,
        repo: String,
        base: String,
        head: String
    ): DesktopCompare = withContext(Dispatchers.IO) {
        parseDesktopCompare(api.compareCommits(owner, repo, "$base...$head"))
    }

    suspend fun createBranch(
        owner: String,
        repo: String,
        newBranch: String,
        fromBranch: String
    ) = withContext(Dispatchers.IO) {
        require(isValidBranchName(newBranch)) { "Use a valid branch name." }
        val sha = api.branchReference(owner, repo, fromBranch).target.sha
        val response = api.createBranch(
            owner, repo, GitRefRequest("refs/heads/${newBranch.trim()}", sha)
        )
        check(response.isSuccessful) {
            "Branch could not be created (HTTP ${response.code()}). " +
                "It may already exist or need Contents write permission."
        }
    }

    suspend fun deleteBranch(owner: String, repo: String, branch: String) =
        withContext(Dispatchers.IO) {
            val response = api.deleteBranch(owner, repo, branch)
            check(response.isSuccessful) {
                "Branch could not be deleted (HTTP ${response.code()}). " +
                    "Protected/default branches cannot be deleted."
            }
        }

    suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        head: String,
        base: String,
        body: String
    ): String = withContext(Dispatchers.IO) {
        require(title.isNotBlank()) { "A pull request title is required." }
        require(head != base) { "Head and base branches must differ." }
        api.createPullRequest(
            owner, repo,
            PullRequestRequest(title.trim(), head, base, body.takeIf { it.isNotBlank() })
        ).htmlUrl
    }
}
