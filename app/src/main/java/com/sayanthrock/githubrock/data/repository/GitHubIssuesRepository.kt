package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubIssue
import com.sayanthrock.githubrock.core.model.IssueComment
import com.sayanthrock.githubrock.core.model.IssueArtifact
import com.sayanthrock.githubrock.core.model.IssueArtifactLinks
import com.sayanthrock.githubrock.core.model.IssueArtifactRequest
import com.sayanthrock.githubrock.core.model.IssueArtifactUpdateRequest
import com.sayanthrock.githubrock.core.model.IssueReactionRequest
import com.sayanthrock.githubrock.core.model.ProjectSummary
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
    val projectError: String? = null,
    val optionsError: String? = null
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
            api.updateIssue(owner, repo, issueNumber, PatchBodies.issueState(state))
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
                PatchBodies.issueMetadata(labels, assignees, milestone)
            )
        }
    }

    suspend fun organiseOptions(owner: String, repo: String): IssueOrganiseOptions =
        withContext(Dispatchers.IO) {
            var optionsError: String? = null
            fun recordError(error: Throwable) {
                if (optionsError == null) {
                    optionsError = "Labels, assignees or milestones could not be loaded: " +
                        (error.message ?: "unknown error")
                }
            }
            val labels = runCatching { api.labels(owner, repo).map { it.name } }
                .onFailure(::recordError).getOrDefault(emptyList())
            val assignees = runCatching { api.assignees(owner, repo).map { it.login } }
                .onFailure(::recordError).getOrDefault(emptyList())
            val milestones = runCatching {
                api.milestones(owner, repo).map { "#${it.number} ${it.title}" }
            }.onFailure(::recordError).getOrDefault(emptyList())
            var projectError: String? = null
            val projects = runCatching { loadProjects(owner, repo) }
                .onFailure { projectError = it.message ?: "Projects could not be loaded" }
                .getOrDefault(emptyList())
            IssueOrganiseOptions(labels, assignees, milestones, projects, projectError, optionsError)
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


    /** Issue artifacts list. Public repos can be read as guest. */
    suspend fun artifacts(owner: String, repo: String, issueNumber: Int): List<IssueArtifact> =
        withContext(Dispatchers.IO) {
            val response = api.issueArtifacts(owner, repo, issueNumber)
            when {
                response.isSuccessful -> response.body().orEmpty()
                response.code() == 404 -> throw IllegalStateException(
                    "Issue artifacts were not found for this issue (HTTP 404). " +
                        "They are available on GitHub Free, Team and Enterprise Cloud."
                )
                response.code() == 410 -> throw IllegalStateException(
                    "Issue artifacts are gone for this issue (HTTP 410)."
                )
                else -> throw IllegalStateException(
                    "Could not load issue artifacts (HTTP ${response.code()})."
                )
            }
        }

    suspend fun createArtifact(
        owner: String, repo: String, issueNumber: Int,
        type: String, name: String, body: String
    ): IssueArtifact {
        requireSignedIn()
        check(type in IssueArtifactLinks.types) { "Unsupported artifact type" }
        check(name.isNotBlank()) { "Artifact name cannot be empty" }
        check(body.isNotBlank()) { "Artifact content cannot be empty" }
        return withContext(Dispatchers.IO) {
            val response = api.createIssueArtifact(
                owner, repo, issueNumber,
                IssueArtifactRequest(type, name.trim(), body)
            )
            check(response.isSuccessful) { artifactWriteError(response.code(), "create") }
            checkNotNull(response.body()) { "GitHub did not return the created artifact." }
        }
    }

    suspend fun updateArtifact(
        owner: String, repo: String, issueNumber: Int, artifactNumber: Int,
        name: String, body: String
    ): IssueArtifact {
        requireSignedIn()
        check(name.isNotBlank()) { "Artifact name cannot be empty" }
        check(body.isNotBlank()) { "Artifact content cannot be empty" }
        return withContext(Dispatchers.IO) {
            val response = api.updateIssueArtifact(
                owner, repo, issueNumber, artifactNumber,
                IssueArtifactUpdateRequest(name.trim(), body)
            )
            check(response.isSuccessful) { artifactWriteError(response.code(), "edit") }
            checkNotNull(response.body()) { "GitHub did not return the updated artifact." }
        }
    }

    suspend fun deleteArtifact(owner: String, repo: String, issueNumber: Int, artifactNumber: Int) {
        requireSignedIn()
        withContext(Dispatchers.IO) {
            val response = api.deleteIssueArtifact(owner, repo, issueNumber, artifactNumber)
            check(response.isSuccessful) { artifactWriteError(response.code(), "delete") }
        }
    }

    private fun artifactWriteError(code: Int, action: String): String = when (code) {
        403 -> "GitHub did not allow you to $action this artifact (HTTP 403). " +
            "Updating the issue permission is required; guest mode is read-only."
        404 -> "Artifact not found (HTTP 404)."
        410 -> "Artifact is gone (HTTP 410)."
        422 -> "GitHub rejected the artifact (HTTP 422). Check the name and content."
        429 -> "Artifact writes are temporarily throttled (HTTP 429). Try again shortly."
        else -> "Could not $action artifact (HTTP $code)."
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
