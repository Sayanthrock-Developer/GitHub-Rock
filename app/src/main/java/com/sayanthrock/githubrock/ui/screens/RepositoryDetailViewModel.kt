package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.*
import com.sayanthrock.githubrock.core.util.BuildRunTracker
import com.sayanthrock.githubrock.core.util.ForkOptions
import com.sayanthrock.githubrock.core.util.SourceFileDecoder
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class RepoSection(val title: String) { Overview("Overview"), Code("Code"), Issues("Issues"), Pulls("Pull Requests"), Actions("Actions"), Releases("Releases"), Collaborators("Collaborators"), Security("Security"), Insights("Insights") }

data class RepositoryDetailState(
    val section: RepoSection = RepoSection.Overview,
    val loading: Boolean = false,
    val contents: List<ContentEntry> = emptyList(),
    val branches: List<com.sayanthrock.githubrock.core.model.BranchSummary> = emptyList(),
    val currentBranch: String = "",
    val issues: List<GitHubIssue> = emptyList(),
    val pulls: List<PullRequestSummary> = emptyList(),
    val workflows: List<Workflow> = emptyList(),
    val runs: List<WorkflowRun> = emptyList(),
    val jobs: List<WorkflowJob> = emptyList(),
    val artifacts: List<WorkflowArtifact> = emptyList(),
    val releases: List<Release> = emptyList(),
    val securityAdvisories: List<SecurityAdvisory> = emptyList(),
    val securityPolicy: String? = null,
    val aiScan: AiScanState? = null,
    val aiScanBusy: Boolean = false,
    val copilotReview: CopilotCodeReviewState? = null,
    val copilotReviewBusy: Boolean = false,
    val issueComments: List<IssueComment> = emptyList(),
    val pullReviews: List<PullRequestReview> = emptyList(),
    val currentPath: String = "",
    val editor: FileEditorState? = null,
    val reader: RepositoryFileReaderState? = null,
    val error: String? = null,
    val message: String? = null,
    val forkOwners: List<String> = emptyList(),
    val forkOwnersLoading: Boolean = false,
    val forkBusy: Boolean = false,
    val forkError: String? = null,
    val createdFork: GitHubRepositoryModel? = null,
    val jobLog: String? = null,
    val hashAlgorithm: RepositoryHashAlgorithm? = null,
    val hashAlgorithmLoaded: Boolean = false,
    val collaborators: List<RepositoryCollaborator> = emptyList(),
    val collaboratorInvitations: List<RepositoryInvitation> = emptyList(),
    val collaboratorInvitationsError: String? = null,
    val collaboratorsBusy: Boolean = false,
    /** True/false when GitHub reported it; null = unknown, GitHub decides. */
    val viewerIsAdmin: Boolean? = null,
    val repositoryOwnerType: String? = null,
    val insights: RepositoryInsights? = null,
    val issueTemplates: List<com.sayanthrock.githubrock.core.util.IssueFormTemplate> = emptyList(),
    val issueTemplatesLoading: Boolean = false,
    val issueTemplatesLoaded: Boolean = false,
    val issueTemplatesError: String? = null,
    val blankIssuesEnabled: Boolean = true
)

data class RepositoryFileReaderState(
    val path: String,
    val content: String?,
    val rawUrl: String?,
    val sizeBytes: Long
)

data class FileEditorState(
    val path: String,
    val sha: String?,
    val content: String,
    val originalContent: String,
    /** Null when branch protection could not be checked; direct commit stays off then. */
    val branchProtected: Boolean?,
    val pullRequestUrl: String? = null,
    /** Branch the file was opened from; direct commits go here. */
    val branch: String = ""
)

