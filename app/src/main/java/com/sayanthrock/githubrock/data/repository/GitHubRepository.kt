package com.sayanthrock.githubrock.data.repository

import android.util.Base64
import com.sayanthrock.githubrock.core.model.*
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.util.BuildRunTracker
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.core.util.IssueFormTemplate
import com.sayanthrock.githubrock.core.util.IssueForms
import com.sayanthrock.githubrock.core.util.SourceFileDecoder
import com.sayanthrock.githubrock.data.local.RepositoryDao
import com.sayanthrock.githubrock.data.local.RepositoryEntity
import java.util.Locale
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class GitHubRepository @Inject constructor(
    private val api: GitHubRestApi,
    private val graphQlApi: GitHubGraphQlApi,
    private val recentDao: RepositoryDao,
    private val artworkResolver: RepositoryArtworkResolver,
    private val profileDetailsResolver: GitHubProfileDetailsResolver
) {
    suspend fun dashboard(): DashboardPayload = withContext(Dispatchers.IO) {
        coroutineScope {
            val profile = async { api.me() }
            val rate = async {
                runCatchingPreservingCancellation { api.rateLimit().rate }.getOrNull()
            }
            val repositories = async { api.repositories() }
            val organizations = async {
                runCatchingPreservingCancellation { api.userOrganizations().map { it.login } }
                    .getOrDefault(emptyList())
            }
            // Home Public tab needs real global public repositories, not
            // only the signed-in user's collaborator/org repositories.
            val publicRepositories = async {
                runCatchingPreservingCancellation {
                    publicRepositoriesPage(RepositorySearchOptions()).repositories
                }.getOrDefault(emptyList())
            }
            DashboardPayload(
                profile = profile.await(),
                rateLimit = rate.await(),
                repositories = artworkResolver.attach(repositories.await()),
                organizationLogins = organizations.await(),
                publicRepositories = publicRepositories.await()
            )
        }
    }

    suspend fun publicRepositories(query: String): List<GitHubRepositoryModel> =
        publicRepositories(RepositorySearchOptions(query = query))

    suspend fun publicRepositories(options: RepositorySearchOptions): List<GitHubRepositoryModel> =
        publicRepositoriesPage(options).repositories

    /**
     * One page of global repositories with real paging information.
     * [RepositoryPage.hasMore] is based on GitHub's total count and the raw
     * page size, so local filtering can never stop automatic loading early.
     */
    suspend fun publicRepositoriesPage(options: RepositorySearchOptions): RepositoryPage = withContext(Dispatchers.IO) {
        val perPage = options.perPage.coerceIn(1, 100)
        val page = options.page.coerceAtLeast(1)
        val response = api.searchRepositories(
            query = options.githubQuery(),
            sort = options.sort.apiValue,
            order = "desc",
            perPage = perPage,
            page = page
        )
        RepositoryPage(
            repositories = options.applyLocally(artworkResolver.attach(response.items)),
            page = page,
            perPage = perPage,
            totalCount = response.totalCount,
            hasMore = RepositoryPaging.hasMore(page, perPage, response.totalCount, response.items.size)
        )
    }

    suspend fun repository(owner: String, repo: String): GitHubRepositoryModel = withContext(Dispatchers.IO) {
        artworkResolver.attach(listOf(api.repository(owner, repo))).single()
    }

    suspend fun profile(login: String): GitHubProfileSnapshot = withContext(Dispatchers.IO) {
        coroutineScope {
            val profile = async { api.user(login) }
            val details = async {
                runCatchingPreservingCancellation { profileDetailsResolver.resolve(login) }.getOrNull()
            }
            val resolvedProfile = profile.await()
            val resolvedDetails = details.await()
            GitHubProfileSnapshot(resolvedProfile, resolvedDetails)
        }
    }

    /** True when starred, false when not, null when unknown (guest or network error). */
    suspend fun isRepositoryStarred(owner: String, repo: String): Boolean? = withContext(Dispatchers.IO) {
        runCatchingPreservingCancellation {
            when (api.isRepositoryStarred(owner, repo).code()) {
                204 -> true
                404 -> false
                else -> null
            }
        }.getOrNull()
    }

    suspend fun setRepositoryStarred(owner: String, repo: String, starred: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatchingPreservingCancellation {
            if (starred) api.starRepository(owner, repo).isSuccessful else api.unstarRepository(owner, repo).isSuccessful
        }.getOrDefault(false)
    }

    /** Real activity feed for the signed-in user; empty when signed out. */
    suspend fun activityFeed(): List<GitHubEvent> = activityFeedOrNull().orEmpty()

    /** Null when signed out or the feed cannot be loaded. */
    suspend fun activityFeedOrNull(): List<GitHubEvent>? = withContext(Dispatchers.IO) {
        runCatchingPreservingCancellation {
            api.receivedEvents(api.me().login, perPage = 50)
        }.getOrNull()
    }

    /** Real contributor count, capped at 100 (shown as "100+"). */
    suspend fun contributorCount(owner: String, repo: String): Int? = withContext(Dispatchers.IO) {
        runCatchingPreservingCancellation {
            api.contributors(owner, repo, perPage = 100).size
        }.getOrNull()
    }

    /** Personal login first, then organizations the user belongs to. */
    suspend fun forkOwners(): List<String> = withContext(Dispatchers.IO) {
        val me = api.me().login
        val orgs = runCatchingPreservingCancellation { api.userOrganizations().map { it.login } }.getOrDefault(emptyList())
        (listOf(me) + orgs).distinctBy { it.lowercase(Locale.ROOT) }
    }

    /** GitHub Pages site, or null when GitHub returns 404 (not enabled / hidden). */
    suspend fun pagesSite(owner: String, repo: String): PagesSite? = withContext(Dispatchers.IO) {
        val response = api.pages(owner, repo)
        when {
            response.isSuccessful -> response.body()?.let(::parsePagesSite)
            response.code() == 404 -> null
            else -> throw PagesException(
                pagesErrorMessage(response.code(), response.errorBody()?.string())
            )
        }
    }

    suspend fun pagesBuilds(owner: String, repo: String): List<PagesBuild> =
        withContext(Dispatchers.IO) {
            val response = api.pagesBuilds(owner, repo)
            when {
                response.isSuccessful -> response.body()?.let(::parsePagesBuilds).orEmpty()
                response.code() == 404 -> emptyList()
                else -> throw PagesException(
                    pagesErrorMessage(response.code(), response.errorBody()?.string())
                )
            }
        }

    suspend fun requestPagesBuild(owner: String, repo: String): PagesBuild =
        withContext(Dispatchers.IO) {
            val response = api.requestPagesBuild(owner, repo)
            if (response.isSuccessful) {
                response.body()?.let(::parsePagesBuild)
                    ?: throw PagesException("GitHub did not return the requested Pages build.")
            } else {
                throw PagesException(
                    pagesErrorMessage(response.code(), response.errorBody()?.string())
                )
            }
        }

    suspend fun createPagesSite(
        owner: String,
        repo: String,
        buildType: String,
        branch: String?,
        path: String?
    ): PagesSite = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("build_type", buildType)
            if (buildType == "legacy" && !branch.isNullOrBlank()) {
                put("source", buildJsonObject {
                    put("branch", branch.trim())
                    put("path", path?.takeIf { it == "/docs" } ?: "/")
                })
            }
        }
        val response = api.createPages(owner, repo, body)
        if (response.isSuccessful) {
            response.body()?.let(::parsePagesSite)
                ?: throw PagesException("GitHub did not return the Pages site.")
        } else {
            throw PagesException(
                pagesErrorMessage(response.code(), response.errorBody()?.string())
            )
        }
    }

    suspend fun updatePagesSite(
        owner: String,
        repo: String,
        customDomain: String?,
        httpsEnforced: Boolean?,
        buildType: String?,
        branch: String?,
        path: String?
    ): PagesSite = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            // Explicit null removes the custom domain on GitHub.
            put("cname", customDomain?.trim()?.takeIf(String::isNotEmpty)?.let(::JsonPrimitive)
                ?: JsonPrimitive(null as String?))
            httpsEnforced?.let { put("https_enforced", it) }
            buildType?.let { put("build_type", it) }
            if (!branch.isNullOrBlank()) {
                put("source", buildJsonObject {
                    put("branch", branch.trim())
                    put("path", path?.takeIf { it == "/docs" } ?: "/")
                })
            }
        }
        val response = api.updatePages(owner, repo, body)
        if (response.isSuccessful) {
            response.body()?.let(::parsePagesSite)
                ?: throw PagesException("GitHub did not return the Pages site.")
        } else {
            throw PagesException(
                pagesErrorMessage(response.code(), response.errorBody()?.string())
            )
        }
    }

    suspend fun deletePagesSite(owner: String, repo: String) = withContext(Dispatchers.IO) {
        val response = api.deletePages(owner, repo)
        if (!response.isSuccessful && response.code() != 404) {
            throw PagesException(
                pagesErrorMessage(response.code(), response.errorBody()?.string())
            )
        }
    }

    suspend fun forkRepository(
        owner: String, repo: String, organization: String? = null,
        name: String? = null, description: String? = null, defaultBranchOnly: Boolean = false
    ): GitHubRepositoryModel = withContext(Dispatchers.IO) {
        val fork = api.forkRepository(owner, repo, buildJsonObject {
            organization?.takeIf(String::isNotBlank)?.let { put("organization", it.trim()) }
            name?.takeIf(String::isNotBlank)?.let { put("name", it.trim()) }
            put("default_branch_only", defaultBranchOnly)
        })
        // The forks endpoint has no description parameter; apply it afterwards.
        val wanted = description?.trim().orEmpty()
        if (wanted.isNotEmpty() && wanted != fork.description.orEmpty()) {
            runCatchingPreservingCancellation {
                api.updateRepository(fork.owner.login, fork.name, buildJsonObject { put("description", wanted) })
            }.getOrDefault(fork)
        } else fork
    }

    /** Sync a fork branch with its upstream parent; returns GitHub's message. */
    suspend fun syncFork(owner: String, repo: String, branch: String): String = withContext(Dispatchers.IO) {
        val result = api.mergeUpstream(owner, repo, buildJsonObject { put("branch", branch.ifBlank { "main" }) })
        (result["message"] as? JsonPrimitive)?.content?.takeIf(String::isNotBlank)
            ?: "Fork synced with upstream."
    }

    suspend fun createRelease(
        owner: String,
        repo: String,
        tag: String,
        name: String,
        body: String,
        prerelease: Boolean,
        publishImmediately: Boolean,
        targetBranch: String,
        generateReleaseNotes: Boolean
    ): Release {
        check(BuildRunTracker.isSafeRef(tag)) { "Use a valid release tag" }
        check(targetBranch.isBlank() || BuildRunTracker.isSafeRef(targetBranch)) { "Use a valid target branch" }
        return api.createRelease(
            owner,
            repo,
            CreateReleaseRequest(
                tagName = tag,
                name = name.takeIf { it.isNotBlank() },
                body = body.takeIf { it.isNotBlank() },
                draft = !publishImmediately,
                prerelease = prerelease,
                // Blank lets GitHub use the repository default branch.
                targetCommitish = targetBranch.trim().takeIf { it.isNotBlank() },
                generateReleaseNotes = generateReleaseNotes
            )
        )
    }

    /** GitHub-generated release notes for an existing tag; returns name to body. */
    suspend fun generateReleaseNotes(owner: String, repo: String, tag: String): Pair<String, String> {
        check(BuildRunTracker.isSafeRef(tag)) { "Use a valid release tag" }
        val result: JsonObject = api.generateReleaseNotes(
            owner, repo,
            buildJsonObject { put("tag_name", tag.trim()) }
        )
        fun field(name: String) = (result[name] as? JsonPrimitive)?.content.orEmpty()
        return field("name") to field("body")
    }

    suspend fun deleteRelease(owner: String, repo: String, releaseId: Long): Boolean =
        api.deleteRelease(owner, repo, releaseId).isSuccessful

    suspend fun updateRelease(
        owner: String,
        repo: String,
        releaseId: Long,
        name: String,
        body: String,
        draft: Boolean,
        prerelease: Boolean
    ) = api.updateRelease(
        owner,
        repo,
        releaseId,
        PatchBodies.release(name, body, draft, prerelease)
    )

    suspend fun remember(repository: GitHubRepositoryModel) = recentDao.upsert(
        RepositoryEntity(
            id = repository.id,
            owner = repository.owner.login,
            name = repository.name,
            fullName = repository.fullName,
            description = repository.description,
            language = repository.language,
            stars = repository.stars,
            isPrivate = repository.private,
            updatedAt = repository.updatedAt
        )
    )

    suspend fun readme(owner: String, repo: String, ref: String?): String = withContext(Dispatchers.IO) {
        SourceFileDecoder.decode(api.readme(owner, repo, ref))
    }

    suspend fun contents(owner: String, repo: String, path: String, ref: String?) = api.contents(owner, repo, path, ref)
    suspend fun file(owner: String, repo: String, path: String, ref: String?) = api.file(owner, repo, path, ref)
    /**
     * True when the branch is protected, false when GitHub confirms it is
     * not (404), and null when protection could not be checked (no access,
     * rate limit, network) — unknown must not be shown as "not protected".
     */
    suspend fun branchProtected(owner: String, repo: String, branch: String): Boolean? {
        val response = api.branchProtection(owner, repo, branch)
        return when {
            response.isSuccessful -> true
            response.code() == 404 -> false
            else -> null
        }
    }

    suspend fun issues(owner: String, repo: String): List<GitHubIssue> =
        api.issues(owner, repo).filter { it.pullRequest == null }

    suspend fun createIssue(
        owner: String,
        repo: String,
        title: String,
        body: String,
        labels: List<String> = emptyList(),
        assignees: List<String> = emptyList()
    ): GitHubIssue {
        check(title.isNotBlank()) { "An issue title is required" }
        return api.createIssue(
            owner, repo,
            CreateIssueRequest(
                title,
                body.takeIf { it.isNotBlank() },
                labels.takeIf { it.isNotEmpty() },
                assignees.takeIf { it.isNotEmpty() }
            )
        )
    }

    data class IssueTemplateResult(
        val templates: List<IssueFormTemplate> = emptyList(),
        val blankIssuesEnabled: Boolean = true,
        val error: String? = null
    )

    /**
     * Real issue templates from .github/ISSUE_TEMPLATE on the default
     * branch: YAML issue forms and Markdown templates, plus config.yml
     * blank_issues_enabled. A missing folder simply means no templates;
     * other failures are reported, never hidden behind a fake list.
     */
    suspend fun issueTemplates(owner: String, repo: String): IssueTemplateResult =
        withContext(Dispatchers.IO) {
            val entries = try {
                api.contents(owner, repo, ".github/ISSUE_TEMPLATE", null)
            } catch (error: retrofit2.HttpException) {
                if (error.code() == 404) return@withContext IssueTemplateResult()
                return@withContext IssueTemplateResult(
                    error = "Issue templates could not be loaded (${error.code()})"
                )
            } catch (error: kotlinx.coroutines.CancellationException) {
                throw error
            } catch (error: Exception) {
                return@withContext IssueTemplateResult(
                    error = error.message ?: "Issue templates could not be loaded"
                )
            }
            var blankEnabled = true
            val templates = mutableListOf<IssueFormTemplate>()
            for (entry in entries.filter { it.type == "file" }.take(50)) {
                val lower = entry.name.lowercase()
                val isConfig = lower == "config.yml" || lower == "config.yaml"
                if (!isConfig && !lower.endsWith(".yml") && !lower.endsWith(".yaml") &&
                    !lower.endsWith(".md") && !lower.endsWith(".markdown")) continue
                val text = runCatching {
                    SourceFileDecoder.decode(api.file(owner, repo, entry.path, null))
                }.getOrNull() ?: continue
                if (isConfig) {
                    IssueForms.blankIssuesEnabled(text)?.let { blankEnabled = it }
                } else {
                    IssueForms.parse(entry.path, text)?.let { templates.add(it) }
                }
            }
            IssueTemplateResult(templates.sortedBy { it.name.lowercase() }, blankEnabled)
        }

    suspend fun updateIssueState(owner: String, repo: String, issueNumber: Int, state: String): GitHubIssue {
        val normalized = state.trim().lowercase(Locale.ROOT)
        check(normalized in ISSUE_STATES) { "Issue state must be open or closed" }
        return api.updateIssue(owner, repo, issueNumber, PatchBodies.issueState(normalized))
    }

    suspend fun updateIssueMetadata(
        owner: String,
        repo: String,
        issueNumber: Int,
        labels: List<String>,
        assignees: List<String>,
        milestone: Int?
    ) = api.updateIssue(
        owner,
        repo,
        issueNumber,
        PatchBodies.issueMetadata(labels, assignees, milestone)
    )

    suspend fun addIssueReaction(owner: String, repo: String, issueNumber: Int, content: String) =
        api.addIssueReaction(owner, repo, issueNumber, IssueReactionRequest(content))

    suspend fun pulls(owner: String, repo: String) = api.pullRequests(owner, repo)

    suspend fun createPullRequest(
        owner: String,
        repo: String,
        title: String,
        head: String,
        base: String,
        body: String
    ): PullRequest {
        check(title.isNotBlank()) { "A pull request title is required" }
        validateReviewBranches(base, head)
        return api.createPullRequest(owner, repo, PullRequestRequest(title, head, base, body.takeIf { it.isNotBlank() }))
    }

    suspend fun workflows(owner: String, repo: String) = api.workflows(owner, repo).workflows
    suspend fun runs(owner: String, repo: String) = api.workflowRuns(owner, repo).runs
    suspend fun runsForWorkflow(owner: String, repo: String, workflowId: Long) =
        api.workflowRunsForWorkflow(owner, repo, workflowId).runs
    suspend fun run(owner: String, repo: String, runId: Long) = api.workflowRun(owner, repo, runId)
    /** Real hash algorithm from the API; null = unknown, never guessed. */
    suspend fun repositoryHashAlgorithm(
        owner: String, repo: String
    ): com.sayanthrock.githubrock.core.model.RepositoryHashAlgorithm? =
        withContext(Dispatchers.IO) {
            val response = api.repositoryHashAlgorithm(owner, repo)
            if (!response.isSuccessful) return@withContext null
            com.sayanthrock.githubrock.core.model.RepositoryHashAlgorithm
                .fromApi(response.body()?.hashAlgorithm)
        }

    suspend fun securityAdvisories(owner: String, repo: String): List<SecurityAdvisory> = withContext(Dispatchers.IO) {
        val response = api.securityAdvisories(owner, repo)
        if (response.code() == 404) return@withContext emptyList()
        check(response.isSuccessful) { "Unable to load security advisories (HTTP ${response.code()})" }
        response.body().orEmpty()
            .filter { it.publishedAt != null && it.withdrawnAt == null }
            .sortedByDescending { it.publishedAt }
    }

    /**
     * Weekly AI Scan state from the documented API. 403/404 are honest
     * unavailable states (plan, permissions, or preview not enabled),
     * never fake success.
     */
    suspend fun aiScanEnablement(owner: String, repo: String): AiScanState = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.aiScanEnablement(owner, repo)
            when {
                response.isSuccessful -> AiScanState.Available(response.body() ?: AiScanEnablement())
                response.code() == 403 -> AiScanState.Unavailable(
                    "AI Scan is not available for this repository or your account (HTTP 403). " +
                        "Weekly AI Scan is a public preview for GitHub Team and Enterprise Cloud, " +
                        "and needs repository admin or security manager access."
                )
                response.code() == 404 -> AiScanState.Unavailable(
                    "AI Scan was not found for this repository (HTTP 404). It may not be enabled " +
                        "for this plan or repository yet."
                )
                else -> AiScanState.Unavailable("Could not load AI Scan status (HTTP ${response.code()}).")
            }
        }.getOrElse { error ->
            AiScanState.Unavailable(error.message ?: "Could not load AI Scan status.")
        }
    }

    /** Enable/disable the weekly schedule only; explicit user action. */
    suspend fun setWeeklyAiScan(owner: String, repo: String, enabled: Boolean): AiScanState =
        withContext(Dispatchers.IO) {
            runCatching {
                val value = if (enabled) "enabled" else "disabled"
                val response = api.updateAiScanEnablement(owner, repo, AiScanUpdateRequest(value))
                when {
                    response.isSuccessful -> {
                        val body = response.body() ?: AiScanEnablement()
                        if (body.scheduledRepositoryScan != null) {
                            AiScanState.Available(body)
                        } else {
                            // Reference may not echo the weekly field yet:
                            // re-read, and only then fall back to the
                            // confirmed PATCH value.
                            val reread = aiScanEnablement(owner, repo)
                            if (reread is AiScanState.Available &&
                                reread.enablement.scheduledRepositoryScan != null
                            ) reread else AiScanState.Available(
                                body.copy(scheduledRepositoryScan = value)
                            )
                        }
                    }
                    response.code() == 403 -> AiScanState.Unavailable(
                        "GitHub refused the change (HTTP 403). Weekly AI Scan needs GitHub Team " +
                            "or Enterprise Cloud and repository admin or security manager access."
                    )
                    response.code() == 404 -> AiScanState.Unavailable(
                        "AI Scan was not found for this repository (HTTP 404)."
                    )
                    response.code() == 422 -> AiScanState.Unavailable(
                        "GitHub could not apply the change (HTTP 422). An organization or " +
                            "enterprise policy may disallow AI Scan, or repository AI Scan " +
                            "must be enabled first."
                    )
                    else -> AiScanState.Unavailable(
                        "Could not update weekly AI Scan (HTTP ${response.code()})."
                    )
                }
            }.getOrElse { error ->
                AiScanState.Unavailable(error.message ?: "Could not update weekly AI Scan.")
            }
        }

    /**
     * Repository Copilot code review settings from the documented API.
     * 403/404 are honest unavailable states (Administration permission or
     * eligible Copilot plan missing), never fake data.
     */
    suspend fun copilotCodeReviewSettings(owner: String, repo: String): CopilotCodeReviewState =
        withContext(Dispatchers.IO) {
            runCatching {
                val response = api.copilotCodeReviewSettings(owner, repo)
                when {
                    response.isSuccessful -> response.body()?.let { CopilotCodeReviewState.Available(it) }
                        ?: CopilotCodeReviewState.Unavailable(
                            "GitHub returned no Copilot code review settings for this repository."
                        )
                    response.code() == 401 -> CopilotCodeReviewState.Unavailable(
                        "Sign in again to load Copilot code review settings (HTTP 401)."
                    )
                    response.code() == 403 -> CopilotCodeReviewState.Unavailable(
                        "Copilot code review settings are not available to your account for this " +
                            "repository (HTTP 403). Reading them needs repository administrator " +
                            "access (Administration: read), and Copilot needs an eligible plan " +
                            "(Pro, Pro+, Max, Business or Enterprise)."
                    )
                    response.code() == 404 -> CopilotCodeReviewState.Unavailable(
                        "Copilot code review settings were not found for this repository " +
                            "(HTTP 404). Copilot code review may not be available for this " +
                            "plan or repository, or your account may not have Administration access."
                    )
                    else -> CopilotCodeReviewState.Unavailable(
                        "Could not load Copilot code review settings (HTTP ${response.code()})."
                    )
                }
            }.getOrElse { error ->
                CopilotCodeReviewState.Unavailable(
                    error.message ?: "Could not load Copilot code review settings."
                )
            }
        }

    /**
     * Update repository Copilot code review settings; explicit user action
     * only. After a successful PATCH the settings are re-read so the UI
     * shows what GitHub actually stored.
     */
    suspend fun updateCopilotCodeReviewSettings(
        owner: String,
        repo: String,
        request: CopilotCodeReviewUpdateRequest
    ): CopilotCodeReviewState = withContext(Dispatchers.IO) {
        runCatching {
            val response = api.updateCopilotCodeReviewSettings(owner, repo, request)
            when {
                response.isSuccessful -> {
                    val reread = copilotCodeReviewSettings(owner, repo)
                    if (reread is CopilotCodeReviewState.Available) reread
                    else response.body()?.let { CopilotCodeReviewState.Available(it) } ?: reread
                }
                response.code() == 401 -> CopilotCodeReviewState.Unavailable(
                    "Sign in again to change Copilot code review settings (HTTP 401)."
                )
                response.code() == 403 -> CopilotCodeReviewState.Unavailable(
                    "GitHub refused the change (HTTP 403). Changing these settings needs " +
                        "repository administrator access (Administration: write), and Copilot " +
                        "needs an eligible plan (Pro, Pro+, Max, Business or Enterprise)."
                )
                response.code() == 404 -> CopilotCodeReviewState.Unavailable(
                    "Copilot code review settings were not found for this repository (HTTP 404)."
                )
                response.code() == 422 -> CopilotCodeReviewState.Unavailable(
                    "GitHub could not apply the change (HTTP 422). The chosen value may not " +
                        "be available for this repository, or an organization or enterprise " +
                        "policy may control it. Nothing was changed."
                )
                else -> CopilotCodeReviewState.Unavailable(
                    "Could not update Copilot code review settings (HTTP ${response.code()})."
                )
            }
        }.getOrElse { error ->
            CopilotCodeReviewState.Unavailable(
                error.message ?: "Could not update Copilot code review settings."
            )
        }
    }

    suspend fun securityPolicy(owner: String, repo: String): String? = withContext(Dispatchers.IO) {
        runCatching { SourceFileDecoder.decode(api.file(owner, repo, "SECURITY.md", null)) }
            .getOrNull()
            ?.takeIf(String::isNotBlank)
    }

    suspend fun releases(owner: String, repo: String) = api.releases(owner, repo)
    suspend fun contributors(owner: String, repo: String) = api.contributors(owner, repo, perPage = 100)

    /**
     * Real collaborators and pending invitations. Listing needs push
     * access; invitations need admin, so an invitations failure is kept
     * separate and never hides the collaborators GitHub did return.
     */
    suspend fun collaborators(owner: String, repo: String): CollaboratorsSnapshot =
        withContext(Dispatchers.IO) {
            val collaborators = mutableListOf<RepositoryCollaborator>()
            var page = 1
            while (page <= 10) {
                val response = api.collaborators(owner, repo, page = page)
                check(response.isSuccessful) {
                    CollaboratorPolicy.listErrorMessage(response.code())
                }
                val items = response.body().orEmpty()
                collaborators += items
                if (items.size < 100) break
                page++
            }
            var invitationsError: String? = null
            val invitations = runCatching {
                val all = mutableListOf<RepositoryInvitation>()
                var invitationPage = 1
                while (invitationPage <= 10) {
                    val response = api.repositoryInvitations(owner, repo, page = invitationPage)
                    check(response.isSuccessful) {
                        "Pending invitations could not be loaded (HTTP ${response.code()}). " +
                            "GitHub only shows them to a repository admin."
                    }
                    val items = response.body().orEmpty()
                    all += items
                    if (items.size < 100) break
                    invitationPage++
                }
                all
            }.onFailure { invitationsError = it.message }.getOrDefault(emptyList())
            val repositoryInfo = runCatching { api.repository(owner, repo) }.getOrNull()
            CollaboratorsSnapshot(
                collaborators = collaborators.sortedBy { it.login.lowercase() },
                invitations = invitations,
                invitationsError = invitationsError,
                viewerIsAdmin = repositoryInfo?.permissions?.admin,
                ownerType = repositoryInfo?.owner?.type?.takeIf(String::isNotBlank)
            )
        }

    /**
     * Add a collaborator or change their permission (same GitHub endpoint).
     * Returns what GitHub actually did: invitation sent, or added/updated.
     * Admin access required; a refusal throws with a plain explanation.
     */
    suspend fun addOrUpdateCollaborator(
        owner: String,
        repo: String,
        username: String,
        permission: CollaboratorPermission
    ): CollaboratorAddOutcome = withContext(Dispatchers.IO) {
        val login = username.trim()
        check(CollaboratorPolicy.isValidUsername(login)) { "Enter a valid GitHub username." }
        val response = api.addCollaborator(
            owner, repo, login, CollaboratorPermissionRequest(permission.apiValue)
        )
        when (response.code()) {
            201 -> CollaboratorAddOutcome.InvitationSent
            204 -> CollaboratorAddOutcome.AddedOrUpdated
            else -> error(
                CollaboratorPolicy.errorMessage(
                    "add @$login as a collaborator with ${permission.label} access",
                    response.code()
                )
            )
        }
    }

    /** Remove a collaborator. Admin access required; UI confirms first. */
    suspend fun removeCollaborator(owner: String, repo: String, username: String) =
        withContext(Dispatchers.IO) {
            val response = api.removeCollaborator(owner, repo, username.trim())
            check(response.isSuccessful) {
                CollaboratorPolicy.errorMessage(
                    "remove @${username.trim()} as a collaborator", response.code()
                )
            }
        }

    /**
     * Real Insights: 14-day views/clones, popular pages/referrers and
     * contributors. Traffic needs push (admin/write) access on GitHub; when
     * GitHub refuses, the traffic fields stay null and [RepositoryInsights.trafficError]
     * explains it — numbers are never invented. Contributors are public and
     * still load. Each part is isolated so one failure hides nothing else.
     */
    suspend fun repositoryInsights(owner: String, repo: String): RepositoryInsights =
        withContext(Dispatchers.IO) {
            coroutineScope {
                val views = async { runCatchingPreservingCancellation { api.trafficViews(owner, repo) }.getOrNull() }
                val clones = async { runCatchingPreservingCancellation { api.trafficClones(owner, repo) }.getOrNull() }
                val paths = async { runCatchingPreservingCancellation { api.trafficPopularPaths(owner, repo) }.getOrNull() }
                val referrers = async { runCatchingPreservingCancellation { api.trafficPopularReferrers(owner, repo) }.getOrNull() }
                val contributors = async {
                    runCatchingPreservingCancellation { api.contributors(owner, repo, perPage = 100) }
                }
                val viewsResponse = views.await()
                val clonesResponse = clones.await()
                val pathsResponse = paths.await()
                val referrersResponse = referrers.await()
                val contributorsResult = contributors.await()
                val failedCode = listOf(
                    viewsResponse?.code(), clonesResponse?.code(),
                    pathsResponse?.code(), referrersResponse?.code()
                ).firstOrNull { it != null && it !in 200..299 }
                RepositoryInsights(
                    views = viewsResponse?.takeIf { it.isSuccessful }?.body(),
                    clones = clonesResponse?.takeIf { it.isSuccessful }?.body(),
                    popularPaths = pathsResponse?.takeIf { it.isSuccessful }?.body().orEmpty(),
                    popularReferrers = referrersResponse?.takeIf { it.isSuccessful }?.body().orEmpty(),
                    contributors = contributorsResult.getOrDefault(emptyList()),
                    trafficError = when {
                        failedCode != null -> RepositoryInsightsPolicy.trafficErrorMessage(failedCode)
                        viewsResponse == null || clonesResponse == null ||
                            pathsResponse == null || referrersResponse == null ->
                            "Traffic could not be loaded. Check your connection, then try again."
                        else -> null
                    },
                    contributorsError = contributorsResult.exceptionOrNull()?.let {
                        it.message ?: "Contributors could not be loaded."
                    }
                )
            }
        }

    /** Cancel a pending invitation. Admin access required; UI confirms first. */
    suspend fun cancelRepositoryInvitation(owner: String, repo: String, invitationId: Long) =
        withContext(Dispatchers.IO) {
            val response = api.deleteRepositoryInvitation(owner, repo, invitationId)
            check(response.isSuccessful) {
                CollaboratorPolicy.errorMessage("cancel that invitation", response.code())
            }
        }

    suspend fun dispatch(
        owner: String,
        repo: String,
        workflowId: Long,
        ref: String,
        inputs: Map<String, String>
    ): Boolean {
        check(BuildRunTracker.isSafeRef(ref)) { "Use a valid branch or tag" }
        return api.dispatchWorkflow(owner, repo, workflowId, WorkflowDispatchRequest(ref, inputs)).isSuccessful
    }

    suspend fun cancel(owner: String, repo: String, runId: Long): Boolean =
        api.cancelWorkflow(owner, repo, runId).isSuccessful

    suspend fun rerun(owner: String, repo: String, runId: Long): Boolean =
        api.rerunWorkflow(owner, repo, runId).isSuccessful

    suspend fun rerunFailedJobs(owner: String, repo: String, runId: Long): Boolean =
        api.rerunFailedJobs(owner, repo, runId).isSuccessful

    suspend fun commitFileAndOpenPullRequest(
        owner: String,
        repo: String,
        path: String,
        content: String,
        currentSha: String?,
        baseBranch: String,
        featureBranch: String,
        commitMessage: String,
        pullTitle: String,
        pullBody: String
    ): PullRequest {
        validateFileOperationPaths(path, path)
        validateReviewBranches(baseBranch, featureBranch)
        check(commitMessage.isNotBlank()) { "A commit message is required" }
        check(pullTitle.isNotBlank()) { "A pull request title is required" }

        return withReviewBranch(owner, repo, baseBranch, featureBranch) {
            val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            check(
                api.commitFile(
                    owner,
                    repo,
                    path,
                    FileCommitRequest(commitMessage.trim(), encoded, featureBranch, currentSha)
                ).isSuccessful
            ) { "Unable to commit the file" }
            api.createPullRequest(
                owner,
                repo,
                PullRequestRequest(pullTitle.trim(), featureBranch, baseBranch, pullBody)
            )
        }
    }

    suspend fun renameOrMoveFileAndOpenPullRequest(
        owner: String,
        repo: String,
        sourcePath: String,
        destinationPath: String,
        sourceSha: String,
        content: String,
        baseBranch: String,
        featureBranch: String,
        commitMessage: String
    ): PullRequest {
        validateFileOperationPaths(sourcePath, destinationPath)
        validateReviewBranches(baseBranch, featureBranch)
        check(sourcePath != destinationPath) { "Choose a different destination path" }
        check(sourceSha.isNotBlank()) { "The source file version is unavailable" }
        check(commitMessage.isNotBlank()) { "A commit message is required" }

        return withReviewBranch(owner, repo, baseBranch, featureBranch) {
            val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
            check(
                api.commitFile(
                    owner,
                    repo,
                    destinationPath,
                    FileCommitRequest(commitMessage.trim(), encoded, featureBranch)
                ).isSuccessful
            ) { "Unable to create the destination file" }
            check(
                api.deleteFile(
                    owner,
                    repo,
                    sourcePath,
                    FileDeleteRequest(commitMessage.trim(), featureBranch, sourceSha)
                ).isSuccessful
            ) { "Unable to remove the original file from the review branch" }
            api.createPullRequest(
                owner,
                repo,
                PullRequestRequest(
                    "Move $sourcePath to $destinationPath",
                    featureBranch,
                    baseBranch,
                    "Prepared in GitHub Rock on a new review branch. The default branch was not overwritten."
                )
            )
        }
    }

    suspend fun deleteFileAndOpenPullRequest(
        owner: String,
        repo: String,
        path: String,
        sha: String,
        baseBranch: String,
        featureBranch: String,
        commitMessage: String
    ): PullRequest {
        validateFileOperationPaths(path, path)
        validateReviewBranches(baseBranch, featureBranch)
        check(sha.isNotBlank()) { "The file version is unavailable" }
        check(commitMessage.isNotBlank()) { "A commit message is required" }

        return withReviewBranch(owner, repo, baseBranch, featureBranch) {
            check(
                api.deleteFile(
                    owner,
                    repo,
                    path,
                    FileDeleteRequest(commitMessage.trim(), featureBranch, sha)
                ).isSuccessful
            ) { "Unable to delete the file from the review branch" }
            api.createPullRequest(
                owner,
                repo,
                PullRequestRequest(
                    "Delete $path",
                    featureBranch,
                    baseBranch,
                    "Prepared in GitHub Rock on a new review branch. The default branch was not overwritten."
                )
            )
        }
    }

    suspend fun issueComments(owner: String, repo: String, issueNumber: Int) =
        api.issueComments(owner, repo, issueNumber)

    suspend fun addIssueComment(owner: String, repo: String, issueNumber: Int, body: String): IssueComment {
        check(body.isNotBlank()) { "A comment cannot be empty" }
        return api.addIssueComment(owner, repo, issueNumber, mapOf("body" to body.trim()))
    }

    suspend fun addIssueCommentReaction(owner: String, repo: String, commentId: Long, content: String) =
        api.addIssueCommentReaction(owner, repo, commentId, IssueReactionRequest(content))

    suspend fun pullDetail(owner: String, repo: String, pullNumber: Int) = api.pullRequest(owner, repo, pullNumber)
    suspend fun commit(owner: String, repo: String, sha: String) = api.commit(owner, repo, sha)
    suspend fun releaseById(owner: String, repo: String, releaseId: Long) = api.releaseById(owner, repo, releaseId)
    suspend fun checkSuite(owner: String, repo: String, checkSuiteId: Long) = api.checkSuite(owner, repo, checkSuiteId)
    suspend fun checkSuiteRuns(owner: String, repo: String, checkSuiteId: Long) = api.checkSuiteRuns(owner, repo, checkSuiteId).checkRuns
    suspend fun pullFiles(owner: String, repo: String, pullNumber: Int) = api.pullFiles(owner, repo, pullNumber)
    suspend fun pullCommits(owner: String, repo: String, pullNumber: Int) = api.pullCommits(owner, repo, pullNumber)
    suspend fun runsForHead(owner: String, repo: String, headSha: String) =
        api.workflowRunsForHead(owner, repo, headSha).runs

    /** Direct edit on an existing branch (used for a PR head branch). */
    suspend fun updateFileOnBranch(owner: String, repo: String, path: String, content: String, sha: String, branch: String, commitMessage: String) {
        validateFileOperationPaths(path, path)
        check(sha.isNotBlank()) { "The file version is unavailable. Refresh and try again." }
        check(commitMessage.isNotBlank()) { "A commit message is required" }
        val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val response = api.commitFile(owner, repo, path, FileCommitRequest(commitMessage.trim(), encoded, branch, sha))
        check(response.isSuccessful) { fileWriteError(response.code(), "edit") }
    }

    /** Direct create of a new file on an existing branch (no sha yet). */
    suspend fun createFileOnBranch(owner: String, repo: String, path: String, content: String, branch: String, commitMessage: String) {
        validateFileOperationPaths(path, path)
        check(branch.isNotBlank()) { "The branch is unavailable. Refresh and try again." }
        check(commitMessage.isNotBlank()) { "A commit message is required" }
        val encoded = Base64.encodeToString(content.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
        val response = api.commitFile(owner, repo, path, FileCommitRequest(commitMessage.trim(), encoded, branch))
        check(response.isSuccessful) { fileWriteError(response.code(), "create") }
    }

    /** Direct delete on an existing branch (used for a PR head branch). */
    suspend fun deleteFileOnBranch(owner: String, repo: String, path: String, sha: String, branch: String, commitMessage: String) {
        validateFileOperationPaths(path, path)
        check(sha.isNotBlank()) { "The file version is unavailable. Refresh and try again." }
        check(commitMessage.isNotBlank()) { "A commit message is required" }
        val response = api.deleteFile(owner, repo, path, FileDeleteRequest(commitMessage.trim(), branch, sha))
        check(response.isSuccessful) { fileWriteError(response.code(), "delete") }
    }

    private fun fileWriteError(code: Int, action: String): String = when (code) {
        401 -> "Sign in again to $action this file."
        403 -> "GitHub refused permission to $action this file. You need write access to the branch, and branch protection may block direct changes."
        404 -> "File or branch not found. It may have moved, or you may not have access."
        409 -> "The file changed on GitHub since it was loaded. Refresh and try again."
        422 -> "GitHub could not $action this file. Check the branch and commit message."
        else -> "Unable to $action this file (HTTP $code)."
    }
    suspend fun checkRuns(owner: String, repo: String, ref: String) = api.checkRuns(owner, repo, ref).checkRuns
    suspend fun branches(owner: String, repo: String) = api.branches(owner, repo)
    suspend fun pullReviews(owner: String, repo: String, pullNumber: Int) =
        api.pullReviews(owner, repo, pullNumber)

    suspend fun submitPullReview(
        owner: String,
        repo: String,
        pullNumber: Int,
        event: String,
        body: String
    ): PullRequestReview {
        val normalizedEvent = event.trim().uppercase(Locale.ROOT)
        check(normalizedEvent in REVIEW_EVENTS) { "Unsupported pull request review event" }
        if (normalizedEvent != "APPROVE") check(body.isNotBlank()) { "A review comment is required" }
        return api.submitPullReview(owner, repo, pullNumber, ReviewRequest(body.trim(), normalizedEvent))
    }

    suspend fun mergePullRequest(
        owner: String,
        repo: String,
        pullNumber: Int,
        method: String
    ): MergeResponse {
        val normalizedMethod = method.trim().lowercase(Locale.ROOT)
        check(normalizedMethod in MERGE_METHODS) { "Use merge, squash, or rebase" }

        // GitHub is the final authority on branch protection and mergeability, but do
        // not issue a merge request while the PR is known to be blocked or conflicting.
        // `mergeable` can temporarily be null while GitHub computes the result, so
        // fail safely and ask the user to retry rather than assuming it is mergeable.
        val detail = api.pullRequest(owner, repo, pullNumber)
        check(detail.state == "open") { "Pull request #$pullNumber is not open" }
        check(!detail.draft) { "Draft pull requests cannot be merged" }
        check(!detail.merged) { "Pull request #$pullNumber is already merged" }
        check(detail.mergeable == true) {
            when (detail.mergeableState) {
                "behind" -> "Pull request #$pullNumber is behind its base branch. Update the branch before merging."
                "dirty" -> "Pull request #$pullNumber has merge conflicts. Resolve them before merging."
                "blocked" -> "Pull request #$pullNumber is blocked by repository rules, checks, or required reviews."
                "unstable" -> "Pull request #$pullNumber has failing or pending required checks."
                "unknown", null -> "GitHub has not finished calculating mergeability for #$pullNumber. Refresh and try again."
                else -> "Pull request #$pullNumber is not currently mergeable (${detail.mergeableState})."
            }
        }

        return api.mergePullRequest(owner, repo, pullNumber, mapOf("merge_method" to normalizedMethod))
    }

    /**
     * Real draft <-> ready-for-review toggle through GitHub GraphQL
     * (`convertPullRequestToDraft` / `markPullRequestReadyForReview`).
     * Returns the freshly loaded detail only after GitHub confirms the change;
     * permission or state problems surface as honest errors, never a fake toggle.
     */
    suspend fun setPullRequestDraft(
        owner: String,
        repo: String,
        pullNumber: Int,
        draft: Boolean
    ): PullRequestDetail {
        val detail = api.pullRequest(owner, repo, pullNumber)
        check(detail.state == "open") { "Pull request #$pullNumber is not open" }
        check(detail.draft != draft) {
            if (draft) "Pull request #$pullNumber is already a draft"
            else "Pull request #$pullNumber is already ready for review"
        }
        val response = graphQlApi.query(GraphQlRequest(PullRequestGraphQl.draftMutation(detail.nodeId, draft)))
        check(response.errors.isEmpty()) {
            PullRequestGraphQl.friendlyMutationError(
                response.errors.firstOrNull()?.message,
                if (draft) "convert this pull request to draft" else "mark this pull request ready for review"
            )
        }
        check(PullRequestGraphQl.draftFromResponse(response.data, draft) == draft) {
            "GitHub did not confirm the draft change for #$pullNumber. Refresh and try again."
        }
        return api.pullRequest(owner, repo, pullNumber)
    }

    /**
     * Real auto-merge on/off through GitHub GraphQL
     * (`enablePullRequestAutoMerge` / `disablePullRequestAutoMerge`).
     * Needs "Allow auto-merge" in the repository settings plus write access;
     * when GitHub refuses, its reason is shown instead of pretending it worked.
     * Enabling can merge immediately when every requirement already passes.
     */
    suspend fun setPullRequestAutoMerge(
        owner: String,
        repo: String,
        pullNumber: Int,
        enabled: Boolean,
        method: String
    ): PullRequestDetail {
        val normalizedMethod = method.trim().lowercase(Locale.ROOT)
        check(normalizedMethod in MERGE_METHODS) { "Use merge, squash, or rebase" }
        val detail = api.pullRequest(owner, repo, pullNumber)
        check(detail.state == "open") { "Pull request #$pullNumber is not open" }
        check(!detail.merged) { "Pull request #$pullNumber is already merged" }
        if (enabled) {
            check(!detail.draft) {
                "Draft pull requests cannot use auto-merge. Mark it ready for review first."
            }
        }
        check((detail.autoMerge != null) != enabled) {
            if (enabled) "Auto-merge is already on for #$pullNumber"
            else "Auto-merge is already off for #$pullNumber"
        }
        val response = graphQlApi.query(
            GraphQlRequest(PullRequestGraphQl.autoMergeMutation(detail.nodeId, enabled, normalizedMethod))
        )
        check(response.errors.isEmpty()) {
            PullRequestGraphQl.friendlyMutationError(
                response.errors.firstOrNull()?.message,
                if (enabled) "turn on auto-merge" else "turn off auto-merge"
            )
        }
        check(PullRequestGraphQl.autoMergeEnabledFromResponse(response.data, enabled) == enabled) {
            "GitHub did not confirm the auto-merge change for #$pullNumber. Refresh and try again."
        }
        return api.pullRequest(owner, repo, pullNumber)
    }

    suspend fun workflowJobs(owner: String, repo: String, runId: Long) =
        api.workflowJobs(owner, repo, runId).jobs

    suspend fun workflowArtifacts(owner: String, repo: String, runId: Long) =
        api.workflowArtifacts(owner, repo, runId).artifacts

    suspend fun actionsCaches(owner: String, repo: String): ActionsCachesResponse =
        api.actionsCaches(owner, repo)

    suspend fun actionsCacheUsage(owner: String, repo: String): ActionsCacheUsage =
        api.actionsCacheUsage(owner, repo)

    suspend fun deleteActionsCache(owner: String, repo: String, cacheId: Long) {
        val response = api.deleteActionsCache(owner, repo, cacheId)
        check(response.isSuccessful) {
            "GitHub refused to delete this cache (HTTP ${response.code()}). " +
                "Deleting caches needs Actions write access to the repository."
        }
    }

    suspend fun workflowJobLogs(owner: String, repo: String, jobId: Long): String {
        val response = api.workflowJobLogs(owner, repo, jobId)
        check(response.isSuccessful) { "Unable to load workflow logs (HTTP ${response.code()})" }
        val body = response.body() ?: error("GitHub returned an empty workflow log response")
        return body.use { it.string() }
    }

    private suspend fun <T> withReviewBranch(
        owner: String,
        repo: String,
        baseBranch: String,
        featureBranch: String,
        operation: suspend () -> T
    ): T {
        val baseSha = api.branchReference(owner, repo, baseBranch).target.sha
        check(api.createBranch(owner, repo, GitRefRequest("refs/heads/$featureBranch", baseSha)).isSuccessful) {
            "Unable to create the review branch"
        }

        var completed = false
        return try {
            operation().also { completed = true }
        } finally {
            if (!completed) cleanupReviewBranch(owner, repo, featureBranch)
        }
    }

    private suspend fun cleanupReviewBranch(owner: String, repo: String, featureBranch: String) {
        withContext(NonCancellable) {
            runCatchingPreservingCancellation {
                api.deleteBranch(owner, repo, featureBranch)
            }
        }
    }

    private fun validateReviewBranches(base: String, head: String) {
        check(BuildRunTracker.isSafeRef(base)) { "Use a valid base branch" }
        check(BuildRunTracker.isSafeRef(head)) { "Use a valid source branch" }
        check(base != head) { "Source and base branches must be different" }
    }

    private fun validateFileOperationPaths(source: String, destination: String) {
        check(isSafeFilePath(source)) { "Use a valid relative source path" }
        check(isSafeFilePath(destination)) { "Use a valid relative destination path" }
    }

    private fun isSafeFilePath(path: String): Boolean =
        path.isNotBlank() && !path.startsWith("/") && !path.contains("..") && !path.contains("\\")

    private companion object {
        const val MAX_EDITABLE_FILE_BYTES = 512 * 1024L
        val ISSUE_STATES = setOf("open", "closed")
        val REVIEW_EVENTS = setOf("APPROVE", "REQUEST_CHANGES", "COMMENT")
        val MERGE_METHODS = setOf("merge", "squash", "rebase")
    }
}

