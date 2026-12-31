package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.CheckRun
import com.sayanthrock.githubrock.core.model.IssueComment
import com.sayanthrock.githubrock.core.model.PullRequestDetail
import com.sayanthrock.githubrock.core.model.PullRequestFile
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.model.PullCommit
import com.sayanthrock.githubrock.core.model.PullRequestSummary
import com.sayanthrock.githubrock.core.model.WorkflowRun
import com.sayanthrock.githubrock.core.util.MarkdownBlockKind
import com.sayanthrock.githubrock.core.util.MarkdownRenderer
import com.sayanthrock.githubrock.core.util.SourceFileDecoder
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.data.settings.CommentDraftKey
import kotlinx.coroutines.flow.first
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.ContentTranslateText
import com.sayanthrock.githubrock.ui.components.GlassCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PullFilePreview(
    val path: String,
    val sha: String,
    val text: String?,
    val downloadUrl: String?,
    val isImage: Boolean
)

data class PullWorkspaceState(
    val detail: PullRequestDetail? = null,
    val files: List<PullRequestFile> = emptyList(),
    val checks: List<CheckRun> = emptyList(),
    val commits: List<PullCommit> = emptyList(),
    val builds: List<WorkflowRun> = emptyList(),
    val preview: PullFilePreview? = null,
    val comments: List<IssueComment> = emptyList(),
    val commentDraft: String = "",
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class PullWorkspaceViewModel @Inject constructor(
    private val repository: GitHubRepository,
    private val preferences: AppPreferences,
    private val tokenStore: TokenStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repo: String = checkNotNull(savedStateHandle["repo"])
    private val _state = MutableStateFlow(PullWorkspaceState())
    val state = _state.asStateFlow()

    fun load(number: Int) {
        // Restore an unsent draft kept on this phone, even after the app was closed.
        CommentDraftKey.pull(owner, repo, number)?.let { draftKey ->
            viewModelScope.launch {
                val saved = runCatching { preferences.commentDraft(draftKey).first() }.getOrDefault("")
                _state.update { current ->
                    if ((current.detail == null || current.detail.number == number) && current.commentDraft.isBlank()) {
                        current.copy(commentDraft = saved)
                    } else current
                }
            }
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null, commentDraft = "") }
            runCatching {
                val detail = repository.pullDetail(owner, repo, number)
                val files = runCatching { repository.pullFiles(owner, repo, number) }.getOrDefault(emptyList())
                val checks = runCatching { repository.checkRuns(owner, repo, detail.head.sha) }.getOrDefault(emptyList())
                val comments = runCatching { repository.issueComments(owner, repo, number) }.getOrDefault(emptyList())
                val commits = runCatching { repository.pullCommits(owner, repo, number) }.getOrDefault(emptyList())
                val builds = runCatching { repository.runsForHead(owner, repo, detail.head.sha) }.getOrDefault(emptyList())
                PullWorkspaceState(detail = detail, files = files, checks = checks, commits = commits, builds = builds, comments = comments, commentDraft = _state.value.commentDraft)
            }.onSuccess { loaded -> _state.update { loaded } }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = friendlyError(error)) }
                }
        }
    }

    fun onCommentDraftChange(number: Int, text: String) {
        _state.update { it.copy(commentDraft = text) }
        val draftKey = CommentDraftKey.pull(owner, repo, number) ?: return
        viewModelScope.launch { runCatching { preferences.setCommentDraft(draftKey, text) } }
    }

    fun addComment(number: Int, body: String) = action("Comment posted") {
        requireSignedIn()
        repository.addIssueComment(owner, repo, number, body)
        // Only a posted comment clears its draft; a failure keeps the text.
        CommentDraftKey.pull(owner, repo, number)?.let { preferences.clearCommentDraft(it) }
        _state.update { it.copy(comments = repository.issueComments(owner, repo, number), commentDraft = "") }
    }

    fun addReaction(number: Int, content: String) = action("Reaction added") {
        requireSignedIn()
        repository.addIssueReaction(owner, repo, number, content)
    }

    fun addCommentReaction(number: Int, commentId: Long, content: String) = action("Reaction added") {
        requireSignedIn()
        repository.addIssueCommentReaction(owner, repo, commentId, content)
        _state.update { it.copy(comments = repository.issueComments(owner, repo, number)) }
    }

    fun openFile(number: Int, file: PullRequestFile) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null) }
            runCatching {
                val detail = _state.value.detail ?: repository.pullDetail(owner, repo, number)
                check(file.status != "removed") { "This file was removed in the pull request, so there is no current version to view." }
                val headOwner = detail.head.repo?.owner?.login ?: owner
                val headRepo = detail.head.repo?.name ?: repo
                val entry = repository.file(headOwner, headRepo, file.filename, detail.head.sha)
                val image = file.filename.substringAfterLast('.', "").lowercase() in
                    setOf("png", "jpg", "jpeg", "gif", "webp", "bmp")
                PullFilePreview(
                    path = file.filename,
                    sha = entry.sha,
                    text = if (image) null else runCatching { SourceFileDecoder.decode(entry) }.getOrNull(),
                    downloadUrl = entry.downloadUrl ?: file.rawUrl.takeIf(String::isNotBlank),
                    isImage = image
                )
            }.onSuccess { preview -> _state.update { it.copy(loading = false, preview = preview) } }
                .onFailure { error -> _state.update { it.copy(loading = false, error = friendlyError(error)) } }
        }
    }

    fun closeFile() = _state.update { it.copy(preview = null) }

    fun editFile(number: Int, content: String, commitMessage: String) = action("File updated on the pull request branch") {
        requireSignedIn()
        val detail = checkNotNull(_state.value.detail) { "Pull request details are not loaded yet" }
        val preview = checkNotNull(_state.value.preview) { "Open the file first" }
        check(detail.head.repo?.fullName == "$owner/$repo") {
            "This pull request comes from a fork. Editing its files needs write access to the fork, so it cannot be done from here."
        }
        repository.updateFileOnBranch(owner, repo, preview.path, content, preview.sha, detail.head.ref, commitMessage)
        load(number)
    }

    fun deleteFile(number: Int, file: PullRequestFile, commitMessage: String) = action("File deleted on the pull request branch") {
        requireSignedIn()
        val detail = checkNotNull(_state.value.detail) { "Pull request details are not loaded yet" }
        check(detail.head.repo?.fullName == "$owner/$repo") {
            "This pull request comes from a fork. Deleting its files needs write access to the fork, so it cannot be done from here."
        }
        val entry = repository.file(owner, repo, file.filename, detail.head.sha)
        repository.deleteFileOnBranch(owner, repo, file.filename, entry.sha, detail.head.ref, commitMessage)
        _state.update { it.copy(preview = null) }
        load(number)
    }

    fun merge(number: Int, method: String, onMerged: () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null) }
            runCatching {
                requireSignedIn()
                repository.mergePullRequest(owner, repo, number, method)
            }.onSuccess {
                _state.update { it.copy(loading = false, message = "Pull request merged") }
                onMerged()
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = friendlyError(error)) }
            }
        }
    }

    fun setDraft(number: Int, draft: Boolean, onDone: () -> Unit = {}) =
        action(if (draft) "Converted to draft" else "Marked ready for review") {
            requireSignedIn()
            val updated = repository.setPullRequestDraft(owner, repo, number, draft)
            _state.update { it.copy(detail = updated) }
            onDone()
        }

    fun setAutoMerge(number: Int, enabled: Boolean, method: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null) }
            runCatching {
                requireSignedIn()
                repository.setPullRequestAutoMerge(owner, repo, number, enabled, method)
            }.onSuccess { updated ->
                _state.update {
                    it.copy(
                        loading = false,
                        detail = updated,
                        message = when {
                            updated.merged -> "Auto-merge merged this pull request"
                            enabled -> "Auto-merge is on. GitHub merges when every requirement passes."
                            else -> "Auto-merge is off"
                        }
                    )
                }
                onDone()
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = friendlyError(error)) }
            }
        }
    }

    private fun action(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null) }
            runCatching { block() }
                .onSuccess { _state.update { it.copy(loading = false, message = successMessage) } }
                .onFailure { error -> _state.update { it.copy(loading = false, error = friendlyError(error)) } }
        }
    }

    private fun requireSignedIn() {
        check(!tokenStore.guestMode() && tokenStore.read() != null) {
            "Guest mode is read-only. Sign in with GitHub to comment, review, merge, change draft or auto-merge, edit, or delete files."
        }
    }
}