@HiltViewModel
class RepositoryDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: GitHubRepository,
    private val tokenStore: TokenStore
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repo: String = checkNotNull(savedStateHandle["repo"])
    private var baseBranch: String = "main"
    private val _state = MutableStateFlow(RepositoryDetailState())
    val state: StateFlow<RepositoryDetailState> = _state.asStateFlow()

    private var hashAlgorithmRequested = false

    fun loadHashAlgorithm() {
        if (hashAlgorithmRequested) return
        hashAlgorithmRequested = true
        viewModelScope.launch {
            val algorithm = runCatching { repository.repositoryHashAlgorithm(owner, repo) }
                .getOrNull()
            _state.update { it.copy(hashAlgorithm = algorithm, hashAlgorithmLoaded = true) }
        }
    }

    fun setRepositoryDefaults(defaultBranch: String) {
        loadHashAlgorithm()
        if (defaultBranch.isNotBlank()) {
            baseBranch = defaultBranch
            if (_state.value.currentBranch.isBlank()) {
                _state.update { it.copy(currentBranch = defaultBranch) }
            }
        }
    }

    fun selectBranch(branch: String) {
        if (branch.isBlank() || branch == baseBranch) return
        baseBranch = branch
        _state.update { it.copy(currentBranch = branch, currentPath = "", editor = null, section = RepoSection.Code) }
        load(RepoSection.Code)
    }

    fun openParentDirectory() {
        val parent = _state.value.currentPath.substringBeforeLast('/', "")
        _state.update { it.copy(currentPath = parent, section = RepoSection.Code) }
        load(RepoSection.Code)
    }

    fun select(section: RepoSection) {
        _state.update { it.copy(section = section, error = null) }
        if (section != RepoSection.Overview) load(section)
    }

    fun openDirectory(path: String) {
        _state.update { it.copy(currentPath = path, section = RepoSection.Code) }
        load(RepoSection.Code)
    }

    /** Tapping a file opens its readable page directly, in the app. */
    fun openFileForReading(entry: ContentEntry) = viewModelScope.launch {
        if (entry.type != "file") return@launch
        _state.update { it.copy(loading = true, error = null, message = null, reader = null) }
        val kind = repositoryFileKind(entry.path)
        if (kind == RepositoryFileKind.Image || kind == RepositoryFileKind.Binary ||
            entry.size > MAX_EDITABLE_FILE_BYTES
        ) {
            _state.update {
                it.copy(
                    loading = false,
                    reader = RepositoryFileReaderState(entry.path, null, entry.downloadUrl, entry.size)
                )
            }
            return@launch
        }
        try {
            val fetched = repository.file(owner, repo, entry.path, baseBranch)
            val content = SourceFileDecoder.decode(fetched)
            _state.update {
                it.copy(
                    loading = false,
                    reader = RepositoryFileReaderState(
                        entry.path, content, fetched.downloadUrl ?: entry.downloadUrl, fetched.size
                    )
                )
            }
        } catch (error: Throwable) {
            _state.update {
                it.copy(
                    loading = false,
                    reader = RepositoryFileReaderState(entry.path, null, entry.downloadUrl, entry.size),
                    error = error.message ?: "Unable to open this file"
                )
            }
        }
    }

    fun closeReader() {
        _state.update { it.copy(reader = null, error = null) }
    }

    fun openFile(path: String) = viewModelScope.launch {
        if (path.isBlank()) return@launch
        _state.update { it.copy(loading = true, error = null, message = null, editor = null) }
        try {
            val entry = repository.file(owner, repo, path, baseBranch)
            if (entry.type != "file") error("Only text files can be opened")
            if (entry.size > MAX_EDITABLE_FILE_BYTES) error("This file is too large to edit in the app")
            val content = SourceFileDecoder.decode(entry)
            val branchProtected = runCatching {
                repository.branchProtected(owner, repo, baseBranch)
            }.getOrNull()
            _state.update {
                it.copy(
                    loading = false,
                    editor = FileEditorState(
                        path = path,
                        sha = entry.sha.takeIf(String::isNotBlank),
                        content = content,
                        originalContent = content,
                        branchProtected = branchProtected,
                        branch = baseBranch
                    ),
                    message = when (branchProtected) {
                        true -> "${baseBranch} is protected. Changes will be proposed through a new branch and pull request."
                        false -> "Changes use a new branch and pull request, or commit directly if you choose."
                        null -> "Branch protection could not be checked. Changes use a new branch and pull request."
                    }
                )
            }
        } catch (error: Throwable) {
            _state.update { it.copy(loading = false, error = error.message ?: "Unable to open this file") }
        }
    }

    fun startNewFile(path: String) = viewModelScope.launch {
        if (!isSafeFilePath(path)) {
            _state.update { it.copy(error = "Use a valid relative text-file path") }
            return@launch
        }
        val protected = runCatching {
            repository.branchProtected(owner, repo, baseBranch)
        }.getOrNull()
        _state.update {
            it.copy(
                error = null,
                message = when (protected) {
                    true -> "New file will be created on a review branch."
                    false -> "New file will be created on a review branch, or directly if you choose."
                    null -> "Branch protection could not be checked. New file will be created on a review branch."
                },
                editor = FileEditorState(path, null, "", "", protected, branch = baseBranch)
            )
        }
    }

    fun updateEditorContent(content: String) {
        _state.update { current -> current.editor?.let { current.copy(editor = it.copy(content = content)) } ?: current }
    }

    fun closeEditor() {
        _state.update { it.copy(editor = null, error = null, message = null) }
    }

    fun saveEditor(featureBranch: String, commitMessage: String) = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        val editor = _state.value.editor ?: return@launch
        if (!BuildRunTracker.isSafeRef(featureBranch)) {
            _state.update { it.copy(error = "Use a valid review branch name") }
            return@launch
        }
        if (commitMessage.isBlank()) {
            _state.update { it.copy(error = "A commit message is required") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching {
            repository.commitFileAndOpenPullRequest(
                owner = owner,
                repo = repo,
                path = editor.path,
                content = editor.content,
                currentSha = editor.sha,
                baseBranch = baseBranch,
                featureBranch = featureBranch,
                commitMessage = commitMessage.trim(),
                pullTitle = "Edit ${editor.path}",
                pullBody = "Prepared in GitHub Rock on a new review branch. The default branch was not overwritten."
            )
        }.onSuccess { pull ->
            _state.update {
                it.copy(
                    message = "Pull request #${pull.number} created",
                    editor = it.editor?.copy(
                        originalContent = it.editor.content,
                        pullRequestUrl = pull.htmlUrl
                    )
                )
            }
        }.onFailure { error ->
            _state.update { it.copy(error = error.message ?: "Unable to commit this file") }
        }
        _state.update { it.copy(loading = false) }
    }

    /**
     * Commits straight to the branch the file was opened from. Only offered
     * when that branch is not protected; GitHub still has the final say and
     * a refusal is shown, never hidden. New files (no sha) are created.
     */
    fun saveEditorDirectly(commitMessage: String) = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        val editor = _state.value.editor ?: return@launch
        if (commitMessage.isBlank()) {
            _state.update { it.copy(error = "A commit message is required") }
            return@launch
        }
        if (editor.branchProtected != false) {
            _state.update {
                it.copy(error = if (editor.branchProtected == true) {
                    "${editor.branch} is protected. Open a pull request instead."
                } else {
                    "Branch protection could not be checked. Open a pull request instead."
                })
            }
            return@launch
        }
        if (editor.branch.isBlank()) {
            _state.update { it.copy(error = "Reopen this file, then try again.") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching {
            val sha = editor.sha
            if (sha.isNullOrBlank()) {
                repository.createFileOnBranch(
                    owner, repo, editor.path, editor.content, editor.branch, commitMessage.trim()
                )
            } else {
                repository.updateFileOnBranch(
                    owner, repo, editor.path, editor.content, sha, editor.branch, commitMessage.trim()
                )
            }
            // Refresh the sha so the next direct commit does not conflict
            // with the commit we just made.
            runCatching {
                repository.file(owner, repo, editor.path, editor.branch).sha
                    .takeIf(String::isNotBlank)
            }.getOrNull()
        }.onSuccess { newSha ->
            _state.update {
                it.copy(
                    message = "Committed directly to ${editor.branch}",
                    editor = it.editor?.copy(
                        originalContent = it.editor.content,
                        sha = newSha ?: it.editor.sha
                    )
                )
            }
        }.onFailure { error ->
            _state.update { it.copy(error = error.message ?: "Unable to commit this file") }
        }
        _state.update { it.copy(loading = false) }
    }

    fun renameOrMoveFile(sourcePath: String, destinationPath: String, featureBranch: String, commitMessage: String) = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        if (!isSafeFilePath(sourcePath) || !isSafeFilePath(destinationPath) || sourcePath == destinationPath) {
            _state.update { it.copy(error = "Use a different valid relative destination path") }
            return@launch
        }
        if (!BuildRunTracker.isSafeRef(featureBranch) || commitMessage.isBlank()) {
            _state.update { it.copy(error = "Use a valid review branch and commit message") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching {
            val entry = repository.file(owner, repo, sourcePath, baseBranch)
            check(entry.type == "file") { "Only files can be renamed or moved" }
            check(entry.size <= MAX_EDITABLE_FILE_BYTES) { "This file is too large to move in the app" }
            repository.renameOrMoveFileAndOpenPullRequest(
                owner, repo, sourcePath, destinationPath, entry.sha, SourceFileDecoder.decode(entry),
                baseBranch, featureBranch, commitMessage.trim()
            )
        }.onSuccess { pull ->
            _state.update { it.copy(message = "Pull request #${pull.number} created for the file move") }
            load(RepoSection.Code)
        }.onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to rename or move the file") } }
        _state.update { it.copy(loading = false) }
    }

    fun deleteFile(path: String, featureBranch: String, commitMessage: String) = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        if (!isSafeFilePath(path)) {
            _state.update { it.copy(error = "Use a valid relative file path") }
            return@launch
        }
        if (!BuildRunTracker.isSafeRef(featureBranch) || commitMessage.isBlank()) {
            _state.update { it.copy(error = "Use a valid review branch and commit message") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching {
            val entry = repository.file(owner, repo, path, baseBranch)
            check(entry.type == "file") { "Only files can be deleted" }
            repository.deleteFileAndOpenPullRequest(owner, repo, path, entry.sha, baseBranch, featureBranch, commitMessage.trim())
        }.onSuccess { pull ->
            _state.update { it.copy(message = "Pull request #${pull.number} created to delete the file") }
            load(RepoSection.Code)
        }.onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to delete the file") } }
        _state.update { it.copy(loading = false) }
    }

    private fun requireSignedIn(): Boolean {
        val signedIn = !tokenStore.guestMode() && tokenStore.read() != null
        if (!signedIn) _state.update { it.copy(error = "Guest mode is read-only. Sign in with GitHub to make changes.") }
        return signedIn
    }

    fun mergePullRequest(number: Int, method: String = "merge") = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.mergePullRequest(owner, repo, number, method) }
            .onSuccess { result ->
                _state.update {
                    if (result.merged) it.copy(message = "Pull request #$number merged successfully")
                    else it.copy(error = "GitHub did not merge #$number: ${result.message}")
                }
                if (result.merged) load(RepoSection.Pulls)
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to merge pull request") } }
        _state.update { it.copy(loading = false) }
    }

    fun setPullDraft(number: Int, draft: Boolean) = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.setPullRequestDraft(owner, repo, number, draft) }
            .onSuccess {
                _state.update {
                    it.copy(
                        message = if (draft) "Pull request #$number converted to draft"
                        else "Pull request #$number marked ready for review"
                    )
                }
                load(RepoSection.Pulls)
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to change the draft state") } }
        _state.update { it.copy(loading = false) }
    }

    fun setPullAutoMerge(number: Int, enabled: Boolean, method: String = "merge") = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.setPullRequestAutoMerge(owner, repo, number, enabled, method) }
            .onSuccess { updated ->
                _state.update {
                    it.copy(
                        message = when {
                            updated.merged -> "Auto-merge merged pull request #$number"
                            enabled -> "Auto-merge is on for #$number. GitHub merges when every requirement passes."
                            else -> "Auto-merge is off for #$number"
                        }
                    )
                }
                load(RepoSection.Pulls)
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to change auto-merge") } }
        _state.update { it.copy(loading = false) }
    }

    fun loadJobLog(jobId: Long) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, jobLog = null) }
        runCatching { repository.workflowJobLogs(owner, repo, jobId) }
            .onSuccess { log -> _state.update { it.copy(jobLog = log.ifBlank { "No log output was returned by GitHub." }) } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to load workflow logs") } }
        _state.update { it.copy(loading = false) }
    }

    fun cancelWorkflow(runId: Long) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.cancel(owner, repo, runId) }
            .onSuccess { ok -> _state.update { if (ok) it.copy(message = "Workflow cancellation requested") else it.copy(error = "GitHub rejected the cancellation request") } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to cancel workflow") } }
        _state.update { it.copy(loading = false) }
    }

    fun rerunWorkflow(runId: Long) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.rerun(owner, repo, runId) }
            .onSuccess { ok -> _state.update { if (ok) it.copy(message = "Workflow rerun requested") else it.copy(error = "GitHub rejected the rerun request") } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to rerun workflow") } }
        _state.update { it.copy(loading = false) }
    }

    fun dispatchWorkflow(workflowId: Long, ref: String) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.dispatch(owner, repo, workflowId, ref, emptyMap()) }
            .onSuccess { ok -> _state.update { if (ok) it.copy(message = "Workflow dispatch requested") else it.copy(error = "GitHub rejected the workflow dispatch") } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to dispatch workflow") } }
        _state.update { it.copy(loading = false) }
    }

    fun loadIssueComments(issueNumber: Int) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, issueComments = emptyList()) }
        runCatching { repository.issueComments(owner, repo, issueNumber) }
            .onSuccess { comments -> _state.update { it.copy(issueComments = comments) } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to load issue comments") } }
        _state.update { it.copy(loading = false) }
    }

    fun addIssueComment(issueNumber: Int, body: String) = viewModelScope.launch {
        if (body.isBlank()) {
            _state.update { it.copy(error = "A comment cannot be empty") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.addIssueComment(owner, repo, issueNumber, body.trim()) }
            .onSuccess { comment -> _state.update { it.copy(issueComments = it.issueComments + comment, message = "Comment added") } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to add comment") } }
        _state.update { it.copy(loading = false) }
    }

    fun loadIssueTemplates() {
        if (_state.value.issueTemplatesLoaded || _state.value.issueTemplatesLoading) return
        _state.update { it.copy(issueTemplatesLoading = true, issueTemplatesError = null) }
        viewModelScope.launch {
            val result = runCatching { repository.issueTemplates(owner, repo) }
                .getOrElse {
                    GitHubRepository.IssueTemplateResult(
                        error = it.message ?: "Issue templates could not be loaded"
                    )
                }
            _state.update {
                it.copy(
                    issueTemplates = result.templates,
                    blankIssuesEnabled = result.blankIssuesEnabled,
                    issueTemplatesError = result.error,
                    issueTemplatesLoading = false,
                    issueTemplatesLoaded = true
                )
            }
        }
    }

    fun createIssue(
        title: String,
        body: String,
        labels: List<String> = emptyList(),
        assignees: List<String> = emptyList()
    ) = viewModelScope.launch {
        if (title.isBlank()) {
            _state.update { it.copy(error = "An issue title is required") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.createIssue(owner, repo, title.trim(), body.trim(), labels, assignees) }
            .onSuccess { issue -> _state.update { it.copy(issues = listOf(issue) + it.issues, message = "Issue #${issue.number} created") } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to create issue") } }
        _state.update { it.copy(loading = false) }
    }

    fun createPullRequest(title: String, head: String, base: String, body: String) = viewModelScope.launch {
        if (title.isBlank() || head.isBlank()) {
            _state.update { it.copy(error = "A pull request title and source branch are required") }
            return@launch
        }
        if (!head.matches(Regex("^[A-Za-z0-9._/-]+$"))) {
            _state.update { it.copy(error = "Use a valid source branch name") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.createPullRequest(owner, repo, title.trim(), head.trim(), base, body.trim()) }
            .onSuccess { pull ->
                _state.update { it.copy(message = "Pull request #${pull.number} created") }
                load(RepoSection.Pulls)
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to create pull request") } }
        _state.update { it.copy(loading = false) }
    }

    fun updateIssueState(issueNumber: Int, state: String) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.updateIssueState(owner, repo, issueNumber, state) }
            .onSuccess { updated ->
                _state.update { current ->
                    current.copy(
                        issues = current.issues.map { if (it.id == updated.id) updated else it },
                        message = "Issue #$issueNumber ${if (state == "closed") "closed" else "reopened"}"
                    )
                }
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to update issue") } }
        _state.update { it.copy(loading = false) }
    }

    fun updateIssueMetadata(issueNumber: Int, labelsInput: String, assigneesInput: String, milestoneInput: String) = viewModelScope.launch {
        val labels = labelsInput.split(',').map(String::trim).filter(String::isNotBlank).distinct()
        val assignees = assigneesInput.split(',').map(String::trim).filter(String::isNotBlank).distinct()
        if (labels.any { it.length > 50 || !it.matches(Regex("^[A-Za-z0-9][A-Za-z0-9 _./-]*$")) }) {
            _state.update { it.copy(error = "Use comma-separated GitHub label names") }
            return@launch
        }
        if (assignees.any { !it.matches(Regex("^[A-Za-z0-9-]+$")) }) {
            _state.update { it.copy(error = "Use comma-separated GitHub usernames") }
            return@launch
        }
        val milestone = milestoneInput.trim().takeIf(String::isNotBlank)?.toIntOrNull()
        if (milestoneInput.isNotBlank() && (milestone == null || milestone <= 0)) {
            _state.update { it.copy(error = "Milestone must be a positive number") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.updateIssueMetadata(owner, repo, issueNumber, labels, assignees, milestone) }
            .onSuccess { updated ->
                _state.update { current ->
                    current.copy(
                        issues = current.issues.map { if (it.id == updated.id) updated else it },
                        message = "Issue #$issueNumber metadata updated"
                    )
                }
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to update issue metadata") } }
        _state.update { it.copy(loading = false) }
    }

    fun addIssueReaction(issueNumber: Int, content: String) = viewModelScope.launch {
        val allowed = setOf("+1", "-1", "laugh", "hooray", "confused", "heart", "rocket", "eyes")
        if (content !in allowed) {
            _state.update { it.copy(error = "Unsupported reaction") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.addIssueReaction(owner, repo, issueNumber, content) }
            .onSuccess {
                _state.update { it.copy(message = "Reaction added to issue #$issueNumber") }
                load(RepoSection.Issues)
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to add reaction") } }
        _state.update { it.copy(loading = false) }
    }

    fun setRepositoryStarred(starred: Boolean) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.setRepositoryStarred(owner, repo, starred) }
            .onSuccess { ok -> _state.update { if (ok) it.copy(message = if (starred) "Repository starred" else "Repository unstarred") else it.copy(error = "GitHub rejected the star change") } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to update repository star") } }
        _state.update { it.copy(loading = false) }
    }

    private fun forkSignedIn(): Boolean {
        val signedIn = !tokenStore.guestMode() && tokenStore.read() != null
        if (!signedIn) _state.update { it.copy(forkError = "Guest mode is read-only. Sign in with GitHub to fork or sync.") }
        return signedIn
    }

    fun loadForkOwners() {
        if (_state.value.forkOwners.isNotEmpty() || _state.value.forkOwnersLoading || !forkSignedIn()) return
        _state.update { it.copy(forkOwnersLoading = true, forkError = null) }
        viewModelScope.launch {
            runCatching { repository.forkOwners() }
                .onSuccess { owners -> _state.update { it.copy(forkOwners = owners, forkOwnersLoading = false) } }
                .onFailure { e -> _state.update { it.copy(forkOwnersLoading = false, forkError = ForkOptions.friendlyError(e, "load your accounts")) } }
        }
    }

    fun createFork(organization: String?, name: String, description: String, defaultBranchOnly: Boolean) {
        if (_state.value.forkBusy || !forkSignedIn()) return
        if (!ForkOptions.isValidRepositoryName(name)) {
            _state.update { it.copy(forkError = "Use a valid repository name.") }; return
        }
        _state.update { it.copy(forkBusy = true, forkError = null, createdFork = null) }
        viewModelScope.launch {
            runCatching { repository.forkRepository(owner, repo, organization, name, description, defaultBranchOnly) }
                .onSuccess { fork -> _state.update { it.copy(forkBusy = false, createdFork = fork, message = "Fork created: ${fork.fullName}") } }
                .onFailure { e -> _state.update { it.copy(forkBusy = false, forkError = ForkOptions.friendlyError(e, "create the fork")) } }
        }
    }

    fun syncFork() {
        if (_state.value.forkBusy || !forkSignedIn()) return
        _state.update { it.copy(forkBusy = true, forkError = null) }
        viewModelScope.launch {
            runCatching { repository.syncFork(owner, repo, baseBranch) }
                .onSuccess { message -> _state.update { it.copy(forkBusy = false, message = message) } }
                .onFailure { e -> _state.update { it.copy(forkBusy = false, forkError = ForkOptions.friendlyError(e, "sync the fork")) } }
        }
    }

    /** [onResult] reports success so the dialog can stay open with its input on failure. */
    fun createRelease(
        tag: String,
        name: String,
        body: String,
        prerelease: Boolean,
        publishImmediately: Boolean,
        targetBranch: String,
        generateReleaseNotes: Boolean,
        onResult: (Boolean) -> Unit
    ) = viewModelScope.launch {
        if (tag.isBlank() || !tag.matches(Regex("^[A-Za-z0-9._/-]+$"))) {
            _state.update { it.copy(error = "Use a valid release tag") }
            onResult(false)
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching {
            repository.createRelease(
                owner, repo, tag.trim(), name.trim(), body.trim(), prerelease,
                publishImmediately, targetBranch.trim(), generateReleaseNotes
            )
        }
            .onSuccess { release ->
                _state.update {
                    it.copy(
                        releases = listOf(release) + it.releases.filterNot { existing -> existing.id == release.id },
                        message = if (release.draft) "Draft release ${release.tagName} created" else "Release ${release.tagName} published"
                    )
                }
                onResult(true)
            }
            .onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Unable to create release") }
                onResult(false)
            }
        _state.update { it.copy(loading = false) }
    }

    /** Publishes an existing draft, keeping its name, notes and prerelease flag. */
    fun publishRelease(release: Release, onResult: (Boolean) -> Unit) = viewModelScope.launch {
        if (!release.draft) {
            onResult(true)
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching {
            repository.updateRelease(
                owner, repo, release.id,
                release.name.orEmpty(), release.body.orEmpty(),
                draft = false, prerelease = release.prerelease
            )
        }
            .onSuccess { updated ->
                _state.update { current ->
                    current.copy(
                        releases = current.releases.map { if (it.id == updated.id) updated else it },
                        message = "Release ${updated.tagName} published"
                    )
                }
                onResult(true)
            }
            .onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Unable to publish release") }
                onResult(false)
            }
        _state.update { it.copy(loading = false) }
    }

    fun generateReleaseNotes(tag: String, onResult: (String, String) -> Unit) = viewModelScope.launch {
        if (tag.isBlank()) {
            _state.update { it.copy(error = "Enter a tag first to generate release notes") }
            return@launch
        }
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.generateReleaseNotes(owner, repo, tag.trim()) }
            .onSuccess { (name, body) ->
                onResult(name, body)
                _state.update { it.copy(message = "Release notes generated") }
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to generate release notes. The tag must already exist on GitHub.") } }
        _state.update { it.copy(loading = false) }
    }

    fun deleteRelease(releaseId: Long) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.deleteRelease(owner, repo, releaseId) }
            .onSuccess { deleted ->
                _state.update { if (deleted) it.copy(releases = it.releases.filterNot { release -> release.id == releaseId }, message = "Release deleted") else it.copy(error = "GitHub rejected the release deletion") }
            }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to delete release") } }
        _state.update { it.copy(loading = false) }
    }

    fun updateRelease(
        releaseId: Long, name: String, body: String, draft: Boolean, prerelease: Boolean,
        onResult: (Boolean) -> Unit = {}
    ) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.updateRelease(owner, repo, releaseId, name.trim(), body.trim(), draft, prerelease) }
            .onSuccess { updated ->
                _state.update { current -> current.copy(releases = current.releases.map { if (it.id == updated.id) updated else it }, message = "Release ${updated.tagName} updated") }
                onResult(true)
            }
            .onFailure { error ->
                _state.update { it.copy(error = error.message ?: "Unable to update release") }
                onResult(false)
            }
        _state.update { it.copy(loading = false) }
    }

    private fun applyCollaborators(snapshot: CollaboratorsSnapshot) {
        _state.update {
            it.copy(
                collaborators = snapshot.collaborators,
                collaboratorInvitations = snapshot.invitations,
                collaboratorInvitationsError = snapshot.invitationsError,
                viewerIsAdmin = snapshot.viewerIsAdmin,
                repositoryOwnerType = snapshot.ownerType
            )
        }
    }

    /** Reload after a change so the list shows what GitHub actually stored. */
    private suspend fun refreshCollaborators() {
        runCatching { repository.collaborators(owner, repo) }
            .onSuccess { applyCollaborators(it) }
    }

    /**
     * Invite/add a collaborator, or change an existing one's permission.
     * Explicit user action only. The message says honestly whether GitHub
     * sent an invitation or added/updated them immediately.
     */
    fun addOrUpdateCollaborator(
        username: String,
        permission: CollaboratorPermission,
        onResult: (Boolean) -> Unit = {}
    ) = viewModelScope.launch {
        if (!requireSignedIn()) {
            onResult(false)
            return@launch
        }
        val login = username.trim()
        if (!CollaboratorPolicy.isValidUsername(login)) {
            _state.update { it.copy(error = "Enter a valid GitHub username.") }
            onResult(false)
            return@launch
        }
        if (_state.value.collaboratorsBusy) {
            onResult(false)
            return@launch
        }
        _state.update { it.copy(collaboratorsBusy = true, error = null, message = null) }
        try {
            val outcome = repository.addOrUpdateCollaborator(owner, repo, login, permission)
            refreshCollaborators()
            _state.update {
                it.copy(
                    message = when (outcome) {
                        CollaboratorAddOutcome.InvitationSent ->
                            "Invitation sent to @$login with ${permission.label} access. " +
                                "They become a collaborator after accepting it."
                        CollaboratorAddOutcome.AddedOrUpdated ->
                            "@$login now has ${permission.label} access to this repository."
                    }
                )
            }
            onResult(true)
        } catch (error: Throwable) {
            _state.update {
                it.copy(error = error.message ?: "GitHub could not add @$login. Nothing was changed.")
            }
            onResult(false)
        }
        _state.update { it.copy(collaboratorsBusy = false) }
    }

    /** Remove a collaborator; the UI asks for confirmation first. */
    fun removeCollaborator(username: String) = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        if (_state.value.collaboratorsBusy) return@launch
        _state.update { it.copy(collaboratorsBusy = true, error = null, message = null) }
        try {
            repository.removeCollaborator(owner, repo, username)
            refreshCollaborators()
            _state.update { it.copy(message = "@${username.trim()} was removed as a collaborator.") }
        } catch (error: Throwable) {
            _state.update {
                it.copy(error = error.message ?: "GitHub could not remove @${username.trim()}. Nothing was changed.")
            }
        }
        _state.update { it.copy(collaboratorsBusy = false) }
    }

    /** Cancel a pending invitation; the UI asks for confirmation first. */
    fun cancelCollaboratorInvitation(invitation: RepositoryInvitation) = viewModelScope.launch {
        if (!requireSignedIn()) return@launch
        if (_state.value.collaboratorsBusy) return@launch
        _state.update { it.copy(collaboratorsBusy = true, error = null, message = null) }
        try {
            repository.cancelRepositoryInvitation(owner, repo, invitation.id)
            refreshCollaborators()
            val login = invitation.invitee?.login?.takeIf(String::isNotBlank)
            _state.update {
                it.copy(
                    message = if (login != null) {
                        "Invitation to @$login was cancelled."
                    } else {
                        "Invitation was cancelled."
                    }
                )
            }
        } catch (error: Throwable) {
            _state.update {
                it.copy(error = error.message ?: "GitHub could not cancel that invitation. Nothing was changed.")
            }
        }
        _state.update { it.copy(collaboratorsBusy = false) }
    }

    fun loadPullReviews(pullNumber: Int) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, pullReviews = emptyList()) }
        runCatching { repository.pullReviews(owner, repo, pullNumber) }
            .onSuccess { reviews -> _state.update { it.copy(pullReviews = reviews) } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to load pull request reviews") } }
        _state.update { it.copy(loading = false) }
    }

    fun submitPullReview(pullNumber: Int, event: String, body: String) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null, message = null) }
        runCatching { repository.submitPullReview(owner, repo, pullNumber, event, body.trim()) }
            .onSuccess { review -> _state.update { it.copy(pullReviews = it.pullReviews + review, message = "Review submitted") } }
            .onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to submit review") } }
        _state.update { it.copy(loading = false) }
    }

    /** Explicit user action only; enabling is cost-bearing and confirmed in UI. */
    fun setWeeklyAiScan(enabled: Boolean) {
        if (_state.value.aiScanBusy) return
        _state.update { it.copy(aiScanBusy = true) }
        viewModelScope.launch {
            val result = runCatching { repository.setWeeklyAiScan(owner, repo, enabled) }
                .getOrElse { AiScanState.Unavailable(it.message ?: "Could not update weekly AI Scan.") }
            _state.update {
                it.copy(
                    aiScan = result,
                    aiScanBusy = false,
                    message = when (result) {
                        is AiScanState.Available ->
                            if (enabled) "Weekly AI Scan enabled. First scan runs within 7 days, then weekly."
                            else "Weekly AI Scan disabled."
                        is AiScanState.Unavailable -> null
                    },
                    error = (result as? AiScanState.Unavailable)?.reason
                )
            }
        }
    }

    /** Explicit user action only; confirmed in UI before calling. */
    fun updateCopilotCodeReview(request: CopilotCodeReviewUpdateRequest) {
        if (_state.value.copilotReviewBusy) return
        _state.update { it.copy(copilotReviewBusy = true) }
        viewModelScope.launch {
            val result = runCatching { repository.updateCopilotCodeReviewSettings(owner, repo, request) }
                .getOrElse {
                    CopilotCodeReviewState.Unavailable(
                        it.message ?: "Could not update Copilot code review settings."
                    )
                }
            _state.update {
                it.copy(
                    copilotReview = result,
                    copilotReviewBusy = false,
                    message = when (result) {
                        is CopilotCodeReviewState.Available -> "Copilot code review settings saved."
                        is CopilotCodeReviewState.Unavailable -> null
                    },
                    error = (result as? CopilotCodeReviewState.Unavailable)?.reason
                )
            }
        }
    }

    private fun load(section: RepoSection) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null) }
        runCatching {
            when (section) {
                RepoSection.Overview -> Unit
                RepoSection.Code -> _state.update {
                    it.copy(
                        contents = repository.contents(owner, repo, it.currentPath, baseBranch),
                        branches = runCatching { repository.branches(owner, repo) }.getOrDefault(it.branches),
                        currentBranch = baseBranch
                    )
                }
                RepoSection.Issues -> _state.update { it.copy(issues = repository.issues(owner, repo)) }
                RepoSection.Pulls -> {
                    val pulls = repository.pulls(owner, repo)
                    // Isolated: Copilot settings unavailability (plan or
                    // Administration permission) must not hide pull requests.
                    val copilotReview = runCatching { repository.copilotCodeReviewSettings(owner, repo) }
                        .getOrElse {
                            CopilotCodeReviewState.Unavailable(
                                it.message ?: "Copilot code review settings unavailable."
                            )
                        }
                    _state.update { it.copy(pulls = pulls, copilotReview = copilotReview) }
                }
                RepoSection.Actions -> {
                    val runs = repository.runs(owner, repo)
                    val latest = runs.firstOrNull()
                    _state.update {
                        it.copy(
                            workflows = repository.workflows(owner, repo),
                            runs = runs,
                            jobs = latest?.let { run -> repository.workflowJobs(owner, repo, run.id) }.orEmpty(),
                            artifacts = latest?.let { run -> repository.workflowArtifacts(owner, repo, run.id) }.orEmpty()
                        )
                    }
                }
                RepoSection.Releases -> _state.update {
                    it.copy(
                        releases = repository.releases(owner, repo),
                        // Branch names feed the new-release target picker; a
                        // failure only leaves the default branch selectable.
                        branches = runCatching { repository.branches(owner, repo) }.getOrDefault(it.branches)
                    )
                }
                RepoSection.Collaborators -> applyCollaborators(repository.collaborators(owner, repo))
                RepoSection.Insights -> _state.update {
                    it.copy(insights = repository.repositoryInsights(owner, repo))
                }
                RepoSection.Security -> {
                    val advisories = repository.securityAdvisories(owner, repo)
                    val policy = repository.securityPolicy(owner, repo)
                    // Isolated: AI Scan unavailability must not hide advisories/policy.
                    val aiScan = runCatching { repository.aiScanEnablement(owner, repo) }
                        .getOrElse { AiScanState.Unavailable(it.message ?: "AI Scan status unavailable.") }
                    _state.update {
                        it.copy(securityAdvisories = advisories, securityPolicy = policy, aiScan = aiScan)
                    }
                }
            }
        }.onFailure { error -> _state.update { it.copy(error = error.message ?: "Unable to load this section") } }
        _state.update { it.copy(loading = false) }
    }

    private fun isSafeFilePath(path: String): Boolean =
        path.matches(Regex("^[A-Za-z0-9._/-]+$")) &&
            !path.startsWith('/') &&
            !path.endsWith('/') &&
            !path.contains("..") &&
            !path.contains("//")

    private companion object {
        const val MAX_EDITABLE_FILE_BYTES = 1_000_000L
    }
}
