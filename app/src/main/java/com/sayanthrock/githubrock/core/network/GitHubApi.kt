package com.sayanthrock.githubrock.core.network

import com.sayanthrock.githubrock.core.model.*
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Header
import retrofit2.http.HTTP
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * OAuth token endpoints. Device and refresh codes are credentials, so they
 * travel in the POST form body — never in the URL query string, where they
 * could be captured by logs, proxies, or diagnostics.
 */
interface GitHubAuthApi {
    @Headers("Accept: application/json")
    @FormUrlEncoded
    @POST("login/device/code") suspend fun requestDeviceCode(@Field("client_id") clientId: String, @Field("scope") scope: String): DeviceCodeResponse
    @Headers("Accept: application/json")
    @FormUrlEncoded
    @POST("login/oauth/access_token") suspend fun requestToken(@Field("client_id") clientId: String, @Field("device_code") deviceCode: String, @Field("grant_type") grantType: String = "urn:ietf:params:oauth:grant-type:device_code"): DeviceTokenResponse
    @Headers("Accept: application/json")
    @FormUrlEncoded
    @POST("login/oauth/access_token") suspend fun refreshToken(@Field("client_id") clientId: String, @Field("grant_type") grantType: String = "refresh_token", @Field("refresh_token") refreshToken: String): DeviceTokenResponse
}

