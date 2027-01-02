package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.Duration
import java.time.Instant

@Serializable
data class GitHubUser(
    val login: String,
    val id: Long,
    @SerialName("avatar_url") val avatarUrl: String = "",
    val name: String? = null,
    val bio: String? = null,
    val location: String? = null,
    val blog: String? = null,
    val company: String? = null,
    val email: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("twitter_username") val twitterUsername: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    val hireable: Boolean? = null,
    @SerialName("public_repos") val publicRepos: Int = 0,
    val followers: Int = 0,
    val following: Int = 0
)
data class GitHubContributionDay(val date: String, val count: Int, val level: String)
data class GitHubOrganization(val login: String, val name: String? = null, val avatarUrl: String = "", val url: String = "")
data class GitHubSocialAccount(val displayName: String, val provider: String, val url: String)
data class GitHubUserStatus(
    val emoji: String? = null,
    val message: String? = null,
    val limitedAvailability: Boolean = false,
    val expiresAt: String? = null
) {
    val isSet: Boolean get() = !emoji.isNullOrBlank() || !message.isNullOrBlank() || limitedAvailability
}

data class GitHubPinnedRepository(
    val nodeId: String,
    val name: String,
    val nameWithOwner: String,
    val description: String? = null,
    val url: String = "",
    val isPrivate: Boolean = false,
    val stars: Int = 0,
    val language: String? = null
)

data class GitHubProfileDetails(
    val pronouns: String? = null, val contributionsLastYear: Int? = null,
    val contributionDays: List<GitHubContributionDay> = emptyList(),
    val organizations: List<GitHubOrganization> = emptyList(), val organizationCount: Int = 0,
    val socialAccounts: List<GitHubSocialAccount> = emptyList(), val highlights: List<String> = emptyList(),
    val status: GitHubUserStatus? = null,
    val pinnedRepositories: List<GitHubPinnedRepository> = emptyList(),
    val viewerCanChangePinnedItems: Boolean = false,
    val pinnedItemsRemaining: Int = 0
) { val orcid: GitHubSocialAccount? get() = socialAccounts.firstOrNull { it.url.contains("orcid.org/", ignoreCase = true) } }
data class GitHubProfileSnapshot(val profile: GitHubUser, val details: GitHubProfileDetails? = null)
data class DashboardPayload(
    val profile: GitHubUser,
    val rateLimit: RateLimit?,
    val repositories: List<GitHubRepositoryModel>,
    val organizationLogins: List<String> = emptyList(),
    val publicRepositories: List<GitHubRepositoryModel> = emptyList()
)
@Serializable data class Owner(val login: String, @SerialName("avatar_url") val avatarUrl: String = "", val type: String = "")
@Serializable data class GitHubRepositoryModel(
    val id: Long, @SerialName("node_id") val nodeId: String = "", val name: String, @SerialName("full_name") val fullName: String, val owner: Owner,
    val description: String? = null, val private: Boolean = false, val fork: Boolean = false,
    @SerialName("html_url") val htmlUrl: String = "", @SerialName("clone_url") val cloneUrl: String = "",
    @SerialName("default_branch") val defaultBranch: String = "main", val language: String? = null,
    @SerialName("stargazers_count") val stars: Int = 0, @SerialName("forks_count") val forks: Int = 0,
    @SerialName("open_issues_count") val openIssues: Int = 0, @SerialName("updated_at") val updatedAt: String = "",
    val topics: List<String> = emptyList(), @SerialName("is_template") val isTemplate: Boolean = false,
    val archived: Boolean = false, val disabled: Boolean = false,
    @SerialName("ssh_url") val sshUrl: String = "",
    @SerialName("allow_forking") val allowForking: Boolean? = null,
    val parent: ForkParent? = null,
    @SerialName("watchers_count") val watchersCount: Int = 0,
    @SerialName("subscribers_count") val subscribersCount: Int = 0,
    val size: Long = 0,
    val license: RepositoryLicense? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("pushed_at") val pushedAt: String? = null,
    @Transient val previewImageUrl: String? = null,
    /** Viewer permission when GitHub reports it; null = not reported. */
    val permissions: RepositoryPermissions? = null
) {
    /** Real watchers; GitHub's watchers_count mirrors stars on old payloads. */
    val watchers: Int get() = if (subscribersCount > 0) subscribersCount else watchersCount
    /** Repository size as GitHub reports it, in kilobytes. */
    val sizeKb: Long get() = size
}
@Serializable data class RepositoryLicense(
    val key: String = "", val name: String = "",
    @SerialName("spdx_id") val spdxId: String? = null
)
@Serializable data class ForkParent(
    val name: String = "", @SerialName("full_name") val fullName: String = "",
    val owner: Owner = Owner(""), @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("default_branch") val defaultBranch: String = "main"
)
@Serializable data class RepositorySearchResponse(@SerialName("total_count") val totalCount: Int, val items: List<GitHubRepositoryModel>)
@Serializable data class ContentEntry(val name: String = "", val path: String = "", val sha: String = "", val size: Long = 0, val type: String = "file", @SerialName("download_url") val downloadUrl: String? = null, val content: String? = null, val encoding: String? = null)
@Serializable data class GitHubIssue(val id: Long, @SerialName("node_id") val nodeId: String = "", val number: Int, val title: String, val state: String, val body: String? = null, val user: Owner, val labels: List<GitHubLabel> = emptyList(), val assignees: List<Owner> = emptyList(), val milestone: Milestone? = null, val reactions: IssueReactionSummary = IssueReactionSummary(), @SerialName("comments") val commentCount: Int = 0, @SerialName("updated_at") val updatedAt: String = "", @SerialName("pull_request") val pullRequest: PullRequestMarker? = null)
@Serializable data class PullRequestMarker(@SerialName("html_url") val htmlUrl: String? = null)
@Serializable data class GitHubLabel(
    val name: String,
    val color: String = "",
    val id: Long = 0,
    val description: String? = null,
    val default: Boolean = false
)
@Serializable data class Milestone(
    val number: Int,
    val title: String,
    val state: String = "open",
    val id: Long = 0,
    val description: String? = null,
    @SerialName("open_issues") val openIssues: Int = 0,
    @SerialName("closed_issues") val closedIssues: Int = 0,
    @SerialName("due_on") val dueOn: String? = null,
    @SerialName("html_url") val htmlUrl: String? = null
)
@Serializable data class IssueReactionSummary(@SerialName("+1") val plusOne: Int = 0, @SerialName("-1") val minusOne: Int = 0, val laugh: Int = 0, val hooray: Int = 0, val confused: Int = 0, val heart: Int = 0, val rocket: Int = 0, val eyes: Int = 0)
@Serializable data class IssueReaction(val id: Long = 0, val content: String = "")
@Serializable data class PullRequestSummary(val id: Long, @SerialName("node_id") val nodeId: String = "", val number: Int, val title: String, val state: String, val draft: Boolean = false, val user: Owner, val merged: Boolean? = null, val updatedAt: String = "", @SerialName("auto_merge") val autoMerge: PullRequestAutoMerge? = null)

