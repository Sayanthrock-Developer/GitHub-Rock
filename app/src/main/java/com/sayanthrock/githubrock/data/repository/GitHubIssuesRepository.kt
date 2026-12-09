package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubIssue
import com.sayanthrock.githubrock.core.model.IssueComment
import com.sayanthrock.githubrock.core.model.IssueReactionRequest
import com.sayanthrock.githubrock.core.model.ProjectSummary
import com.sayanthrock.githubrock.core.model.UpdateIssueRequest
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.security.TokenStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import javax.inject.Inject
import javax.inject.Singleton

data class IssueOrganiseOptions(
    val labels: List<String> = emptyList(),
    val assignees: List<String> = emptyList(),
    val milestones: List<String> = emptyList(),
    val projects: List<ProjectSummary> = emptyList(),
    val projectError: String? = null
)

@Singleton
class GitHubIssuesRepository @Inject constructor(
    private val api: GitHubRestApi,
    private val graphQlApi: GitHubGraphQlApi,
    private val tokenStore: TokenStore
) {
    suspend fun issues(owner: String, repo: String, state: String): List<GitHubIssue> =
        withContext(Dispatchers.IO) {
            api.issues(owner, repo, state = state, perPage = 100)
                .filter { it.pullRequest == null }
        }

    suspend fun issue(owner: String, repo: String, issueNumber: Int): GitHubIssue =
        withContext(Dispatchers.IO) { api.issue(owner, repo, issueNumber) }

    suspend fun comments(owner: String, repo: String, issueNumber: Int): List<IssueComment> =
        withContext(Dispatchers.IO) { api.issueComments(owner, repo, issueNumber) }

    suspend fun addComment(owner: String, repo: String, issueNumber: Int, body: String): IssueComment {
        requireSignedIn()
        check(body.isNotBlank()) { "A comment cannot be empty" }
        return withContext(Dispatchers.IO) {
            api.addIssueComment(owner, repo, issueNumber, mapOf("body" to body.trim()))
        }
    }

    suspend fun addReaction(owner: String, repo: String, issueNumber: Int, content: String) {
        requireSignedIn()
        check(content in REACTIONS) { "Unsupported reaction" }
        withContext(Dispatchers.IO) {
            api.addIssueReaction(owner, repo, issueNumber, IssueReactionRequest(content))
        }
    }

    suspend fun addCommentReaction(owner: String, repo: String, commentId: Long, content: String) {
        requireSignedIn()
        check(content in REACTIONS) { "Unsupported reaction" }
        withContext(Dispatchers.IO) {
            api.addIssueCommentReaction(owner, repo, commentId, IssueReactionRequest(content))
        }
    }

    suspend fun updateState(owner: String, repo: String, issueNumber: Int, state: String): GitHubIssue {
        requireSignedIn()
        check(state == "open" || state == "closed") { "Issue state must be open or closed" }
        return withContext(Dispatchers.IO) {
            api.updateIssue(owner, repo, issueNumber, UpdateIssueRequest(state = state))
        }
    }

    suspend fun updateMetadata(
        owner: String,
        repo: String,
        issueNumber: Int,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?
    ): GitHubIssue {
        requireSignedIn()
        return withContext(Dispatchers.IO) {
            api.updateIssue(
                owner, repo, issueNumber,
                UpdateIssueRequest(labels = labels, assignees = assignees, milestone = milestone)
            )
        }
    }

    suspend fun organiseOptions(owner: String, repo: String): IssueOrganiseOptions =
        withContext(Dispatchers.IO) {
            val labels = runCatching { api.labels(owner, repo).map { it.name } }.getOrDefault(emptyList())
            val assignees = runCatching { api.assignees(owner, repo).map { it.login } }.getOrDefault(emptyList())
            val milestones = runCatching {
                api.milestones(owner, repo).map { "#${it.number} ${it.title}" }
            }.getOrDefault(emptyList())
            var projectError: String? = null
            val projects = runCatching { loadProjects(owner, repo) }
                .onFailure { projectError = it.message ?: "Projects could not be loaded" }
                .getOrDefault(emptyList())
            IssueOrganiseOptions(labels, assignees, milestones, projects, projectError)
        }

    suspend fun addToProject(issue: GitHubIssue, project: ProjectSummary) {
        requireSignedIn()
        check(issue.nodeId.isNotBlank()) { "This issue cannot be added to a project yet. Refresh and try again." }
        withContext(Dispatchers.IO) {
            val query = "mutation { addProjectV2ItemById(input: {projectId: \"${project.id}\", " +
                "contentId: \"${issue.nodeId}\"}) { item { id } } }"
            val response = graphQlApi.query(GraphQlRequest(query))
            check(response.errors.isEmpty()) {
                response.errors.firstOrNull()?.message
                    ?: "GitHub did not allow adding this issue to the project. Check project permissions."
            }
        }
    }

    private suspend fun loadProjects(owner: String, repo: String): List<ProjectSummary> {
        val safeOwner = owner.replace("\"", "")
        val safeRepo = repo.replace("\"", "")
        val query = "query { repository(owner: \"$safeOwner\", name: \"$safeRepo\") " +
            "{ projectsV2(first: 20) { nodes { id title number } } } }"
        val response = graphQlApi.query(GraphQlRequest(query))
        check(response.errors.isEmpty()) {
            response.errors.firstOrNull()?.message
                ?: "Projects could not be loaded. Check project permissions."
        }
        return parseProjects(response.data)
    }

    private fun requireSignedIn() {
        check(!tokenStore.guestMode() && tokenStore.read() != null) {
            "Sign in with GitHub to comment, react, or organise issues. Guest mode is read-only."
        }
    }

    companion object {
        val REACTIONS = setOf("+1", "-1", "laugh", "confused", "heart", "hooray", "rocket", "eyes")
    }
}

internal fun parseProjects(data: JsonObject?): List<ProjectSummary> {
    val nodes = data?.get("repository")?.jsonObject
        ?.get("projectsV2")?.jsonObject
        ?.get("nodes")?.jsonArray ?: return emptyList()
    return nodes.mapNotNull { node ->
        val obj = runCatching { node.jsonObject }.getOrNull() ?: return@mapNotNull null
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        ProjectSummary(id, title, obj["number"]?.jsonPrimitive?.intOrNull ?: 0)
    }
}