interface GitHubRestApi {
    @GET("user") suspend fun me(@Header("Authorization") authorization: String? = null): GitHubUser
    @GET("users/{username}") suspend fun user(@Path("username") username: String): GitHubUser
    @GET("rate_limit") suspend fun rateLimit(): RateLimitResponse
    @GET("users/{username}/received_events") suspend fun receivedEvents(@Path("username") username: String, @Query("per_page") perPage: Int = 30): List<GitHubEvent>
    @GET("notifications") suspend fun notifications(@Query("all") all: Boolean = true, @Query("participating") participating: Boolean = false, @Query("page") page: Int = 1, @Query("per_page") perPage: Int = 50): List<GitHubNotification>
    // GitHub marks one thread read with PATCH; PUT on the thread path is
    // not a real endpoint and fails, so a single mark-read never stuck.
    @PATCH("notifications/threads/{threadId}") suspend fun markNotificationRead(@Path("threadId") threadId: String): Response<Unit>
    // Mark a thread as done: DELETE on the thread path (GitHub REST).
    @DELETE("notifications/threads/{threadId}") suspend fun markNotificationDone(@Path("threadId") threadId: String): Response<Unit>
    @PUT("notifications") suspend fun markNotificationsRead(@Body body: JsonObject): Response<Unit>
    @DELETE("notifications/threads/{threadId}/subscription") suspend fun unsubscribeNotificationThread(@Path("threadId") threadId: String): Response<Unit>
    @GET("repos/{owner}/{repo}/hash-algorithm") suspend fun repositoryHashAlgorithm(@Path("owner") owner: String, @Path("repo") repo: String): Response<RepositoryHashAlgorithmResponse>
    @GET("repos/{owner}/{repo}") suspend fun repository(@Path("owner") owner: String, @Path("repo") repo: String): GitHubRepositoryModel
    @GET("user/starred/{owner}/{repo}") suspend fun isRepositoryStarred(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>
    @PUT("user/starred/{owner}/{repo}") suspend fun starRepository(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>
    @DELETE("user/starred/{owner}/{repo}") suspend fun unstarRepository(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>
    @GET("user/starred") suspend fun starredRepositories(@Query("sort") sort: String = "updated", @Query("direction") direction: String = "desc", @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): List<GitHubRepositoryModel>
    @POST("repos/{owner}/{repo}/forks") suspend fun forkRepository(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): GitHubRepositoryModel
    @GET("user/orgs") suspend fun userOrganizations(@Query("per_page") perPage: Int = 100): List<Owner>
    @PATCH("repos/{owner}/{repo}") suspend fun updateRepository(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): GitHubRepositoryModel
    @POST("repos/{owner}/{repo}/merge-upstream") suspend fun mergeUpstream(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): JsonObject
    @POST("repos/{owner}/{repo}/releases") suspend fun createRelease(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: CreateReleaseRequest): Release
    @GET("user/repos") suspend fun repositories(@Query("affiliation") affiliation: String = "owner,collaborator,organization_member", @Query("sort") sort: String = "updated", @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): List<GitHubRepositoryModel>
    @GET("repositories") suspend fun publicRepositories(@Query("since") since: Long? = null, @Query("per_page") perPage: Int = 30): List<GitHubRepositoryModel>
    @GET("search/repositories") suspend fun searchRepositories(@Query("q") query: String, @Query("sort") sort: String = "updated", @Query("order") order: String = "desc", @Query("per_page") perPage: Int = 30, @Query("page") page: Int = 1): RepositorySearchResponse
    @GET("search/users") suspend fun searchUsers(@Query("q") query: String, @Query("sort") sort: String = "followers", @Query("order") order: String = "desc", @Query("per_page") perPage: Int = 30, @Query("page") page: Int = 1): com.sayanthrock.githubrock.core.model.UserSearchResponse
    @GET("search/code") suspend fun searchCode(@Query("q") query: String, @Query("per_page") perPage: Int = 30, @Query("page") page: Int = 1): CodeSearchResponse
    @GET("search/issues") suspend fun searchIssues(@Query("q") query: String, @Query("sort") sort: String = "updated", @Query("order") order: String = "desc", @Query("per_page") perPage: Int = 30, @Query("page") page: Int = 1): IssueSearchResponse
    @GET("search/commits") suspend fun searchCommits(@Query("q") query: String, @Query("sort") sort: String = "committer-date", @Query("order") order: String = "desc", @Query("per_page") perPage: Int = 30, @Query("page") page: Int = 1): CommitSearchResponse
    @GET("repos/{owner}/{repo}/contributors") suspend fun contributors(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 30, @Query("page") page: Int = 1): List<com.sayanthrock.githubrock.core.model.Contributor>
    // Repository traffic (last 14 days). GitHub requires push access, so
    // these return Response: a refusal is shown honestly, never as zeroes.
    @GET("repos/{owner}/{repo}/traffic/views") suspend fun trafficViews(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per") per: String = "day"): Response<TrafficViews>
    @GET("repos/{owner}/{repo}/traffic/clones") suspend fun trafficClones(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per") per: String = "day"): Response<TrafficClones>
    @GET("repos/{owner}/{repo}/traffic/popular/paths") suspend fun trafficPopularPaths(@Path("owner") owner: String, @Path("repo") repo: String): Response<List<PopularPath>>
    @GET("repos/{owner}/{repo}/traffic/popular/referrers") suspend fun trafficPopularReferrers(@Path("owner") owner: String, @Path("repo") repo: String): Response<List<PopularReferrer>>
    @GET("repos/{owner}/{repo}/readme") suspend fun readme(@Path("owner") owner: String, @Path("repo") repo: String, @Query("ref") ref: String? = null): ContentEntry
    @GET("repos/{owner}/{repo}/contents/{path}") suspend fun contents(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "path", encoded = true) path: String, @Query("ref") ref: String? = null): List<ContentEntry>
    @GET("repos/{owner}/{repo}/contents/{path}") suspend fun file(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "path", encoded = true) path: String, @Query("ref") ref: String? = null): ContentEntry
    @GET("repos/{owner}/{repo}/branches/{branch}/protection") suspend fun branchProtection(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "branch", encoded = true) branch: String): Response<Unit>
    @POST("repos/{owner}/{repo}/git/refs") suspend fun createBranch(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: GitRefRequest): Response<Unit>
    @DELETE("repos/{owner}/{repo}/git/refs/heads/{branch}") suspend fun deleteBranch(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "branch", encoded = true) branch: String): Response<Unit>
    @GET("repos/{owner}/{repo}/git/ref/heads/{branch}") suspend fun branchReference(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "branch", encoded = true) branch: String): GitReference
    @GET("repos/{owner}/{repo}/git/commits/{sha}") suspend fun gitCommit(@Path("owner") owner: String, @Path("repo") repo: String, @Path("sha") sha: String): JsonObject
    @POST("repos/{owner}/{repo}/git/blobs") suspend fun createGitBlob(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): JsonObject
    @POST("repos/{owner}/{repo}/git/trees") suspend fun createGitTree(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): JsonObject
    @POST("repos/{owner}/{repo}/git/commits") suspend fun createGitCommit(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): JsonObject
    @PATCH("repos/{owner}/{repo}/git/refs/heads/{branch}") suspend fun updateGitBranchRef(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "branch", encoded = true) branch: String, @Body body: JsonObject): JsonObject
    @PUT("repos/{owner}/{repo}/contents/{path}") suspend fun commitFile(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "path", encoded = true) path: String, @Body request: FileCommitRequest): Response<ContentEntry>
    @DELETE("repos/{owner}/{repo}/contents/{path}") suspend fun deleteFile(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "path", encoded = true) path: String, @Body request: FileDeleteRequest): Response<Unit>
    @POST("repos/{owner}/{repo}/pulls") suspend fun createPullRequest(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: PullRequestRequest): PullRequest
    @GET("repos/{owner}/{repo}/pulls/{pullNumber}") suspend fun pullRequest(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int): PullRequestDetail
    @GET("repos/{owner}/{repo}/issues/{issueNumber}") suspend fun issue(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int): GitHubIssue
    @POST("repos/{owner}/{repo}/issues/comments/{commentId}/reactions") suspend fun addIssueCommentReaction(@Path("owner") owner: String, @Path("repo") repo: String, @Path("commentId") commentId: Long, @Body request: IssueReactionRequest): IssueReaction
    @GET("repos/{owner}/{repo}/labels") suspend fun labels(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<GitHubLabel>
    @POST("repos/{owner}/{repo}/labels") suspend fun createLabel(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: JsonObject): GitHubLabel
    @PATCH("repos/{owner}/{repo}/labels/{name}") suspend fun updateLabel(@Path("owner") owner: String, @Path("repo") repo: String, @Path("name", encoded = true) name: String, @Body request: JsonObject): GitHubLabel
    @DELETE("repos/{owner}/{repo}/labels/{name}") suspend fun deleteLabel(@Path("owner") owner: String, @Path("repo") repo: String, @Path("name", encoded = true) name: String): Response<Unit>
    @GET("repos/{owner}/{repo}/milestones") suspend fun milestones(@Path("owner") owner: String, @Path("repo") repo: String, @Query("state") state: String = "open", @Query("per_page") perPage: Int = 100): List<Milestone>
    @POST("repos/{owner}/{repo}/milestones") suspend fun createMilestone(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: JsonObject): Milestone
    @PATCH("repos/{owner}/{repo}/milestones/{number}") suspend fun updateMilestone(@Path("owner") owner: String, @Path("repo") repo: String, @Path("number") number: Int, @Body request: JsonObject): Milestone
    @DELETE("repos/{owner}/{repo}/milestones/{number}") suspend fun deleteMilestone(@Path("owner") owner: String, @Path("repo") repo: String, @Path("number") number: Int): Response<Unit>
    @GET("repos/{owner}/{repo}/assignees") suspend fun assignees(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<Owner>
    @GET("repos/{owner}/{repo}/pulls/{pullNumber}/commits") suspend fun pullCommits(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int, @Query("per_page") perPage: Int = 100): List<PullCommit>
    @GET("repos/{owner}/{repo}/pulls/{pullNumber}/files") suspend fun pullFiles(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int, @Query("per_page") perPage: Int = 100): List<PullRequestFile>
    @GET("repos/{owner}/{repo}/check-suites/{checkSuiteId}") suspend fun checkSuite(@Path("owner") owner: String, @Path("repo") repo: String, @Path("checkSuiteId") checkSuiteId: Long): JsonObject
    @GET("repos/{owner}/{repo}/check-suites/{checkSuiteId}/check-runs") suspend fun checkSuiteRuns(@Path("owner") owner: String, @Path("repo") repo: String, @Path("checkSuiteId") checkSuiteId: Long, @Query("per_page") perPage: Int = 100): CheckRunsResponse
    @GET("repos/{owner}/{repo}/commits/{ref}/check-runs") suspend fun checkRuns(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "ref", encoded = true) ref: String, @Query("per_page") perPage: Int = 100): CheckRunsResponse
    @GET("repos/{owner}/{repo}/branches") suspend fun branches(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<BranchSummary>
    @GET("repos/{owner}/{repo}/issues/{issueNumber}/artifacts") suspend fun issueArtifacts(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Query("per_page") perPage: Int = 100): Response<List<IssueArtifact>>
    @POST("repos/{owner}/{repo}/issues/{issueNumber}/artifacts") suspend fun createIssueArtifact(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Body request: IssueArtifactRequest): Response<IssueArtifact>
    @PATCH("repos/{owner}/{repo}/issues/{issueNumber}/artifacts/{artifactNumber}") suspend fun updateIssueArtifact(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Path("artifactNumber") artifactNumber: Int, @Body request: IssueArtifactUpdateRequest): Response<IssueArtifact>
    @DELETE("repos/{owner}/{repo}/issues/{issueNumber}/artifacts/{artifactNumber}") suspend fun deleteIssueArtifact(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Path("artifactNumber") artifactNumber: Int): Response<Unit>
    @GET("repos/{owner}/{repo}/issues/{issueNumber}/comments") suspend fun issueComments(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Query("per_page") perPage: Int = 100): List<IssueComment>
    @POST("repos/{owner}/{repo}/issues/{issueNumber}/comments") suspend fun addIssueComment(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Body body: Map<String, String>): IssueComment
    @GET("repos/{owner}/{repo}/pulls/{pullNumber}/comments") suspend fun pullReviewComments(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int): List<PullRequestReviewComment>
    @POST("repos/{owner}/{repo}/pulls/comments/{commentId}/reactions") suspend fun addPullReaction(@Path("owner") owner: String, @Path("repo") repo: String, @Path("commentId") commentId: Int, @Body request: IssueReactionRequest): IssueReaction
    @POST("repos/{owner}/{repo}/pulls/{pullNumber}/requested_reviewers") suspend fun requestPullReviewers(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int, @Body request: Map<String, List<String>>): PullRequestDetail
    @HTTP(method = "DELETE", path = "repos/{owner}/{repo}/pulls/{pullNumber}/requested_reviewers", hasBody = true) suspend fun removePullReviewers(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int, @Body request: Map<String, List<String>>): PullRequestDetail
    @PATCH("repos/{owner}/{repo}/pulls/{pullNumber}") suspend fun updatePullDraftState(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int, @Body request: Map<String, Boolean>): PullRequestDetail
    @PUT("repos/{owner}/{repo}/issues/{issueNumber}/lock") suspend fun lockIssue(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Body request: Map<String, String>? = null): Response<Unit>
    @DELETE("repos/{owner}/{repo}/issues/{issueNumber}/lock") suspend fun unlockIssue(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int): Response<Unit>
    @GET("repos/{owner}/{repo}/pulls/{pullNumber}/reviews") suspend fun pullReviews(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int): List<PullRequestReview>
    @POST("repos/{owner}/{repo}/pulls/{pullNumber}/reviews") suspend fun submitPullReview(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int, @Body request: ReviewRequest): PullRequestReview
    @PUT("repos/{owner}/{repo}/pulls/{pullNumber}/merge") suspend fun mergePullRequest(@Path("owner") owner: String, @Path("repo") repo: String, @Path("pullNumber") pullNumber: Int, @Body request: Map<String, String>): MergeResponse
    @GET("repos/{owner}/{repo}/actions/runs/{runId}/jobs") suspend fun workflowJobs(@Path("owner") owner: String, @Path("repo") repo: String, @Path("runId") runId: Long): WorkflowJobsResponse
    @GET("repos/{owner}/{repo}/actions/runs/{runId}/artifacts") suspend fun workflowArtifacts(@Path("owner") owner: String, @Path("repo") repo: String, @Path("runId") runId: Long): WorkflowArtifactsResponse
    @GET("repos/{owner}/{repo}/actions/jobs/{jobId}/logs") suspend fun workflowJobLogs(@Path("owner") owner: String, @Path("repo") repo: String, @Path("jobId") jobId: Long): Response<ResponseBody>
    @GET("repos/{owner}/{repo}/issues") suspend fun issues(@Path("owner") owner: String, @Path("repo") repo: String, @Query("state") state: String = "open", @Query("per_page") perPage: Int = 100): List<GitHubIssue>
    @POST("repos/{owner}/{repo}/issues") suspend fun createIssue(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: CreateIssueRequest): GitHubIssue
    @PATCH("repos/{owner}/{repo}/issues/{issueNumber}") suspend fun updateIssue(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Body request: JsonObject): GitHubIssue
    @POST("repos/{owner}/{repo}/issues/{issueNumber}/reactions") suspend fun addIssueReaction(@Path("owner") owner: String, @Path("repo") repo: String, @Path("issueNumber") issueNumber: Int, @Body request: IssueReactionRequest): IssueReaction
    @GET("repos/{owner}/{repo}/pulls") suspend fun pullRequests(@Path("owner") owner: String, @Path("repo") repo: String, @Query("state") state: String = "open", @Query("per_page") perPage: Int = 100): List<PullRequestSummary>
    @GET("repos/{owner}/{repo}/actions/workflows") suspend fun workflows(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): WorkflowList
    @GET("repos/{owner}/{repo}/actions/runs") suspend fun workflowRuns(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 30): WorkflowRuns
    @GET("repos/{owner}/{repo}/actions/runs") suspend fun workflowRunsForHead(@Path("owner") owner: String, @Path("repo") repo: String, @Query("head_sha") headSha: String, @Query("per_page") perPage: Int = 30): WorkflowRuns
    @GET("repos/{owner}/{repo}/actions/workflows/{workflowId}/runs") suspend fun workflowRunsForWorkflow(@Path("owner") owner: String, @Path("repo") ownerRepo: String, @Path("workflowId") workflowId: Long, @Query("per_page") perPage: Int = 20): WorkflowRuns
    @GET("repos/{owner}/{repo}/actions/runs/{runId}") suspend fun workflowRun(@Path("owner") owner: String, @Path("repo") repo: String, @Path("runId") runId: Long): WorkflowRun
    @POST("repos/{owner}/{repo}/actions/workflows/{workflowId}/dispatches") suspend fun dispatchWorkflow(@Path("owner") owner: String, @Path("repo") repo: String, @Path("workflowId") workflowId: Long, @Body request: WorkflowDispatchRequest): Response<Unit>
    @POST("repos/{owner}/{repo}/actions/runs/{runId}/cancel") suspend fun cancelWorkflow(@Path("owner") owner: String, @Path("repo") repo: String, @Path("runId") runId: Long): Response<Unit>
    @POST("repos/{owner}/{repo}/actions/runs/{runId}/rerun") suspend fun rerunWorkflow(@Path("owner") owner: String, @Path("repo") repo: String, @Path("runId") runId: Long): Response<Unit>
    @GET("repos/{owner}/{repo}/code-scanning/ai-scan") suspend fun aiScanEnablement(@Path("owner") owner: String, @Path("repo") repo: String): Response<AiScanEnablement>
    @PATCH("repos/{owner}/{repo}/code-scanning/ai-scan") suspend fun updateAiScanEnablement(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: AiScanUpdateRequest): Response<AiScanEnablement>
    // Copilot code review repository settings need the 2026-03-10 API
    // version; Administration: read for GET, Administration: write for PATCH.
    @Headers("X-GitHub-Api-Version: 2026-03-10")
    @GET("repos/{owner}/{repo}/copilot/code-review/settings") suspend fun copilotCodeReviewSettings(@Path("owner") owner: String, @Path("repo") repo: String): Response<CopilotCodeReviewSettings>
    @Headers("X-GitHub-Api-Version: 2026-03-10")
    @PATCH("repos/{owner}/{repo}/copilot/code-review/settings") suspend fun updateCopilotCodeReviewSettings(@Path("owner") owner: String, @Path("repo") repo: String, @Body request: CopilotCodeReviewUpdateRequest): Response<CopilotCodeReviewSettings>
    @GET("repos/{owner}/{repo}/security-advisories") suspend fun securityAdvisories(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): Response<List<SecurityAdvisory>>
    @GET("repos/{owner}/{repo}/releases/latest") suspend fun latestRelease(@Path("owner") owner: String, @Path("repo") repo: String): Release
    /** Conditional latest-release check: stored ETag + signed-in token (AuthInterceptor). Authenticated 304 costs no primary quota; unauthenticated 304 still counts. */
    @GET("repos/{owner}/{repo}/releases/latest") suspend fun latestReleaseConditional(@Path("owner") owner: String, @Path("repo") repo: String, @Header("If-None-Match") etag: String?): Response<Release>
    @GET("repos/{owner}/{repo}/releases") suspend fun releasesConditional(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 30, @Header("If-None-Match") etag: String?): Response<List<Release>>
    @GET("repos/{owner}/{repo}/releases") suspend fun releases(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 30): List<Release>
    @PATCH("repos/{owner}/{repo}/releases/{releaseId}") suspend fun updateRelease(@Path("owner") owner: String, @Path("repo") repo: String, @Path("releaseId") releaseId: Long, @Body request: JsonObject): Release
    @DELETE("repos/{owner}/{repo}/releases/{releaseId}") suspend fun deleteRelease(@Path("owner") owner: String, @Path("repo") repo: String, @Path("releaseId") releaseId: Long): Response<Unit>

    // --- Sayanth Rock Mobile GitHub App connection state ---
    @GET("apps/{slug}") suspend fun githubApp(@Path("slug") slug: String): JsonObject
    @GET("user/installations") suspend fun userInstallations(@Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): JsonObject
    @GET("user/installations/{installationId}/repositories") suspend fun installationRepositories(@Path("installationId") installationId: Long, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): JsonObject
    // Enterprise organization installations (read-only). These only return data for a
    // GitHub App installed on that enterprise with the "Enterprise organization
    // installations" enterprise permission; see docs/ENTERPRISE_INSTALLATIONS.md.
    @GET("enterprises/{enterprise}/apps/installable_organizations") suspend fun enterpriseInstallableOrganizations(@Path("enterprise") enterprise: String, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): Response<List<JsonObject>>
    @GET("enterprises/{enterprise}/apps/organizations/{org}/installations") suspend fun enterpriseOrganizationInstallations(@Path("enterprise") enterprise: String, @Path("org") org: String, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): Response<List<JsonObject>>
    @GET("user/emails") suspend fun userEmails(): List<JsonObject>
    @GET("user/teams") suspend fun userTeams(@Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("user/subscriptions") suspend fun watchedRepositories(@Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): List<GitHubRepositoryModel>
    @GET("user/gists") suspend fun userGists(@Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("gists/{gistId}") suspend fun gist(@Path("gistId") gistId: String): JsonObject
    @POST("gists") suspend fun createGist(@Body body: JsonObject): JsonObject
    @DELETE("gists/{gistId}") suspend fun deleteGist(@Path("gistId") gistId: String): Response<Unit>
    // GitHub Packages (read-only). package_type is required by the API and
    // must be one of: npm, maven, rubygems, docker, nuget, container.
    // Classic OAuth/PAT tokens need the read:packages scope; GitHub App and
    // fine-grained tokens need the packages:read permission. Package names
    // can contain "/" (scoped npm, container paths), so the name path
    // segment stays URL-encoded (Retrofit encodes it by default).
    @GET("user/packages") suspend fun userPackages(@Query("package_type") packageType: String, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): List<JsonObject>
    @GET("orgs/{org}/packages") suspend fun organizationPackages(@Path("org") org: String, @Query("package_type") packageType: String, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): List<JsonObject>
    @GET("user/packages/{packageType}/{packageName}") suspend fun userPackage(@Path("packageType") packageType: String, @Path("packageName") packageName: String): JsonObject
    @GET("orgs/{org}/packages/{packageType}/{packageName}") suspend fun organizationPackage(@Path("org") org: String, @Path("packageType") packageType: String, @Path("packageName") packageName: String): JsonObject
    @GET("user/packages/{packageType}/{packageName}/versions") suspend fun userPackageVersions(@Path("packageType") packageType: String, @Path("packageName") packageName: String, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): List<JsonObject>
    @GET("orgs/{org}/packages/{packageType}/{packageName}/versions") suspend fun organizationPackageVersions(@Path("org") org: String, @Path("packageType") packageType: String, @Path("packageName") packageName: String, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): List<JsonObject>
    @GET("user/packages/{packageType}/{packageName}/versions/{versionId}") suspend fun userPackageVersion(@Path("packageType") packageType: String, @Path("packageName") packageName: String, @Path("versionId") versionId: Long): JsonObject
    @GET("orgs/{org}/packages/{packageType}/{packageName}/versions/{versionId}") suspend fun organizationPackageVersion(@Path("org") org: String, @Path("packageType") packageType: String, @Path("packageName") packageName: String, @Path("versionId") versionId: Long): JsonObject
    @GET("meta") suspend fun meta(): JsonObject
    @GET("emojis") suspend fun emojis(): JsonObject
    @GET("licenses/{key}") suspend fun license(@Path("key") key: String): JsonObject
    @GET("gitignore/templates/{name}") suspend fun gitignoreTemplate(@Path("name") name: String): JsonObject
    @GET("search/topics") suspend fun searchTopics(@Query("q") query: String, @Query("per_page") perPage: Int = 30): JsonObject
    @GET("search/labels") suspend fun searchLabels(@Query("q") query: String, @Query("repository_id") repositoryId: Long, @Query("per_page") perPage: Int = 30): JsonObject
    @GET("orgs/{org}") suspend fun organization(@Path("org") org: String): JsonObject
    @GET("orgs/{org}/members") suspend fun organizationMembers(@Path("org") org: String, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("orgs/{org}/teams") suspend fun organizationTeams(@Path("org") org: String, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("repos/{owner}/{repo}/topics") suspend fun repositoryTopics(@Path("owner") owner: String, @Path("repo") repo: String): JsonObject
    @PUT("repos/{owner}/{repo}/topics") suspend fun replaceRepositoryTopics(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): JsonObject
    @GET("repos/{owner}/{repo}/languages") suspend fun repositoryLanguages(@Path("owner") owner: String, @Path("repo") repo: String): JsonObject
    @GET("repos/{owner}/{repo}/tags") suspend fun repositoryTags(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("repos/{owner}/{repo}/commits/{ref}") suspend fun commit(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "ref", encoded = true) ref: String): JsonObject
    @GET("repos/{owner}/{repo}/commits") suspend fun repositoryCommits(@Path("owner") owner: String, @Path("repo") repo: String, @Query("sha") sha: String? = null, @Query("path") path: String? = null, @Query("per_page") perPage: Int = 30, @Query("page") page: Int = 1): List<JsonObject>
    @GET("repos/{owner}/{repo}/compare/{basehead}") suspend fun compareCommits(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "basehead", encoded = true) basehead: String): JsonObject
    @GET("repos/{owner}/{repo}/collaborators") suspend fun collaborators(@Path("owner") owner: String, @Path("repo") repo: String, @Query("affiliation") affiliation: String = "all", @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): Response<List<RepositoryCollaborator>>
    // Add or change a collaborator: 201 = invitation created, 204 = added
    // immediately or existing permission updated. Admin access required.
    @PUT("repos/{owner}/{repo}/collaborators/{username}") suspend fun addCollaborator(@Path("owner") owner: String, @Path("repo") repo: String, @Path("username") username: String, @Body request: CollaboratorPermissionRequest): Response<RepositoryInvitation>
    @DELETE("repos/{owner}/{repo}/collaborators/{username}") suspend fun removeCollaborator(@Path("owner") owner: String, @Path("repo") repo: String, @Path("username") username: String): Response<Unit>
    @GET("repos/{owner}/{repo}/invitations") suspend fun repositoryInvitations(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100, @Query("page") page: Int = 1): Response<List<RepositoryInvitation>>
    @DELETE("repos/{owner}/{repo}/invitations/{invitationId}") suspend fun deleteRepositoryInvitation(@Path("owner") owner: String, @Path("repo") repo: String, @Path("invitationId") invitationId: Long): Response<Unit>
    @GET("repos/{owner}/{repo}/forks") suspend fun forks(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<GitHubRepositoryModel>
    @GET("repos/{owner}/{repo}/stargazers") suspend fun stargazers(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("repos/{owner}/{repo}/subscribers") suspend fun subscribers(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("repos/{owner}/{repo}/subscription") suspend fun repositorySubscription(@Path("owner") owner: String, @Path("repo") repo: String): Response<JsonObject>
    @PUT("repos/{owner}/{repo}/subscription") suspend fun watchRepository(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): JsonObject
    @DELETE("repos/{owner}/{repo}/subscription") suspend fun unwatchRepository(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>
    @GET("repos/{owner}/{repo}/deployments") suspend fun deployments(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("repos/{owner}/{repo}/environments") suspend fun environments(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): JsonObject
    @GET("repos/{owner}/{repo}/pages") suspend fun pages(@Path("owner") owner: String, @Path("repo") repo: String): Response<JsonObject>
    @POST("repos/{owner}/{repo}/pages") suspend fun createPages(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): Response<JsonObject>
    @PUT("repos/{owner}/{repo}/pages") suspend fun updatePages(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): Response<JsonObject>
    @DELETE("repos/{owner}/{repo}/pages") suspend fun deletePages(@Path("owner") owner: String, @Path("repo") repo: String): Response<Unit>
    @GET("repos/{owner}/{repo}/pages/builds") suspend fun pagesBuilds(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 10): Response<JsonArray>
    @POST("repos/{owner}/{repo}/pages/builds") suspend fun requestPagesBuild(@Path("owner") owner: String, @Path("repo") repo: String): Response<JsonObject>
    @GET("repos/{owner}/{repo}/pages/builds/latest") suspend fun latestPagesBuild(@Path("owner") owner: String, @Path("repo") repo: String): Response<JsonObject>
    @GET("repos/{owner}/{repo}/dependabot/alerts") suspend fun dependabotAlerts(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): Response<List<JsonObject>>
    @GET("repos/{owner}/{repo}/code-scanning/alerts") suspend fun codeScanningAlerts(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): Response<List<JsonObject>>
    @GET("repos/{owner}/{repo}/secret-scanning/alerts") suspend fun secretScanningAlerts(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): Response<List<JsonObject>>
    @GET("repos/{owner}/{repo}/actions/artifacts") suspend fun actionsArtifacts(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): JsonObject
    @DELETE("repos/{owner}/{repo}/actions/artifacts/{artifactId}") suspend fun deleteActionsArtifact(@Path("owner") owner: String, @Path("repo") repo: String, @Path("artifactId") artifactId: Long): Response<Unit>
    @GET("repos/{owner}/{repo}/actions/caches") suspend fun actionsCaches(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): ActionsCachesResponse
    @GET("repos/{owner}/{repo}/actions/cache/usage") suspend fun actionsCacheUsage(@Path("owner") owner: String, @Path("repo") repo: String): ActionsCacheUsage
    @DELETE("repos/{owner}/{repo}/actions/caches/{cacheId}") suspend fun deleteActionsCache(@Path("owner") owner: String, @Path("repo") repo: String, @Path("cacheId") cacheId: Long): Response<Unit>
    @GET("repos/{owner}/{repo}/actions/secrets") suspend fun actionsSecrets(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): JsonObject
    @GET("repos/{owner}/{repo}/actions/variables") suspend fun actionsVariables(@Path("owner") owner: String, @Path("repo") repo: String, @Query("per_page") perPage: Int = 100): JsonObject
    @POST("repos/{owner}/{repo}/actions/runs/{runId}/rerun-failed-jobs") suspend fun rerunFailedJobs(@Path("owner") owner: String, @Path("repo") repo: String, @Path("runId") runId: Long): Response<Unit>
    @GET("repos/{owner}/{repo}/releases/tags/{tag}") suspend fun releaseByTag(@Path("owner") owner: String, @Path("repo") repo: String, @Path(value = "tag", encoded = true) tag: String): Release
    @GET("repos/{owner}/{repo}/releases/{releaseId}") suspend fun releaseById(@Path("owner") owner: String, @Path("repo") repo: String, @Path("releaseId") releaseId: Long): Release
    @GET("repos/{owner}/{repo}/releases/assets/{assetId}") suspend fun releaseAsset(@Path("owner") owner: String, @Path("repo") repo: String, @Path("assetId") assetId: Long): ReleaseAsset
    @POST("repos/{owner}/{repo}/releases/generate-notes") suspend fun generateReleaseNotes(@Path("owner") owner: String, @Path("repo") repo: String, @Body body: JsonObject): JsonObject
    @GET("repos/{owner}/{repo}/releases/{releaseId}/assets") suspend fun releaseAssets(@Path("owner") owner: String, @Path("repo") repo: String, @Path("releaseId") releaseId: Long, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @GET("gists/{gistId}/comments") suspend fun gistComments(@Path("gistId") gistId: String, @Query("per_page") perPage: Int = 100): List<JsonObject>
    @POST("gists/{gistId}/comments") suspend fun createGistComment(@Path("gistId") gistId: String, @Body body: JsonObject): JsonObject
    @DELETE("gists/{gistId}/comments/{commentId}") suspend fun deleteGistComment(@Path("gistId") gistId: String, @Path("commentId") commentId: Long): Response<Unit>
    @GET("gists/{gistId}/star") suspend fun isGistStarred(@Path("gistId") gistId: String): Response<Unit>
    @PUT("gists/{gistId}/star") suspend fun starGist(@Path("gistId") gistId: String): Response<Unit>
    @DELETE("gists/{gistId}/star") suspend fun unstarGist(@Path("gistId") gistId: String): Response<Unit>
    @POST("gists/{gistId}/forks") suspend fun forkGist(@Path("gistId") gistId: String): JsonObject
}