/** Real auto-merge state from GitHub REST (`auto_merge`); null means auto-merge is off. */
@Serializable data class PullRequestAutoMerge(@SerialName("merge_method") val mergeMethod: String = "")

@Serializable
data class PullRequestDetail(
    val id: Long, @SerialName("node_id") val nodeId: String = "", val number: Int, val title: String, val state: String, val body: String? = null,
    val draft: Boolean = false, val merged: Boolean = false, @SerialName("mergeable") val mergeable: Boolean? = null,
    @SerialName("mergeable_state") val mergeableState: String? = null, @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("created_at") val createdAt: String = "", @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("closed_at") val closedAt: String? = null, val user: Owner, val assignees: List<Owner> = emptyList(),
    val requestedReviewers: List<Owner> = emptyList(), val labels: List<GitHubLabel> = emptyList(),
    val head: PullRequestBranch, val base: PullRequestBranch, @SerialName("commits") val commitCount: Int = 0,
    @SerialName("changed_files") val changedFiles: Int = 0, @SerialName("additions") val additions: Int = 0,
    @SerialName("deletions") val deletions: Int = 0,
    @SerialName("auto_merge") val autoMerge: PullRequestAutoMerge? = null
)
@Serializable data class PullRequestBranch(val label: String = "", val ref: String = "", val sha: String = "", val repo: GitHubRepositoryModel? = null)
@Serializable data class Workflow(val id: Long, val name: String, val path: String, val state: String)
@Serializable data class WorkflowList(@SerialName("total_count") val totalCount: Int, val workflows: List<Workflow>)
@Serializable data class WorkflowRun(
    val id: Long, val name: String? = null, @SerialName("display_title") val displayTitle: String = "",
    val status: String, val conclusion: String? = null, val event: String = "", @SerialName("head_branch") val headBranch: String? = null,
    @SerialName("html_url") val htmlUrl: String = "", @SerialName("created_at") val createdAt: String = "",
    @SerialName("run_started_at") val runStartedAt: String? = null, @SerialName("updated_at") val updatedAt: String? = null,
    val actor: Owner? = null, @SerialName("run_attempt") val runAttempt: Int = 1
)
fun WorkflowRun.runTime(now: Instant = Instant.now()): Duration? {
    if (displayState() == WorkflowDisplayState.Queued) return null
    val started = runStartedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    val finished = when (displayState()) {
        WorkflowDisplayState.Running -> now
        else -> updatedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: now
    }
    return Duration.ofSeconds((finished.epochSecond - started.epochSecond).coerceAtLeast(0))
}
fun Duration.formatRunTime(): String {
    val totalSeconds = seconds
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 && minutes > 0 -> "$hours h $minutes min"
        hours > 0 -> "$hours h"
        minutes > 0 && seconds > 0 -> "$minutes min $seconds sec"
        minutes > 0 -> "$minutes min"
        else -> "$seconds sec"
    }
}
@Serializable data class WorkflowRuns(@SerialName("total_count") val totalCount: Int, @SerialName("workflow_runs") val runs: List<WorkflowRun>)
@Serializable data class SecurityAdvisory(
    @SerialName("ghsa_id") val ghsaId: String = "",
    @SerialName("cve_id") val cveId: String? = null,
    val url: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val summary: String = "",
    val description: String? = null,
    val severity: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null,
    @SerialName("withdrawn_at") val withdrawnAt: String? = null
)
@Serializable data class Release(val id: Long, @SerialName("tag_name") val tagName: String, val name: String? = null, val body: String? = null, val draft: Boolean = false, val prerelease: Boolean = false, @SerialName("published_at") val publishedAt: String? = null, val assets: List<ReleaseAsset> = emptyList(), @SerialName("html_url") val htmlUrl: String? = null, @SerialName("created_at") val createdAt: String? = null, @SerialName("target_commitish") val targetCommitish: String? = null, @SerialName("tarball_url") val tarballUrl: String? = null, @SerialName("zipball_url") val zipballUrl: String? = null, @SerialName("assets_url") val assetsUrl: String? = null)
@Serializable data class ReleaseAsset(
    val id: Long,
    val name: String,
    val size: Long,
    @SerialName("url") val downloadUrl: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String? = null,
    @SerialName("content_type") val contentType: String? = null,
    val state: String? = null,
    @SerialName("download_count") val downloadCount: Long = 0,
    val digest: String? = null,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)
