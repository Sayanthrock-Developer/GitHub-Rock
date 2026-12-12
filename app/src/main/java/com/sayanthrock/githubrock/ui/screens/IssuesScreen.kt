package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubIssue
import com.sayanthrock.githubrock.core.model.IssueComment
import com.sayanthrock.githubrock.core.model.IssueReactionSummary
import com.sayanthrock.githubrock.data.repository.GitHubIssuesRepository
import com.sayanthrock.githubrock.data.repository.IssueOrganiseOptions
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class IssueListState { OPEN, CLOSED }

data class IssuesUiState(
    val selected: IssueListState = IssueListState.OPEN,
    val issues: List<GitHubIssue> = emptyList(),
    val comments: List<IssueComment> = emptyList(),
    val selectedIssue: GitHubIssue? = null,
    val loading: Boolean = false,
    val commentsLoading: Boolean = false,
    val actionLoading: Boolean = false,
    val message: String? = null,
    val organiseOptions: IssueOrganiseOptions = IssueOrganiseOptions(),
    val error: String? = null
)

@HiltViewModel
class IssuesViewModel @Inject constructor(
    private val repository: GitHubIssuesRepository,
    private val savedStateHandle: androidx.lifecycle.SavedStateHandle
) : ViewModel() {
    private val owner = checkNotNull(savedStateHandle.get<String>("owner"))
    private val repo = checkNotNull(savedStateHandle.get<String>("repo"))
    private val _state = MutableStateFlow(IssuesUiState())
    val state = _state.asStateFlow()

    init { load(IssueListState.OPEN) }

    fun select(state: IssueListState) {
        _state.update { it.copy(selected = state, selectedIssue = null, comments = emptyList()) }
        load(state)
    }

    fun open(issue: GitHubIssue) {
        _state.update { it.copy(selectedIssue = issue, comments = emptyList(), commentsLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { repository.comments(owner, repo, issue.number) }
                .onSuccess { comments -> _state.update { it.copy(comments = comments, commentsLoading = false) } }
                .onFailure { error -> _state.update { it.copy(commentsLoading = false, error = friendlyError(error)) } }
        }
    }

    fun addComment(body: String) = action("Comment posted") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.addComment(owner, repo, issue.number, body)
        _state.update { it.copy(comments = repository.comments(owner, repo, issue.number)) }
    }

    fun addReaction(content: String) = action("Reaction added") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.addReaction(owner, repo, issue.number, content)
        refreshIssue(issue.number)
    }

    fun addCommentReaction(commentId: Long, content: String) = action("Reaction added") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.addCommentReaction(owner, repo, commentId, content)
        _state.update { it.copy(comments = repository.comments(owner, repo, issue.number)) }
    }

    fun toggleState() = action("Issue updated") {
        val issue = checkNotNull(_state.value.selectedIssue)
        val updated = repository.updateState(owner, repo, issue.number, if (issue.state == "open") "closed" else "open")
        _state.update { it.copy(selectedIssue = updated) }
    }

    fun loadOrganiseOptions() {
        viewModelScope.launch {
            runCatching { repository.organiseOptions(owner, repo) }
                .onSuccess { options -> _state.update { it.copy(organiseOptions = options) } }
        }
    }

    fun saveMetadata(labels: String, assignees: String, milestone: String) = action("Issue organised") {
        val issue = checkNotNull(_state.value.selectedIssue)
        val updated = repository.updateMetadata(
            owner, repo, issue.number,
            labels.split(',').map(String::trim).filter(String::isNotBlank).distinct(),
            assignees.split(',').map(String::trim).filter(String::isNotBlank).distinct(),
            milestone.trim().toIntOrNull()
        )
        _state.update { it.copy(selectedIssue = updated) }
    }

    fun addToProject(project: com.sayanthrock.githubrock.core.model.ProjectSummary) = action("Added to ${project.title}") {
        repository.addToProject(checkNotNull(_state.value.selectedIssue), project)
    }

    private suspend fun refreshIssue(number: Int) {
        val updated = repository.issue(owner, repo, number)
        _state.update { it.copy(selectedIssue = updated) }
    }

    private fun action(successMessage: String, block: suspend () -> Unit) {
        viewModelScope.launch {
            _state.update { it.copy(actionLoading = true, error = null, message = null) }
            runCatching { block() }
                .onSuccess { _state.update { it.copy(actionLoading = false, message = successMessage) } }
                .onFailure { error -> _state.update { it.copy(actionLoading = false, error = friendlyError(error)) } }
        }
    }

    fun closeDetails() = _state.update { it.copy(selectedIssue = null, comments = emptyList()) }
    fun retry() = load(_state.value.selected)

    private fun load(state: IssueListState) {
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            runCatching { repository.issues(owner, repo, if (state == IssueListState.OPEN) "open" else "closed") }
                .onSuccess { issues -> _state.update { it.copy(issues = issues, loading = false) } }
                .onFailure { error -> _state.update { it.copy(issues = emptyList(), loading = false, error = friendlyError(error)) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssuesScreen(onBack: () -> Unit, viewModel: IssuesViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val selected = state.selectedIssue

    if (selected != null) {
        IssueDetailsScreen(selected, state, viewModel, viewModel::closeDetails) { viewModel.open(selected) }
        return
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(tr("Issues")) }, navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.selected == IssueListState.OPEN, onClick = { viewModel.select(IssueListState.OPEN) }, label = { Text(tr("Open")) }, leadingIcon = { Icon(RockIcon.Error.vector(), null, Modifier.size(18.dp)) })
                FilterChip(selected = state.selected == IssueListState.CLOSED, onClick = { viewModel.select(IssueListState.CLOSED) }, label = { Text(tr("Closed")) }, leadingIcon = { Icon(RockIcon.Check.vector(), null, Modifier.size(18.dp)) })
            }
            state.error?.let { error ->
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::retry) { Text(tr("Retry")) }
                }
            }
            if (state.loading) {
                Spacer(Modifier.size(24.dp)); AppLoadingIndicator()
            } else if (state.issues.isEmpty() && state.error == null) {
                Text(if (state.selected == IssueListState.OPEN) "No open issues" else "No closed issues", Modifier.padding(24.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(state.issues, key = { it.id }) { issue -> IssueCard(issue) { viewModel.open(issue) } }
                }
            }
        }
    }
}