/**
 * Native pull-request workspace for the Android parity program.
 * Keeps review work inside GitHub Rock instead of handing normal PR browsing
 * to the GitHub website.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PullRequestsParityScreen(
    onBack: () -> Unit,
    initialPullNumber: Int? = null,
    viewModel: RepositoryDetailViewModel = hiltViewModel(),
    workspaceViewModel: PullWorkspaceViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val workspace by workspaceViewModel.state.collectAsStateWithLifecycle()
    var selectedPull by remember { mutableStateOf<PullRequestSummary?>(null) }
    var reviewDraft by remember { mutableStateOf("") }
    var reviewAction by remember { mutableStateOf("COMMENT") }
    var mergeMethod by remember { mutableStateOf("merge") }
    var showMergeConfirmation by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableStateOf("Overview") }
    var fileDialogMode by remember { mutableStateOf("view") }
    var editDraft by remember { mutableStateOf("") }
    var fileCommitMessage by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<PullRequestFile?>(null) }
    val uriHandler = LocalUriHandler.current
    // Load the pull list too: without select() this screen never fetched
    // it, so a notification could land on an empty list.
    LaunchedEffect(Unit) { viewModel.select(RepoSection.Pulls) }
    LaunchedEffect(initialPullNumber, state.pulls) {
        val number = initialPullNumber ?: return@LaunchedEffect
        if (selectedPull?.number == number) return@LaunchedEffect
        val pull = state.pulls.firstOrNull { it.number == number } ?: return@LaunchedEffect
        selectedPull = pull
        selectedTab = "Overview"
        viewModel.loadPullReviews(pull.number)
        workspaceViewModel.load(pull.number)
    }
    // Closed/merged pull not in the open list: load its detail directly.
    LaunchedEffect(initialPullNumber, state.loading) {
        val number = initialPullNumber ?: return@LaunchedEffect
        if (state.loading || selectedPull != null) return@LaunchedEffect
        if (state.pulls.any { it.number == number }) return@LaunchedEffect
        workspaceViewModel.load(number)
    }
    LaunchedEffect(workspace.detail) {
        val detail = workspace.detail ?: return@LaunchedEffect
        if (initialPullNumber == detail.number && selectedPull == null) {
            selectedPull = PullRequestSummary(
                id = detail.id, nodeId = detail.nodeId, number = detail.number,
                title = detail.title, state = detail.state, draft = detail.draft,
                user = detail.user, merged = detail.merged, updatedAt = detail.updatedAt,
                autoMerge = detail.autoMerge
            )
            selectedTab = "Overview"
            viewModel.loadPullReviews(detail.number)
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(tr("Pull Requests"), style = MaterialTheme.typography.headlineSmall)
            TextButton(onClick = onBack) { Text(tr("Back")) }
        }

        if (state.loading || workspace.loading) AppLoadingIndicator(Modifier.fillMaxWidth(), compact = true)
        (workspace.error ?: state.error)?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 16.dp))
        }
        (workspace.message ?: state.message)?.let {
            Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp))
        }

        if (!state.loading && state.pulls.isEmpty()) {
            Text(
                tr("No pull requests found."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }

        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 24.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(state.pulls, key = { it.id }) { pull ->
                GlassCard {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("#${pull.number} ${pull.title}", style = MaterialTheme.typography.titleMedium)
                        Text(
                            buildString {
                                append(if (pull.merged == true) "Merged" else pull.state.replaceFirstChar { it.uppercase() })
                                append(" • ")
                                if (pull.draft) append("Draft • ")
                                if (pull.autoMerge != null) append("Auto-merge on • ")
                                append(pull.user.login)
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                selectedPull = pull
                                reviewDraft = ""
                                reviewAction = "COMMENT"
                                viewModel.loadPullReviews(pull.number)
                                selectedTab = "Overview"
                                workspaceViewModel.load(pull.number)
                            }) { Text(tr("Review")) }
                            if (pull.state == "open" && pull.draft != true) {
                                OutlinedButton(onClick = {
                                    selectedPull = pull
                                    mergeMethod = "merge"
                                    showMergeConfirmation = true
                                }) { Text(tr("Merge")) }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedPull?.let { pull ->
        if (!showMergeConfirmation) {
            ModalBottomSheet(onDismissRequest = { selectedPull = null }) {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 760.dp)
                        .verticalScroll(rememberScrollState()).padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("#${pull.number} ${pull.title}", style = MaterialTheme.typography.titleLarge)
                    workspace.detail?.takeIf { it.number == pull.number }?.let { detail ->
                        Text(
                            "${detail.state.replaceFirstChar { it.uppercase() }} • ${detail.head.ref} → ${detail.base.ref} • " +
                                "${detail.changedFiles} files • +${detail.additions} −${detail.deletions}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Mergeable: ${detail.mergeableState ?: if (detail.mergeable == true) "yes" else "checking"} • " +
                                "Updated ${formatIst(detail.updatedAt)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Overview", "Description", "Commits", "Checks", "Files changed", "Builds").forEach { tab ->
                                FilterChip(selected = selectedTab == tab, onClick = { selectedTab = tab }, label = { Text(tr(tab)) })
                            }
                        }
                        if (selectedTab == "Overview") {
                            GlassCard {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(tr("Overview"), fontWeight = FontWeight.Bold)
                                    Text("${detail.user.login} wants to merge ${detail.commitCount} commits into ${detail.base.ref} from ${detail.head.ref}.")
                                    Text("${detail.changedFiles} files changed • +${detail.additions} −${detail.deletions} • ${workspace.checks.size} checks • ${workspace.builds.size} builds")
                                    if (detail.htmlUrl.isNotBlank()) TextButton(onClick = { uriHandler.openUri(detail.htmlUrl) }) { Text(tr("Open on GitHub")) }
                                    if (detail.state == "open") {
                                        Text(
                                            buildString {
                                                append(if (detail.draft) "Draft" else "Ready for review")
                                                append(" • Auto-merge ")
                                                val autoMerge = detail.autoMerge
                                                if (autoMerge == null) append("off")
                                                else append("on (${autoMerge.mergeMethod.lowercase()})")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    workspaceViewModel.setDraft(pull.number, !detail.draft) {
                                                        viewModel.select(RepoSection.Pulls)
                                                    }
                                                },
                                                enabled = !workspace.loading
                                            ) {
                                                Text(tr(if (detail.draft) "Ready for review" else "Convert to draft"))
                                            }
                                            if (detail.autoMerge != null) {
                                                OutlinedButton(
                                                    onClick = {
                                                        workspaceViewModel.setAutoMerge(pull.number, false, mergeMethod) {
                                                            viewModel.select(RepoSection.Pulls)
                                                        }
                                                    },
                                                    enabled = !workspace.loading
                                                ) { Text(tr("Turn off auto-merge")) }
                                            } else {
                                                OutlinedButton(
                                                    onClick = {
                                                        workspaceViewModel.setAutoMerge(pull.number, true, mergeMethod) {
                                                            viewModel.select(RepoSection.Pulls)
                                                        }
                                                    },
                                                    enabled = !workspace.loading && !detail.draft
                                                ) { Text(tr("Turn on auto-merge")) }
                                            }
                                        }
                                        if (detail.autoMerge == null && !detail.draft) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                FilterChip(selected = mergeMethod == "merge", onClick = { mergeMethod = "merge" }, label = { Text(tr("Merge")) })
                                                FilterChip(selected = mergeMethod == "squash", onClick = { mergeMethod = "squash" }, label = { Text(tr("Squash")) })
                                                FilterChip(selected = mergeMethod == "rebase", onClick = { mergeMethod = "rebase" }, label = { Text(tr("Rebase")) })
                                            }
                                        }
                                        Text(
                                            tr(
                                                if (detail.draft) {
                                                    "Draft pull requests cannot use auto-merge. Mark it ready for review first."
                                                } else {
                                                    "Auto-merge needs Allow auto-merge turned on in the repository settings and write access. If GitHub refuses, the real reason is shown here."
                                                }
                                            ),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                        if (selectedTab == "Description") {
                            val body = detail.body?.takeIf(String::isNotBlank)
                            if (body == null) Text(tr("No description provided."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            else {
                                // Keep the rendered Markdown (formatting and
                                // images); translate adds its action and the
                                // translated text below without repeating
                                // the original as plain text.
                                MarkdownPreview(body)
                                ContentTranslateText(body, showOriginal = false)
                            }
                        }
                        if (selectedTab == "Commits") {
                            Text("Commits (${workspace.commits.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (workspace.commits.isEmpty()) Text(tr("No commits reported."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            workspace.commits.forEach { commit ->
                                GlassCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(commit.commit.message.lineSequence().firstOrNull().orEmpty(), fontWeight = FontWeight.SemiBold)
                                        Text("${commit.sha.take(7)} • ${commit.author?.login ?: commit.commit.author.name} • ${commit.commit.author.date?.let { formatIst(it) } ?: ""}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (commit.htmlUrl.isNotBlank()) TextButton(onClick = { uriHandler.openUri(commit.htmlUrl) }) { Text(tr("View commit")) }
                                    }
                                }
                            }
                        }
                        if (selectedTab == "Builds") {
                            Text("Builds (${workspace.builds.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (workspace.builds.isEmpty()) Text(tr("No builds reported for the head commit."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            workspace.builds.forEach { run ->
                                GlassCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(run.name ?: run.displayTitle, fontWeight = FontWeight.SemiBold)
                                        Text("${run.conclusion ?: run.status} • ${run.headBranch ?: ""} • ${formatIst(run.createdAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        if (run.htmlUrl.isNotBlank()) TextButton(onClick = { uriHandler.openUri(run.htmlUrl) }) { Text(tr("Open build")) }
                                    }
                                }
                            }
                        }
                    }
                    if (selectedTab == "Checks") {
                    Text("Checks (${workspace.checks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (workspace.checks.isEmpty()) {
                        Text(tr("No check runs reported for the head commit."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    workspace.checks.forEach { check ->
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("• ${check.name}: ${check.conclusion ?: check.status}", style = MaterialTheme.typography.bodySmall)
                            if (check.htmlUrl.isNotBlank()) TextButton(onClick = { uriHandler.openUri(check.htmlUrl) }) { Text(tr("Open")) }
                        }
                    }
                    }
                    if (selectedTab == "Files changed") {
                    Text("Files changed (${workspace.files.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (workspace.files.isEmpty()) {
                        Text(tr("No changed files reported."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    workspace.files.forEach { file ->
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(file.filename, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${file.status} • +${file.additions} −${file.deletions}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                file.patch?.takeIf(String::isNotBlank)?.let { patch ->
                                    Text(
                                        patch.lineSequence().take(40).joinToString("\n"),
                                        style = MaterialTheme.typography.bodySmall,
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    )
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = { fileDialogMode = "view"; workspaceViewModel.openFile(pull.number, file) }) { Text(tr("View file")) }
                                    TextButton(onClick = { fileDialogMode = "preview"; workspaceViewModel.openFile(pull.number, file) }) { Text(tr("Preview")) }
                                    TextButton(onClick = { fileDialogMode = "edit"; fileCommitMessage = "Update ${file.filename}"; workspaceViewModel.openFile(pull.number, file) }) { Text(tr("Edit file")) }
                                    TextButton(onClick = { deleteTarget = file; fileCommitMessage = "Delete ${file.filename}" }) { Text(tr("Delete file")) }
                                }
                            }
                        }
                    }
                    }
                    if (selectedTab == "Overview") {
                    Text(tr("Conversation"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("+1" to "👍", "-1" to "👎", "laugh" to "😄", "hooray" to "🎉", "confused" to "😕", "heart" to "❤️", "rocket" to "🚀", "eyes" to "👀")
                            .forEach { (content, label) ->
                                AssistChip(onClick = { workspaceViewModel.addReaction(pull.number, content) }, label = { Text(label) })
                            }
                    }
                    workspace.comments.forEach { comment ->
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(comment.user.login, fontWeight = FontWeight.SemiBold)
                                Text(formatIst(comment.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(comment.body)
                                if (comment.body.isNotBlank()) {
                                    ContentTranslateText(comment.body, showOriginal = false)
                                }
                                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("+1" to "👍", "heart" to "❤️", "rocket" to "🚀", "eyes" to "👀").forEach { (content, label) ->
                                        AssistChip(
                                            onClick = { workspaceViewModel.addCommentReaction(pull.number, comment.id, content) },
                                            label = { Text(label) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = workspace.commentDraft,
                        onValueChange = { workspaceViewModel.onCommentDraftChange(pull.number, it) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        label = { Text(tr("Reply / comment")) }
                    )
                    if (workspace.commentDraft.isNotBlank()) {
                        Text(tr("Draft saved on this phone until you post it"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    OutlinedButton(
                        onClick = { workspaceViewModel.addComment(pull.number, workspace.commentDraft) },
                        enabled = !workspace.loading && workspace.commentDraft.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Comment")) }
                    Text(tr("Reviews"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (state.pullReviews.isEmpty() && !state.loading) {
                        Text(tr("No submitted reviews yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    state.pullReviews.forEach { review ->
                        GlassCard {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("${review.user.login} • ${review.state}")
                                review.body?.takeIf(String::isNotBlank)?.let { body ->
                                    Text(body)
                                    ContentTranslateText(body, showOriginal = false)
                                }
                            }
                        }
                    }
                    Text(tr("Submit review"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = reviewAction == "COMMENT", onClick = { reviewAction = "COMMENT" }, label = { Text(tr("Comment")) })
                        FilterChip(selected = reviewAction == "APPROVE", onClick = { reviewAction = "APPROVE" }, label = { Text(tr("Approve")) })
                        FilterChip(selected = reviewAction == "REQUEST_CHANGES", onClick = { reviewAction = "REQUEST_CHANGES" }, label = { Text(tr("Changes")) })
                    }
                    OutlinedTextField(
                        value = reviewDraft,
                        onValueChange = { reviewDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        label = { Text(tr("Review comment")) }
                    )
                    Button(
                        onClick = {
                            viewModel.submitPullReview(pull.number, reviewAction, reviewDraft)
                            reviewDraft = ""
                        },
                        enabled = !state.loading && (reviewAction == "APPROVE" || reviewDraft.isNotBlank()),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Submit review")) }
                    }
                }
            }
        }
    }

    LaunchedEffect(workspace.preview?.path, workspace.preview?.sha) {
        workspace.preview?.text?.let { editDraft = it }
    }
    workspace.preview?.let { preview ->
        AlertDialog(
            onDismissRequest = { workspaceViewModel.closeFile() },
            title = { Text(preview.path) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = fileDialogMode == "view", onClick = { fileDialogMode = "view" }, label = { Text(tr("View file")) })
                        FilterChip(selected = fileDialogMode == "preview", onClick = { fileDialogMode = "preview" }, label = { Text(tr("Preview")) })
                        FilterChip(selected = fileDialogMode == "edit", onClick = { fileDialogMode = "edit"; editDraft = preview.text.orEmpty(); if (fileCommitMessage.isBlank()) fileCommitMessage = "Update ${preview.path}" }, label = { Text(tr("Edit file")) })
                    }
                    when {
                        preview.isImage && preview.downloadUrl != null -> AsyncImage(
                            model = preview.downloadUrl,
                            contentDescription = preview.path,
                            modifier = Modifier.fillMaxWidth().height(320.dp),
                            contentScale = ContentScale.Fit
                        )
                        preview.text == null -> Text(tr("This file cannot be shown as text. Use Open on GitHub for the original file."))
                        fileDialogMode == "preview" && (preview.path.endsWith(".md", true) || preview.path.endsWith(".markdown", true)) ->
                            MarkdownPreview(preview.text)
                        fileDialogMode == "edit" -> {
                            OutlinedTextField(value = editDraft, onValueChange = { editDraft = it }, modifier = Modifier.fillMaxWidth().heightIn(min = 220.dp), label = { Text(tr("File contents")) })
                            OutlinedTextField(value = fileCommitMessage, onValueChange = { fileCommitMessage = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Commit message")) })
                            Text(tr("Saving commits directly to the pull request branch. GitHub permissions and branch protection still apply."), style = MaterialTheme.typography.bodySmall)
                        }
                        else -> Text(preview.text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.horizontalScroll(rememberScrollState()))
                    }
                }
            },
            confirmButton = {
                if (fileDialogMode == "edit" && preview.text != null) {
                    TextButton(
                        onClick = { selectedPull?.let { workspaceViewModel.editFile(it.number, editDraft, fileCommitMessage) }; workspaceViewModel.closeFile() },
                        enabled = !workspace.loading && fileCommitMessage.isNotBlank()
                    ) { Text(tr("Commit changes")) }
                } else {
                    TextButton(onClick = { workspaceViewModel.closeFile() }) { Text(tr("Close")) }
                }
            },
            dismissButton = { TextButton(onClick = { workspaceViewModel.closeFile() }) { Text(tr("Cancel")) } }
        )
    }

    deleteTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(tr("Delete file?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("${file.filename} will be deleted from the pull request branch in a new commit. This cannot be undone from the app.")
                    OutlinedTextField(value = fileCommitMessage, onValueChange = { fileCommitMessage = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text(tr("Commit message")) })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { selectedPull?.let { workspaceViewModel.deleteFile(it.number, file, fileCommitMessage) }; deleteTarget = null },
                    enabled = !workspace.loading && fileCommitMessage.isNotBlank()
                ) { Text(tr("Delete file")) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text(tr("Cancel")) } }
        )
    }

    if (showMergeConfirmation) {
        AlertDialog(
            onDismissRequest = { showMergeConfirmation = false },
            title = { Text(tr("Merge pull request?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(tr("Choose a merge method. GitHub will enforce repository permissions, required checks, reviews, and branch protection."))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = mergeMethod == "merge", onClick = { mergeMethod = "merge" }, label = { Text(tr("Merge")) })
                        FilterChip(selected = mergeMethod == "squash", onClick = { mergeMethod = "squash" }, label = { Text(tr("Squash")) })
                        FilterChip(selected = mergeMethod == "rebase", onClick = { mergeMethod = "rebase" }, label = { Text(tr("Rebase")) })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val pull = selectedPull
                    showMergeConfirmation = false
                    selectedPull = null
                    if (pull != null) {
                        workspaceViewModel.merge(pull.number, mergeMethod) {
                            viewModel.select(RepoSection.Pulls)
                        }
                    }
                }) { Text(tr("Merge")) }
            },
            dismissButton = { TextButton(onClick = { showMergeConfirmation = false }) { Text(tr("Cancel")) } }
        )
    }
}


@Composable
private fun MarkdownPreview(markdown: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        MarkdownRenderer.render(markdown).forEach { block ->
            when (block.kind) {
                MarkdownBlockKind.Heading -> Text(block.text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                MarkdownBlockKind.Bullet, MarkdownBlockKind.Task -> Text("• ${block.text}")
                MarkdownBlockKind.Quote, MarkdownBlockKind.Alert -> Text(block.text, color = MaterialTheme.colorScheme.onSurfaceVariant)
                MarkdownBlockKind.Code -> Text(block.text, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, modifier = Modifier.horizontalScroll(rememberScrollState()))
                MarkdownBlockKind.Image -> {
                    val url = (block.metadata as? com.sayanthrock.githubrock.core.util.ImageMetadata)?.fallbackUrl
                    if (!url.isNullOrBlank()) AsyncImage(model = url, contentDescription = block.text, modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp), contentScale = ContentScale.Fit)
                    else if (block.text.isNotBlank()) Text(block.text)
                }
                MarkdownBlockKind.Divider -> Text("—")
                else -> if (block.text.isNotBlank()) Text(block.text)
            }
        }
    }
}
