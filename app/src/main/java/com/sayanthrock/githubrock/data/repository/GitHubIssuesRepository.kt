package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.GitHubIssue
import com.sayanthrock.githubrock.core.model.GitHubLabel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.IssueComment
import com.sayanthrock.githubrock.core.model.IssueArtifact
import com.sayanthrock.githubrock.core.model.IssueArtifactLinks
import com.sayanthrock.githubrock.core.model.IssueArtifactRequest
import com.sayanthrock.githubrock.core.model.IssueArtifactUpdateRequest
import com.sayanthrock.githubrock.core.model.IssueReactionRequest
import com.sayanthrock.githubrock.core.model.Milestone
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
import kotlinx.serialization.json.longOrNull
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

/** An issue reached through pinned issues, a parent, or sub-issues. */
data class RelatedIssue(
    val issue: GitHubIssue,
    val repositoryFullName: String = "",
    val url: String = ""
)

data class IssueHierarchy(
    val parent: RelatedIssue? = null,
    val subIssues: List<RelatedIssue> = emptyList(),
    val total: Int = 0,
    val completed: Int = 0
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

    suspend fun repositoryLabels(owner: String, repo: String): List<GitHubLabel> =
        withContext(Dispatchers.IO) { api.labels(owner, repo).sortedBy { it.name.lowercase() } }

    suspend fun createLabel(owner: String, repo: String, name: String, color: String, description: String): GitHubLabel {
        requireSignedIn()
        val cleanName = name.trim()
        check(cleanName.isNotEmpty()) { "Label name cannot be empty" }
        return withContext(Dispatchers.IO) {
            api.createLabel(owner, repo, PatchBodies.label(cleanName, normalizeLabelColor(color), description.trim()))
        }
    }

    suspend fun updateLabel(owner: String, repo: String, currentName: String, name: String, color: String, description: String): GitHubLabel {
        requireSignedIn()
        val cleanName = name.trim()
        check(cleanName.isNotEmpty()) { "Label name cannot be empty" }
        return withContext(Dispatchers.IO) {
            api.updateLabel(
                owner, repo, encodePathSegment(currentName),
                PatchBodies.label(cleanName, normalizeLabelColor(color), description.trim())
            )
        }
    }

    suspend fun deleteLabel(owner: String, repo: String, name: String) {
        requireSignedIn()
        withContext(Dispatchers.IO) {
            val response = api.deleteLabel(owner, repo, encodePathSegment(name))
            check(response.isSuccessful) { "GitHub could not delete this label (${response.code()})" }
        }
    }

    suspend fun repositoryMilestones(owner: String, repo: String): List<Milestone> =
        withContext(Dispatchers.IO) {
            api.milestones(owner, repo, state = "all")
                .sortedWith(compareBy<Milestone> { it.state != "open" }.thenBy { it.title.lowercase() })
        }

    suspend fun createMilestone(owner: String, repo: String, title: String, state: String, description: String, dueDate: String): Milestone {
        requireSignedIn()
        val cleanTitle = title.trim()
        check(cleanTitle.isNotEmpty()) { "Milestone title cannot be empty" }
        check(state == "open" || state == "closed") { "Milestone state must be open or closed" }
        return withContext(Dispatchers.IO) {
            api.createMilestone(owner, repo, PatchBodies.milestone(cleanTitle, state, description.trim(), milestoneDueOnIso(dueDate)))
        }
    }

    suspend fun updateMilestone(owner: String, repo: String, number: Int, title: String, state: String, description: String, dueDate: String): Milestone {
        requireSignedIn()
        val cleanTitle = title.trim()
        check(cleanTitle.isNotEmpty()) { "Milestone title cannot be empty" }
        check(state == "open" || state == "closed") { "Milestone state must be open or closed" }
        return withContext(Dispatchers.IO) {
            api.updateMilestone(owner, repo, number, PatchBodies.milestone(cleanTitle, state, description.trim(), milestoneDueOnIso(dueDate)))
        }
    }

    suspend fun deleteMilestone(owner: String, repo: String, number: Int) {
        requireSignedIn()
        withContext(Dispatchers.IO) {
            val response = api.deleteMilestone(owner, repo, number)
            check(response.isSuccessful) { "GitHub could not delete this milestone (${response.code()})" }
        }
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

    /**
     * Pinned issues for this repository (GitHub allows at most 3), read with
     * the GraphQL `pinnedIssues` connection. GraphQL needs a signed-in
     * account, so guest mode gets an honest message instead of a fake list.
     */
    suspend fun pinnedIssues(owner: String, repo: String): List<RelatedIssue> =
        withContext(Dispatchers.IO) {
            requireGraphQlSignedIn("Pinned issues")
            val query = "query { repository(owner: \"${safeGraphQlName(owner, "owner")}\", " +
                "name: \"${safeGraphQlName(repo, "repository")}\") " +
                "{ pinnedIssues(first: 3) { nodes { issue { $GRAPHQL_ISSUE_FIELDS } } } } }"
            parsePinnedIssues(graphQl(query, "Pinned issues could not be loaded."))
        }

    /** Pin or unpin this issue. GitHub requires write access and allows 3 pins. */
    suspend fun setPinned(issue: GitHubIssue, pinned: Boolean) {
        requireSignedIn()
        val nodeId = issue.nodeId.takeIf { GRAPHQL_NODE_ID.matches(it) }
            ?: throw IllegalStateException(
                "This issue cannot be pinned yet. Refresh the issue list and try again."
            )
        withContext(Dispatchers.IO) {
            val mutation = if (pinned) "pinIssue" else "unpinIssue"
            val query = "mutation { $mutation(input: {issueId: \"$nodeId\"}) { issue { number } } }"
            graphQl(
                query,
                if (pinned) {
                    "GitHub did not pin this issue. Pinning needs write access to the " +
                        "repository, and at most 3 issues can be pinned."
                } else {
                    "GitHub did not unpin this issue. Unpinning needs write access " +
                        "to the repository."
                }
            )
        }
    }

    /** Parent issue, sub-issues and completion summary for one issue. */
    suspend fun hierarchy(owner: String, repo: String, issueNumber: Int): IssueHierarchy =
        withContext(Dispatchers.IO) {
            requireGraphQlSignedIn("Sub-issues")
            val query = "query { repository(owner: \"${safeGraphQlName(owner, "owner")}\", " +
                "name: \"${safeGraphQlName(repo, "repository")}\") " +
                "{ issue(number: $issueNumber) { parent { $GRAPHQL_ISSUE_FIELDS } " +
                "subIssues(first: 100) { totalCount nodes { $GRAPHQL_ISSUE_FIELDS } } " +
                "subIssuesSummary { total completed } } } }"
            parseIssueHierarchy(graphQl(query, "Sub-issues could not be loaded."))
                ?: throw IllegalStateException(
                    "GitHub could not find issue #$issueNumber, or your account cannot access it."
                )
        }

    /**
     * Add an existing issue as a sub-issue. [reference] is an issue number in
     * this repository, `owner/repo#12`, or a github.com issue link. An issue
     * that already has a parent is not moved; GitHub's error is shown as-is.
     */
    suspend fun addSubIssue(
        owner: String,
        repo: String,
        parent: GitHubIssue,
        reference: String
    ) {
        requireSignedIn()
        val (childOwner, childRepo, childNumber) =
            parseIssueReference(reference, owner, repo)
                ?: throw IllegalStateException(
                    "Type an issue number, owner/repo#12, or a github.com issue link."
                )
        check(childNumber != parent.number || childOwner != owner || childRepo != repo) {
            "An issue cannot be its own sub-issue."
        }
        withContext(Dispatchers.IO) {
            val parentNodeId = parent.nodeId.takeIf { GRAPHQL_NODE_ID.matches(it) }
                ?: api.issue(owner, repo, parent.number).nodeId
            check(GRAPHQL_NODE_ID.matches(parentNodeId)) {
                "This issue cannot take sub-issues yet. Refresh and try again."
            }
            val childQuery = "query { repository(owner: \"${safeGraphQlName(childOwner, "owner")}\", " +
                "name: \"${safeGraphQlName(childRepo, "repository")}\") " +
                "{ issue(number: $childNumber) { id } } }"
            val childData = graphQl(
                childQuery,
                "Issue $childOwner/$childRepo#$childNumber could not be found."
            )
            val childNodeId = childData?.get("repository")?.jsonObject
                ?.get("issue")?.let { runCatching { it.jsonObject }.getOrNull() }
                ?.get("id")?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException(
                    "Issue $childOwner/$childRepo#$childNumber was not found, or your " +
                        "account cannot access it. Pull requests cannot be sub-issues."
                )
            val mutation = "mutation { addSubIssue(input: {issueId: \"$parentNodeId\", " +
                "subIssueId: \"$childNodeId\"}) { subIssue { number } } }"
            graphQl(
                mutation,
                "GitHub did not add the sub-issue. Adding needs access to update " +
                    "both issues, the sub-issue must not already have a parent, and a " +
                    "parent can have at most 100 sub-issues."
            )
        }
    }

    /** Remove a sub-issue from its parent. The issue itself is not deleted. */
    suspend fun removeSubIssue(parent: GitHubIssue, child: RelatedIssue) {
        requireSignedIn()
        val parentNodeId = parent.nodeId.takeIf { GRAPHQL_NODE_ID.matches(it) }
            ?: throw IllegalStateException("Refresh the issue and try again.")
        val childNodeId = child.issue.nodeId.takeIf { GRAPHQL_NODE_ID.matches(it) }
            ?: throw IllegalStateException("Refresh the sub-issues and try again.")
        withContext(Dispatchers.IO) {
            val mutation = "mutation { removeSubIssue(input: {issueId: \"$parentNodeId\", " +
                "subIssueId: \"$childNodeId\"}) { subIssue { number } } }"
            graphQl(
                mutation,
                "GitHub did not remove the sub-issue. Removing needs access " +
                    "to update both issues."
            )
        }
    }

    private fun requireGraphQlSignedIn(feature: String) {
        check(!tokenStore.guestMode() && tokenStore.read() != null) {
            "$feature use the GitHub GraphQL API, which needs a signed-in account. " +
                "Guest mode cannot load them; sign in with GitHub to see them."
        }
    }

    private fun safeGraphQlName(value: String, label: String): String {
        check(GRAPHQL_NAME.matches(value)) { "Invalid $label name." }
        return value
    }

    /** Runs one GraphQL operation and surfaces GitHub's own error message. */
    private suspend fun graphQl(query: String, failureHint: String): JsonObject? {
        val response = graphQlApi.query(GraphQlRequest(query))
        check(response.errors.isEmpty()) {
            val detail = response.errors.map { it.message }.filter(String::isNotBlank)
                .joinToString("; ")
            if (detail.isBlank()) failureHint else "$failureHint GitHub said: $detail"
        }
        return response.data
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
        private val GRAPHQL_NAME = Regex("[A-Za-z0-9_.-]+")
        private val GRAPHQL_NODE_ID = Regex("[A-Za-z0-9_=-]+")
        private const val GRAPHQL_ISSUE_FIELDS =
            "id databaseId number title state url updatedAt author { login } " +
                "comments { totalCount } labels(first: 10) { nodes { name color } } " +
                "repository { nameWithOwner }"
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

internal fun parsePinnedIssues(data: JsonObject?): List<RelatedIssue> {
    val nodes = data?.get("repository")?.jsonObject
        ?.get("pinnedIssues")?.jsonObject
        ?.get("nodes")?.jsonArray ?: return emptyList()
    return nodes.mapNotNull { node ->
        val issue = runCatching { node.jsonObject["issue"]?.jsonObject }.getOrNull()
            ?: return@mapNotNull null
        parseRelatedIssue(issue)
    }
}

internal fun parseIssueHierarchy(data: JsonObject?): IssueHierarchy? {
    val issue = data?.get("repository")?.jsonObject
        ?.get("issue")?.let { runCatching { it.jsonObject }.getOrNull() }
        ?: return null
    val parent = issue["parent"]?.let { runCatching { it.jsonObject }.getOrNull() }
        ?.let(::parseRelatedIssue)
    val subIssues = issue["subIssues"]?.jsonObject
        ?.get("nodes")?.jsonArray
        ?.mapNotNull { node ->
            runCatching { node.jsonObject }.getOrNull()?.let(::parseRelatedIssue)
        }
        ?: emptyList()
    val summary = issue["subIssuesSummary"]?.let { runCatching { it.jsonObject }.getOrNull() }
    return IssueHierarchy(
        parent = parent,
        subIssues = subIssues,
        total = summary?.get("total")?.jsonPrimitive?.intOrNull ?: subIssues.size,
        completed = summary?.get("completed")?.jsonPrimitive?.intOrNull
            ?: subIssues.count { it.issue.state == "closed" }
    )
}

internal fun parseRelatedIssue(obj: JsonObject): RelatedIssue? {
    val number = obj["number"]?.jsonPrimitive?.intOrNull ?: return null
    val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return null
    val labels = obj["labels"]?.jsonObject?.get("nodes")?.jsonArray
        ?.mapNotNull { node ->
            val label = runCatching { node.jsonObject }.getOrNull()
                ?: return@mapNotNull null
            val name = label["name"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            GitHubLabel(name, label["color"]?.jsonPrimitive?.contentOrNull.orEmpty())
        }
        ?: emptyList()
    val author = obj["author"]?.let { runCatching { it.jsonObject }.getOrNull() }
        ?.get("login")?.jsonPrimitive?.contentOrNull
    return RelatedIssue(
        issue = GitHubIssue(
            id = obj["databaseId"]?.jsonPrimitive?.longOrNull ?: number.toLong(),
            nodeId = obj["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            number = number,
            title = title,
            state = obj["state"]?.jsonPrimitive?.contentOrNull?.lowercase() ?: "open",
            user = Owner(author?.takeIf(String::isNotBlank) ?: "unknown"),
            labels = labels,
            commentCount = obj["comments"]?.jsonObject
                ?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0,
            updatedAt = obj["updatedAt"]?.jsonPrimitive?.contentOrNull.orEmpty()
        ),
        repositoryFullName = obj["repository"]?.jsonObject
            ?.get("nameWithOwner")?.jsonPrimitive?.contentOrNull.orEmpty(),
        url = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty()
    )
}

/**
 * Parses `12`, `#12`, `owner/repo#12` and github.com issue links into
 * (owner, repository, number). Returns null for anything else, including
 * pull-request links, which cannot be sub-issues.
 */
internal fun parseIssueReference(
    reference: String,
    defaultOwner: String,
    defaultRepo: String
): Triple<String, String, Int>? {
    val text = reference.trim()
    val name = "[A-Za-z0-9_.-]+"
    Regex("""^https?://github\.com/($name)/($name)/issues/(\d+)(?:[/?#].*)?$""")
        .matchEntire(text)?.let { match ->
            val number = match.groupValues[3].toIntOrNull()?.takeIf { it > 0 }
                ?: return null
            return Triple(match.groupValues[1], match.groupValues[2], number)
        }
    Regex("""^($name)/($name)#(\d+)$""").matchEntire(text)?.let { match ->
        val number = match.groupValues[3].toIntOrNull()?.takeIf { it > 0 }
            ?: return null
        return Triple(match.groupValues[1], match.groupValues[2], number)
    }
    Regex("""^#?(\d+)$""").matchEntire(text)?.let { match ->
        val number = match.groupValues[1].toIntOrNull()?.takeIf { it > 0 }
            ?: return null
        return Triple(defaultOwner, defaultRepo, number)
    }
    return null
}


internal fun normalizeLabelColor(color: String): String {
    val clean = color.trim().removePrefix("#").lowercase()
    check(clean.matches(Regex("[0-9a-f]{6}"))) { "Label color must be 6 hex digits, for example d73a4a" }
    return clean
}

internal fun milestoneDueOnIso(dueDate: String): String? {
    val clean = dueDate.trim()
    if (clean.isEmpty()) return null
    check(clean.matches(Regex("\\d{4}-\\d{2}-\\d{2}"))) { "Due date must use YYYY-MM-DD" }
    val date = runCatching { java.time.LocalDate.parse(clean) }.getOrElse {
        throw IllegalStateException("Due date is not a real date")
    }
    return date.atTime(23, 59, 59).toInstant(java.time.ZoneOffset.UTC).toString()
}

internal fun encodePathSegment(value: String): String =
    java.net.URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