@Composable
private fun IssueCard(issue: GitHubIssue, onClick: () -> Unit) {
    androidx.compose.material3.Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (issue.state.equals("open", true)) RockIcon.Error.vector() else RockIcon.Check.vector(), contentDescription = issue.state)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(issue.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("#${issue.number} · ${issue.user.login}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(issue.state.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium)
            }
            if (issue.labels.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { issue.labels.take(4).forEach { label -> AssistChip(onClick = {}, enabled = false, label = { Text(label.name) }) } }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Updated ${formatIst(issue.updatedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(verticalAlignment = Alignment.CenterVertically) { Icon(RockIcon.Chat.vector(), null, Modifier.size(16.dp)); Text(" ${issue.commentCount}", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IssueDetailsScreen(
    issue: GitHubIssue,
    state: IssuesUiState,
    viewModel: IssuesViewModel,
    onBack: () -> Unit,
    onRetry: () -> Unit
) {
    var commentDraft by remember(issue.number) { mutableStateOf("") }
    var showOrganise by remember { mutableStateOf(false) }
    Scaffold(topBar = { TopAppBar(title = { Text("Issue #${issue.number}") }, navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(issue.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("#${issue.number} · ${issue.user.login} · ${issue.state}")
                    Text("Updated ${formatIst(issue.updatedAt)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (issue.labels.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { issue.labels.forEach { AssistChip(onClick = {}, enabled = false, label = { Text(it.name) }) } }
                    Text("Assignees: ${issue.assignees.joinToString { it.login }.ifBlank { "None" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Milestone: ${issue.milestone?.let { "#${it.number} ${it.title}" } ?: "None"}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { showOrganise = true; viewModel.loadOrganiseOptions() }, enabled = !state.actionLoading) { Text(tr("Organise")) }
                        OutlinedButton(onClick = viewModel::toggleState, enabled = !state.actionLoading) {
                            Text(if (issue.state == "open") "Close issue" else "Reopen issue")
                        }
                    }
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                    if (state.actionLoading) CircularProgressIndicator(Modifier.size(22.dp))
                }
            }
            item { androidx.compose.material3.Card(Modifier.fillMaxWidth()) { Text(issue.body?.ifBlank { "No description." } ?: "No description.", Modifier.padding(16.dp)) } }
            item { ReactionRow(issue.reactions, enabled = !state.actionLoading) { viewModel.addReaction(it) } }
            item { Text("Comments (${issue.commentCount})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            if (state.commentsLoading) item { AppLoadingIndicator(compact = true) }
            state.error?.let { message -> item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry) { Text(tr("Retry")) } } } }
            items(state.comments, key = { it.id }) { comment ->
                androidx.compose.material3.Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(comment.user.login, fontWeight = FontWeight.SemiBold)
                        Text(formatIst(comment.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(comment.body)
                        ReactionRow(comment.reactions, enabled = !state.actionLoading) { viewModel.addCommentReaction(comment.id, it) }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = commentDraft,
                        onValueChange = { commentDraft = it },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        label = { Text(tr("Reply / comment")) }
                    )
                    Button(
                        onClick = { viewModel.addComment(commentDraft); commentDraft = "" },
                        enabled = !state.actionLoading && commentDraft.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(tr("Comment")) }
                }
            }
        }
    }
    if (showOrganise) {
        OrganiseIssueDialog(issue, state, viewModel) { showOrganise = false }
    }
}

@Composable
private fun OrganiseIssueDialog(
    issue: GitHubIssue,
    state: IssuesUiState,
    viewModel: IssuesViewModel,
    onDismiss: () -> Unit
) {
    var labels by remember(issue.number) { mutableStateOf(issue.labels.joinToString(", ") { it.name }) }
    var assignees by remember(issue.number) { mutableStateOf(issue.assignees.joinToString(", ") { it.login }) }
    var milestone by remember(issue.number) { mutableStateOf(issue.milestone?.number?.toString().orEmpty()) }
    val options = state.organiseOptions
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Organise issue")) },
        text = {
            Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(labels, { labels = it }, label = { Text(tr("Labels (comma separated)")) }, singleLine = true)
                    if (options.labels.isNotEmpty()) Text("Available: ${options.labels.joinToString()}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(assignees, { assignees = it }, label = { Text(tr("Assignees (usernames)")) }, singleLine = true)
                    if (options.assignees.isNotEmpty()) Text("Assignable: ${options.assignees.joinToString()}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(milestone, { milestone = it.filter(Char::isDigit) }, label = { Text(tr("Milestone number")) }, singleLine = true)
                    if (options.milestones.isNotEmpty()) Text("Milestones: ${options.milestones.joinToString()}", style = MaterialTheme.typography.bodySmall)
                    Text(tr("Projects"), fontWeight = FontWeight.SemiBold)
                    options.projectError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    if (options.projects.isEmpty() && options.projectError == null) {
                        Text(tr("No projects found for this repository."), style = MaterialTheme.typography.bodySmall)
                    }
                    options.projects.forEach { project ->
                        OutlinedButton(onClick = { viewModel.addToProject(project) }, enabled = !state.actionLoading) {
                            Text("Add to ${project.title}")
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.saveMetadata(labels, assignees, milestone); onDismiss() }) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } }
    )
}

@Composable
private fun ReactionRow(summary: IssueReactionSummary, enabled: Boolean, onReact: (String) -> Unit) {
    val reactions = listOf(
        "+1" to ("👍" to summary.plusOne), "-1" to ("👎" to summary.minusOne),
        "laugh" to ("😄" to summary.laugh), "hooray" to ("🎉" to summary.hooray),
        "confused" to ("😕" to summary.confused), "heart" to ("❤️" to summary.heart),
        "rocket" to ("🚀" to summary.rocket), "eyes" to ("👀" to summary.eyes)
    )
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        reactions.forEach { (content, labelCount) ->
            AssistChip(
                onClick = { onReact(content) },
                enabled = enabled,
                label = { Text(if (labelCount.second > 0) "${labelCount.first} ${labelCount.second}" else labelCount.first) }
            )
        }
    }
}

internal fun formatIst(value: String): String {
    if (value.isBlank()) return "—"
    val instant = runCatching { Instant.parse(value) }.getOrNull() ?: return value
    val formatter = DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a 'IST'", Locale.ENGLISH)
    return formatter.format(instant.atZone(ZoneId.of("Asia/Kolkata")))
}

internal fun friendlyError(error: Throwable): String {
    val message = error.message.orEmpty()
    return when {
        message.contains("403") || message.contains("permission", ignoreCase = true) ->
            "GitHub did not allow this action. Check that your account has permission for this repository."
        message.contains("404") -> "GitHub could not find this item, or your account cannot access it."
        message.isNotBlank() -> message
        else -> "Something went wrong. Please try again."
    }
}
