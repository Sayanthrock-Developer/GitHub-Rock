package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
import com.sayanthrock.githubrock.core.model.PullRequestSummary
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.GlassCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PullWorkspaceState(
    val detail: PullRequestDetail? = null,
    val files: List<PullRequestFile> = emptyList(),
    val checks: List<CheckRun> = emptyList(),
    val comments: List<IssueComment> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val message: String? = null
)

@HiltViewModel
class PullWorkspaceViewModel @Inject constructor(
    private val repository: GitHubRepository,
    private val tokenStore: TokenStore,
    savedStateHandle: SavedStateHandle
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repo: String = checkNotNull(savedStateHandle["repo"])
    private val _state = MutableStateFlow(PullWorkspaceState())
    val state = _state.asStateFlow()

    fun load(number: Int) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, message = null) }
            runCatching {
                val detail = repository.pullDetail(owner, repo, number)
                val files = runCatching { repository.pullFiles(owner, repo, number) }.getOrDefault(emptyList())
                val checks = runCatching { repository.checkRuns(owner, repo, detail.head.sha) }.getOrDefault(emptyList())
                val comments = runCatching { repository.issueComments(owner, repo, number) }.getOrDefault(emptyList())
                PullWorkspaceState(detail, files, checks, comments)
            }.onSuccess { loaded -> _state.update { loaded } }
                .onFailure { error ->
                    _state.update { it.copy(loading = false, error = friendlyError(error)) }
                }
        }
    }

    fun addComment(number: Int, body: String) = action("Comment posted") {
        requireSignedIn()
        repository.addIssueComment(owner, repo, number, body)
        _state.update { it.copy(comments = repository.issueComments(owner, repo, number)) }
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
            "Sign in with GitHub to review, comment, react, or merge. Guest mode is read-only."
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
    viewModel: RepositoryDetailViewModel = hiltViewModel(),
    workspaceViewModel: PullWorkspaceViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val workspace by workspaceViewModel.state.collectAsStateWithLifecycle()
    var selectedPull by remember { mutableStateOf<PullRequestSummary?>(null) }
    var reviewDraft by remember { mutableStateOf("") }
    var commentDraft by remember { mutableStateOf("") }
    var reviewAction by remember { mutableStateOf("COMMENT") }
    var mergeMethod by remember { mutableStateOf("merge") }
    var showMergeConfirmation by remember { mutableStateOf(false) }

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
            contentPadding = PaddingValues(16.dp, 8.dp, 16.dp, 40.dp),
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
                                append(pull.user.login)
                            },
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = {
                                selectedPull = pull
                                reviewDraft = ""
                                commentDraft = ""
                                reviewAction = "COMMENT"
                                viewModel.loadPullReviews(pull.number)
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
                        detail.body?.takeIf(String::isNotBlank)?.let { body ->
                            GlassCard { Text(body) }
                        }
                    }
                    Text("Checks (${workspace.checks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (workspace.checks.isEmpty()) {
                        Text(tr("No check runs reported for the head commit."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    workspace.checks.forEach { check ->
                        Text("• ${check.name}: ${check.conclusion ?: check.status}", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Changed files (${workspace.files.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                            }
                        }
                    }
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
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 2,
                        label = { Text(tr("Reply / comment")) }
                    )
                    OutlinedButton(
                        onClick = { workspaceViewModel.addComment(pull.number, commentDraft); commentDraft = "" },
                        enabled = !workspace.loading && commentDraft.isNotBlank(),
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
                                review.body?.takeIf(String::isNotBlank)?.let { body -> Text(body) }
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