@Serializable data class RateLimitResponse(val rate: RateLimit)
@Serializable data class RateLimit(val limit: Int, val remaining: Int, val reset: Long)
@Serializable data class DeviceCodeResponse(@SerialName("device_code") val deviceCode: String, @SerialName("user_code") val userCode: String, @SerialName("verification_uri") val verificationUri: String, @SerialName("expires_in") val expiresIn: Int, val interval: Int = 5, @SerialName("verification_uri_complete") val verificationUriComplete: String? = null) {
    /** Direct verification link with the one-time code already filled in on GitHub. */
    val directVerificationUri: String
        get() = deviceVerificationUrl(verificationUri, verificationUriComplete, userCode)
}

internal fun deviceVerificationUrl(verificationUri: String, verificationUriComplete: String?, userCode: String): String {
    verificationUriComplete?.takeIf { it.isNotBlank() }?.let { return it }
    val base = verificationUri.trimEnd('/')
    // GitHub's device page accepts ?user_code= so the code is pre-filled even
    // when a backend proxy omits verification_uri_complete from its response.
    return if (base == "https://github.com/login/device" && userCode.isNotBlank()) {
        "$base?user_code=$userCode"
    } else {
        verificationUri
    }
}
@Serializable data class DeviceTokenResponse(@SerialName("access_token") val accessToken: String? = null, @SerialName("token_type") val tokenType: String? = null, val scope: String? = null, @SerialName("expires_in") val expiresIn: Long? = null, @SerialName("refresh_token") val refreshToken: String? = null, val error: String? = null, @SerialName("error_description") val errorDescription: String? = null, @SerialName("refresh_token_expires_in") val refreshTokenExpiresIn: Long? = null, val interval: Int? = null)
@Serializable data class CreateIssueRequest(val title: String, val body: String? = null, val labels: List<String>? = null, val assignees: List<String>? = null)
@Serializable data class UpdateIssueRequest(val state: String? = null, val title: String? = null, val body: String? = null, val labels: List<String>? = null, val assignees: List<String>? = null, val milestone: Int? = null)
@Serializable data class IssueReactionRequest(val content: String)
@Serializable data class CreateReleaseRequest(@SerialName("tag_name") val tagName: String, val name: String? = null, val body: String? = null, val draft: Boolean = true, val prerelease: Boolean = false, @SerialName("target_commitish") val targetCommitish: String? = null, @SerialName("generate_release_notes") val generateReleaseNotes: Boolean = false)
@Serializable data class UpdateReleaseRequest(val name: String? = null, val body: String? = null, val draft: Boolean, val prerelease: Boolean)
@Serializable data class WorkflowDispatchRequest(val ref: String, val inputs: Map<String, String> = emptyMap())
@Serializable data class GitRefRequest(val ref: String, val sha: String)
@Serializable data class GitReference(val ref: String, @SerialName("object") val target: GitObject)
@Serializable data class GitObject(val sha: String)
@Serializable data class FileCommitRequest(val message: String, val content: String, val branch: String, val sha: String? = null)
@Serializable data class FileDeleteRequest(val message: String, val branch: String, val sha: String)
@Serializable data class PullRequestRequest(val title: String, val head: String, val base: String, val body: String? = null, val draft: Boolean = false)
@Serializable data class PullRequest(val id: Long, val number: Int, val title: String, val state: String, @SerialName("html_url") val htmlUrl: String = "")
@Serializable data class IssueComment(val id: Long, val body: String, val user: Owner, @SerialName("created_at") val createdAt: String = "", val reactions: IssueReactionSummary = IssueReactionSummary())
@Serializable data class PullRequestFile(val filename: String = "", val status: String = "", val additions: Int = 0, val deletions: Int = 0, val changes: Int = 0, val patch: String? = null, val sha: String = "", @SerialName("raw_url") val rawUrl: String = "", @SerialName("contents_url") val contentsUrl: String = "")
@Serializable data class PullCommit(val sha: String = "", val commit: PullCommitInfo = PullCommitInfo(), val author: Owner? = null, @SerialName("html_url") val htmlUrl: String = "")
@Serializable data class PullCommitInfo(val message: String = "", val author: PullCommitAuthor = PullCommitAuthor())
@Serializable data class PullCommitAuthor(val name: String = "", val date: String? = null)
@Serializable data class CheckRunsResponse(@SerialName("total_count") val totalCount: Int = 0, @SerialName("check_runs") val checkRuns: List<CheckRun> = emptyList())
@Serializable data class CheckRun(val id: Long = 0, val name: String = "", val status: String = "", val conclusion: String? = null, @SerialName("html_url") val htmlUrl: String = "")
@Serializable data class BranchSummary(val name: String = "", val protected: Boolean = false)
data class ProjectSummary(val id: String, val title: String, val number: Int = 0)
@Serializable data class PullRequestReviewComment(val id: Long, val body: String? = null, @SerialName("diff_hunk") val diffHunk: String? = null, val path: String? = null, val position: Int? = null, val line: Int? = null, @SerialName("start_line") val startLine: Int? = null, @SerialName("original_position") val originalPosition: Int? = null, @SerialName("original_line") val originalLine: Int? = null, @SerialName("original_start_line") val originalStartLine: Int? = null, @SerialName("commit_id") val commitId: String = "", @SerialName("created_at") val createdAt: String = "", val user: Owner)
@Serializable data class ReviewRequest(val body: String, val event: String)
@Serializable data class PullRequestReview(val id: Long, val user: Owner, val body: String? = null, val state: String, @SerialName("submitted_at") val submittedAt: String? = null)
@Serializable data class WorkflowJob(
    val id: Long,
    val name: String,
    val status: String,
    val conclusion: String? = null,
    val steps: List<WorkflowStep> = emptyList(),
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    @SerialName("runner_name") val runnerName: String? = null,
    val labels: List<String> = emptyList()
)
@Serializable data class WorkflowStep(
    val name: String,
    val status: String,
    val conclusion: String? = null,
    @SerialName("started_at") val startedAt: String? = null,
    @SerialName("completed_at") val completedAt: String? = null
)
fun WorkflowStep.runTime(now: Instant = Instant.now()): Duration? {
    val started = startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return null
    val finished = completedAt?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: now
    return Duration.ofSeconds((finished.epochSecond - started.epochSecond).coerceAtLeast(0))
}
@Serializable data class WorkflowJobsResponse(@SerialName("total_count") val totalCount: Int = 0, val jobs: List<WorkflowJob> = emptyList())
@Serializable data class WorkflowArtifact(
    val id: Long,
    val name: String,
    @SerialName("archive_download_url") val archiveDownloadUrl: String,
    @SerialName("expired") val expired: Boolean = false,
    @SerialName("size_in_bytes") val sizeBytes: Long = 0,
    @SerialName("digest") val digest: String? = null,
    @SerialName("expires_at") val expiredAt: String? = null
)
@Serializable data class WorkflowArtifactsResponse(@SerialName("total_count") val totalCount: Int = 0, val artifacts: List<WorkflowArtifact> = emptyList())
@Serializable data class ActionsCache(
    val id: Long,
    val key: String = "",
    val ref: String = "",
    val version: String = "",
    @SerialName("size_in_bytes") val sizeBytes: Long = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("last_accessed_at") val lastAccessedAt: String? = null
)
@Serializable data class ActionsCachesResponse(
    @SerialName("total_count") val totalCount: Int = 0,
    @SerialName("actions_caches") val caches: List<ActionsCache> = emptyList()
)
@Serializable data class ActionsCacheUsage(
    @SerialName("full_name") val fullName: String = "",
    @SerialName("active_caches_size_in_bytes") val activeCachesSizeBytes: Long = 0,
    @SerialName("active_caches_count") val activeCachesCount: Int = 0
)

fun formatActionsCacheSize(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val units = listOf("KB", "MB", "GB", "TB")
    var value = bytes.toDouble()
    var unit = "B"
    for (next in units) {
        value /= 1024.0
        unit = next
        if (value < 1024.0) break
    }
    val text = if (value >= 100) "%.0f".format(java.util.Locale.US, value)
    else "%.1f".format(java.util.Locale.US, value).removeSuffix(".0")
    return "$text $unit"
}
@Serializable data class MergeResponse(val sha: String? = null, val merged: Boolean, val message: String)
enum class WorkflowDisplayState { Queued, Running, Success, Failed, Cancelled, Unknown }
fun WorkflowRun.displayState(): WorkflowDisplayState = when { status == "queued" || status == "waiting" || status == "pending" -> WorkflowDisplayState.Queued; status == "in_progress" -> WorkflowDisplayState.Running; conclusion == "success" -> WorkflowDisplayState.Success; conclusion == "failure" || conclusion == "timed_out" || conclusion == "action_required" -> WorkflowDisplayState.Failed; conclusion == "cancelled" || conclusion == "skipped" -> WorkflowDisplayState.Cancelled; else -> WorkflowDisplayState.Unknown }
@Serializable data class CodeSearchItem(
    val name: String,
    val path: String,
    val sha: String,
    @SerialName("html_url") val htmlUrl: String = "",
    val repository: GitHubRepositoryModel? = null
)
@Serializable data class CodeSearchResponse(@SerialName("total_count") val totalCount: Int = 0, val items: List<CodeSearchItem> = emptyList())
@Serializable data class IssueSearchItem(
    val id: Long,
    val number: Int,
    val title: String,
    val state: String,
    @SerialName("html_url") val htmlUrl: String = "",
    val user: Owner,
    @SerialName("repository_url") val repositoryUrl: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)
@Serializable data class IssueSearchResponse(@SerialName("total_count") val totalCount: Int = 0, val items: List<IssueSearchItem> = emptyList())
@Serializable data class CommitSearchItem(
    val sha: String,
    @SerialName("html_url") val htmlUrl: String = "",
    val repository: GitHubRepositoryModel? = null,
    val commit: CommitSearchCommit = CommitSearchCommit(),
    val author: Owner? = null
)
@Serializable data class CommitSearchCommit(val message: String = "", val author: CommitSearchAuthor = CommitSearchAuthor())
@Serializable data class CommitSearchAuthor(val name: String = "", val date: String? = null)
@Serializable data class CommitSearchResponse(@SerialName("total_count") val totalCount: Int = 0, val items: List<CommitSearchItem> = emptyList())
