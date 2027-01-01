package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.ContentTranslateText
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubIssue
import android.content.Intent
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState as rememberArtifactScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import com.sayanthrock.githubrock.core.model.IssueArtifact
import com.sayanthrock.githubrock.core.model.IssueArtifactLinks
import com.sayanthrock.githubrock.core.model.IssueComment
import com.sayanthrock.githubrock.core.model.GitHubLabel
import com.sayanthrock.githubrock.core.model.IssueReactionSummary
import com.sayanthrock.githubrock.core.model.Milestone
import com.sayanthrock.githubrock.data.repository.GitHubIssuesRepository
import com.sayanthrock.githubrock.data.repository.OfflineRepositoryCache
import com.sayanthrock.githubrock.data.repository.isOfflineSnapshotFailure
import com.sayanthrock.githubrock.data.repository.offlineSavedCopyLabel
import com.sayanthrock.githubrock.data.settings.AppPreferences
import com.sayanthrock.githubrock.data.settings.CommentDraftKey
import kotlinx.coroutines.flow.first
import com.sayanthrock.githubrock.data.repository.IssueHierarchy
import com.sayanthrock.githubrock.data.repository.IssueOrganiseOptions
import com.sayanthrock.githubrock.data.repository.RelatedIssue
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
    val manageLabels: List<GitHubLabel> = emptyList(),
    val manageMilestones: List<Milestone> = emptyList(),
    val manageLoading: Boolean = false,
    val manageError: String? = null,
    val artifacts: List<IssueArtifact> = emptyList(),
    val artifactsLoading: Boolean = false,
    val artifactsError: String? = null,
    val commentDraft: String = "",
    val pinnedIssues: List<RelatedIssue> = emptyList(),
    val pinnedLoading: Boolean = false,
    val pinnedError: String? = null,
    val hierarchy: IssueHierarchy = IssueHierarchy(),
    val hierarchyLoading: Boolean = false,
    val hierarchyError: String? = null,
    val error: String? = null,
    /** Set when the list shows a saved offline copy instead of live data. */
    val offlineSavedAtEpochMillis: Long? = null
)

@HiltViewModel
class IssuesViewModel @Inject constructor(
    private val repository: GitHubIssuesRepository,
    private val offlineCache: OfflineRepositoryCache,
    private val preferences: AppPreferences,
    private val savedStateHandle: androidx.lifecycle.SavedStateHandle
) : ViewModel() {
    private val owner = checkNotNull(savedStateHandle.get<String>("owner"))
    private val repo = checkNotNull(savedStateHandle.get<String>("repo"))
    private val _state = MutableStateFlow(IssuesUiState())
    val state = _state.asStateFlow()

    init { load(IssueListState.OPEN); loadPinned() }

    fun select(state: IssueListState) {
        _state.update { it.copy(selected = state, selectedIssue = null, comments = emptyList(), commentDraft = "") }
        load(state)
    }

    fun open(issue: GitHubIssue) {
        _state.update {
            it.copy(
                selectedIssue = issue, comments = emptyList(), commentsLoading = true,
                artifacts = emptyList(), artifactsLoading = true, artifactsError = null,
                hierarchy = IssueHierarchy(), hierarchyLoading = true, hierarchyError = null,
                commentDraft = "", error = null
            )
        }
        viewModelScope.launch {
            runCatching { repository.comments(owner, repo, issue.number) }
                .onSuccess { comments -> _state.update { if (it.selectedIssue?.number == issue.number) it.copy(comments = comments, commentsLoading = false) else it } }
                .onFailure { error -> _state.update { if (it.selectedIssue?.number == issue.number) it.copy(commentsLoading = false, error = friendlyError(error)) else it } }
        }
        loadArtifacts(issue.number)
        loadHierarchy(issue.number)
        // Restore an unsent draft kept on this phone, even after the app was closed.
        val draftKey = CommentDraftKey.issue(owner, repo, issue.number)
        if (draftKey != null) viewModelScope.launch {
            val saved = runCatching { preferences.commentDraft(draftKey).first() }.getOrDefault("")
            _state.update { current ->
                if (current.selectedIssue?.number == issue.number && current.commentDraft.isBlank()) {
                    current.copy(commentDraft = saved)
                } else current
            }
        }
    }

    fun onCommentDraftChange(text: String) {
        _state.update { it.copy(commentDraft = text) }
        val number = _state.value.selectedIssue?.number ?: return
        val draftKey = CommentDraftKey.issue(owner, repo, number) ?: return
        viewModelScope.launch { runCatching { preferences.setCommentDraft(draftKey, text) } }
    }

    fun loadArtifacts(issueNumber: Int? = _state.value.selectedIssue?.number) {
        val number = issueNumber ?: return
        _state.update { it.copy(artifactsLoading = true, artifactsError = null) }
        viewModelScope.launch {
            runCatching { repository.artifacts(owner, repo, number) }
                .onSuccess { artifacts ->
                    _state.update { if (it.selectedIssue?.number == number) it.copy(artifacts = artifacts, artifactsLoading = false) else it }
                }
                .onFailure { error ->
                    _state.update {
                        if (it.selectedIssue?.number == number) it.copy(artifactsLoading = false, artifactsError = friendlyError(error)) else it
                    }
                }
        }
    }

    fun createArtifact(type: String, name: String, body: String) = action("Artifact added") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.createArtifact(owner, repo, issue.number, type, name, body)
        _state.update { it.copy(artifacts = repository.artifacts(owner, repo, issue.number)) }
    }

    fun updateArtifact(artifact: IssueArtifact, name: String, body: String) = action("Artifact updated") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.updateArtifact(owner, repo, issue.number, artifact.number, name, body)
        _state.update { it.copy(artifacts = repository.artifacts(owner, repo, issue.number)) }
    }

    fun deleteArtifact(artifact: IssueArtifact) = action("Artifact deleted") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.deleteArtifact(owner, repo, issue.number, artifact.number)
        _state.update { it.copy(artifacts = repository.artifacts(owner, repo, issue.number)) }
    }

    fun artifactUrl(artifact: IssueArtifact): String =
        artifact.htmlUrl?.takeIf(String::isNotBlank) ?: IssueArtifactLinks.artifactUrl(
            owner, repo, checkNotNull(_state.value.selectedIssue).number, artifact.number
        )

    fun issueUrl(): String = IssueArtifactLinks.issueUrl(
        owner, repo, checkNotNull(_state.value.selectedIssue).number
    )

    fun addComment(body: String) = action("Comment posted") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.addComment(owner, repo, issue.number, body)
        // Only a posted comment clears its draft; a failure keeps the text.
        CommentDraftKey.issue(owner, repo, issue.number)?.let { preferences.clearCommentDraft(it) }
        _state.update { it.copy(comments = repository.comments(owner, repo, issue.number), commentDraft = "") }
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

    fun loadLabelsAndMilestones() {
        _state.update { it.copy(manageLoading = true, manageError = null) }
        viewModelScope.launch {
            runCatching {
                repository.repositoryLabels(owner, repo) to repository.repositoryMilestones(owner, repo)
            }.onSuccess { (labels, milestones) ->
                _state.update { it.copy(manageLabels = labels, manageMilestones = milestones, manageLoading = false) }
            }.onFailure { error ->
                _state.update { it.copy(manageLoading = false, manageError = friendlyError(error)) }
            }
        }
    }

    fun saveLabel(currentName: String?, name: String, color: String, description: String) =
        action(if (currentName == null) "Label created" else "Label updated") {
            if (currentName == null) repository.createLabel(owner, repo, name, color, description)
            else repository.updateLabel(owner, repo, currentName, name, color, description)
            refreshLabelsAndMilestones()
        }

    fun deleteLabel(name: String) = action("Label deleted") {
        repository.deleteLabel(owner, repo, name)
        refreshLabelsAndMilestones()
    }

    fun saveMilestone(number: Int?, title: String, state: String, description: String, dueDate: String) =
        action(if (number == null) "Milestone created" else "Milestone updated") {
            if (number == null) repository.createMilestone(owner, repo, title, state, description, dueDate)
            else repository.updateMilestone(owner, repo, number, title, state, description, dueDate)
            refreshLabelsAndMilestones()
        }

    fun deleteMilestone(number: Int) = action("Milestone deleted") {
        repository.deleteMilestone(owner, repo, number)
        refreshLabelsAndMilestones()
    }

    private suspend fun refreshLabelsAndMilestones() {
        val labels = repository.repositoryLabels(owner, repo)
        val milestones = repository.repositoryMilestones(owner, repo)
        _state.update {
            it.copy(
                manageLabels = labels,
                manageMilestones = milestones,
                manageLoading = false,
                manageError = null,
                organiseOptions = it.organiseOptions.copy(
                    labels = labels.map { label -> label.name },
                    milestones = milestones.filter { milestone -> milestone.state == "open" }
                        .map { milestone -> "#${milestone.number} ${milestone.title}" }
                )
            )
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

    fun loadPinned() {
        _state.update { it.copy(pinnedLoading = true, pinnedError = null) }
        viewModelScope.launch {
            runCatching { repository.pinnedIssues(owner, repo) }
                .onSuccess { pinned ->
                    _state.update { it.copy(pinnedIssues = pinned, pinnedLoading = false) }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(pinnedLoading = false, pinnedError = friendlyError(error))
                    }
                }
        }
    }

    fun isPinned(issue: GitHubIssue): Boolean =
        _state.value.pinnedIssues.any { it.issue.number == issue.number }

    fun togglePin() {
        val issue = _state.value.selectedIssue ?: return
        val pin = !isPinned(issue)
        action(if (pin) "Issue pinned" else "Issue unpinned") {
            repository.setPinned(issue, pin)
            _state.update { it.copy(pinnedIssues = repository.pinnedIssues(owner, repo)) }
        }
    }

    fun loadHierarchy(issueNumber: Int? = _state.value.selectedIssue?.number) {
        val number = issueNumber ?: return
        _state.update { it.copy(hierarchyLoading = true, hierarchyError = null) }
        viewModelScope.launch {
            runCatching { repository.hierarchy(owner, repo, number) }
                .onSuccess { hierarchy ->
                    _state.update {
                        if (it.selectedIssue?.number == number) {
                            it.copy(hierarchy = hierarchy, hierarchyLoading = false)
                        } else it
                    }
                }
                .onFailure { error ->
                    _state.update {
                        if (it.selectedIssue?.number == number) {
                            it.copy(hierarchyLoading = false, hierarchyError = friendlyError(error))
                        } else it
                    }
                }
        }
    }

    fun addSubIssue(reference: String) = action("Sub-issue added") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.addSubIssue(owner, repo, issue, reference)
        _state.update { it.copy(hierarchy = repository.hierarchy(owner, repo, issue.number)) }
    }

    fun removeSubIssue(child: RelatedIssue) = action("Sub-issue removed") {
        val issue = checkNotNull(_state.value.selectedIssue)
        repository.removeSubIssue(issue, child)
        _state.update { it.copy(hierarchy = repository.hierarchy(owner, repo, issue.number)) }
    }

    fun isSameRepository(related: RelatedIssue): Boolean =
        related.repositoryFullName.isBlank() ||
            related.repositoryFullName.equals("$owner/$repo", ignoreCase = true)

    /** Opens a pinned/parent/sub-issue from this repository with fresh details. */
    fun openRelated(related: RelatedIssue) {
        if (!isSameRepository(related)) return
        viewModelScope.launch {
            runCatching { repository.issue(owner, repo, related.issue.number) }
                .onSuccess { open(it) }
                .onFailure { error ->
                    _state.update { it.copy(error = friendlyError(error)) }
                }
        }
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

    /** Notification deep link: fetch and open the exact issue. */
    fun openByNumber(number: Int) {
        if (_state.value.selectedIssue?.number == number) return
        viewModelScope.launch {
            runCatching { repository.issue(owner, repo, number) }
                .onSuccess { open(it) }
                .onFailure { error -> _state.update { it.copy(error = friendlyError(error)) } }
        }
    }

    fun closeDetails() = _state.update { it.copy(selectedIssue = null, comments = emptyList(), artifacts = emptyList(), artifactsError = null, hierarchy = IssueHierarchy(), hierarchyError = null, commentDraft = "") }
    fun retry() = load(_state.value.selected)

    private fun load(state: IssueListState) {
        val stateName = if (state == IssueListState.OPEN) "open" else "closed"
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null, offlineSavedAtEpochMillis = null) }
            runCatching { repository.issues(owner, repo, stateName) }
                .onSuccess { issues ->
                    // Keep the first page for offline reading.
                    offlineCache.saveIssues(owner, repo, stateName, issues)
                    _state.update {
                        if (it.selected == state) {
                            it.copy(issues = issues, loading = false, offlineSavedAtEpochMillis = null)
                        } else it
                    }
                }
                .onFailure { error ->
                    // Saved copy only when the network itself failed; an HTTP
                    // answer (403/404) keeps its error so revoked private
                    // access is never masked.
                    val snapshot = if (error.isOfflineSnapshotFailure()) {
                        offlineCache.issuesSnapshot(owner, repo, stateName)
                    } else {
                        null
                    }
                    _state.update {
                        when {
                            it.selected != state -> it
                            snapshot != null -> it.copy(
                                issues = snapshot.issues,
                                loading = false,
                                error = null,
                                offlineSavedAtEpochMillis = snapshot.savedAtEpochMillis
                            )
                            else -> it.copy(
                                issues = emptyList(),
                                loading = false,
                                error = friendlyError(error),
                                offlineSavedAtEpochMillis = null
                            )
                        }
                    }
                }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun IssuesScreen(onBack: () -> Unit, initialIssueNumber: Int? = null, viewModel: IssuesViewModel = hiltViewModel()) {
    var initialDismissed by remember(initialIssueNumber) { mutableStateOf(false) }
    LaunchedEffect(initialIssueNumber) { initialIssueNumber?.let(viewModel::openByNumber) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var showLabelsMilestones by remember { mutableStateOf(false) }
    val selected = state.selectedIssue

    if (selected != null) {
        IssueDetailsScreen(selected, state, viewModel, { initialDismissed = true; viewModel.closeDetails() }) { viewModel.open(selected) }
        return
    }

    // Notification deep link: say exactly which issue is opening instead
    // of silently showing the issue list while it loads (or if it fails).
    if (initialIssueNumber != null && !initialDismissed) {
        Scaffold(topBar = {
            TopAppBar(title = { Text(tr("Issue") + " #$initialIssueNumber") }, navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } })
        }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.error != null) {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    Button(onClick = { viewModel.openByNumber(initialIssueNumber) }) { Text(tr("Retry")) }
                } else {
                    Text(tr("Opening this issue from GitHub…"))
                }
            }
        }
        return
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(tr("Issues")) }, navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = state.selected == IssueListState.OPEN, onClick = { viewModel.select(IssueListState.OPEN) }, label = { Text(tr("Open")) }, leadingIcon = { Icon(RockIcon.Error.vector(), null, Modifier.size(18.dp)) })
                FilterChip(selected = state.selected == IssueListState.CLOSED, onClick = { viewModel.select(IssueListState.CLOSED) }, label = { Text(tr("Closed")) }, leadingIcon = { Icon(RockIcon.Check.vector(), null, Modifier.size(18.dp)) })
                OutlinedButton(onClick = { showLabelsMilestones = true; viewModel.loadLabelsAndMilestones() }) {
                    Text(tr("Labels & milestones"))
                }
            }
            state.message?.let { message ->
                Text(message, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            }
            state.offlineSavedAtEpochMillis?.let { savedAt ->
                Text(
                    offlineSavedCopyLabel(savedAt),
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            state.error?.let { error ->
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::retry) { Text(tr("Retry")) }
                }
            }
            if (state.loading && state.issues.isEmpty()) {
                Spacer(Modifier.size(24.dp)); AppLoadingIndicator()
            } else {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item { PinnedIssuesSection(state, viewModel) }
                    if (state.loading) {
                        item { AppLoadingIndicator(compact = true) }
                    } else if (state.issues.isEmpty() && state.error == null) {
                        item {
                            Text(if (state.selected == IssueListState.OPEN) "No open issues" else "No closed issues", Modifier.padding(8.dp), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    items(state.issues, key = { it.id }) { issue -> IssueCard(issue, pinned = viewModel.isPinned(issue)) { viewModel.open(issue) } }
                }
            }
        }
    }
    if (showLabelsMilestones) {
        LabelsMilestonesDialog(state, viewModel) { showLabelsMilestones = false }
    }
}

@Composable
private fun LabelsMilestonesDialog(state: IssuesUiState, viewModel: IssuesViewModel, onDismiss: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    var editingLabel by remember { mutableStateOf<GitHubLabel?>(null) }
    var creatingLabel by remember { mutableStateOf(false) }
    var deletingLabel by remember { mutableStateOf<GitHubLabel?>(null) }
    var editingMilestone by remember { mutableStateOf<Milestone?>(null) }
    var creatingMilestone by remember { mutableStateOf(false) }
    var deletingMilestone by remember { mutableStateOf<Milestone?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Labels & milestones")) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text(tr("Labels") + " (${state.manageLabels.size})") })
                    FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text(tr("Milestones") + " (${state.manageMilestones.size})") })
                }
                if (state.manageLoading) AppLoadingIndicator(compact = true)
                state.manageError?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = viewModel::loadLabelsAndMilestones) { Text(tr("Retry")) }
                }
                state.error?.let { error ->
                    Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                if (tab == 0) {
                    OutlinedButton(onClick = { creatingLabel = true }, enabled = !state.actionLoading) { Text(tr("New label")) }
                    if (!state.manageLoading && state.manageLabels.isEmpty()) {
                        Text(tr("No labels in this repository."), style = MaterialTheme.typography.bodySmall)
                    }
                    state.manageLabels.forEach { label ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    Modifier.size(14.dp).background(
                                        color = runCatching { Color(android.graphics.Color.parseColor("#" + label.color)) }
                                            .getOrDefault(MaterialTheme.colorScheme.primary),
                                        shape = CircleShape
                                    )
                                )
                                Text(label.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                TextButton(onClick = { editingLabel = label }, enabled = !state.actionLoading) { Text(tr("Edit")) }
                                TextButton(onClick = { deletingLabel = label }, enabled = !state.actionLoading) { Text(tr("Delete")) }
                            }
                            label.description?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                } else {
                    OutlinedButton(onClick = { creatingMilestone = true }, enabled = !state.actionLoading) { Text(tr("New milestone")) }
                    if (!state.manageLoading && state.manageMilestones.isEmpty()) {
                        Text(tr("No milestones in this repository."), style = MaterialTheme.typography.bodySmall)
                    }
                    state.manageMilestones.forEach { milestone ->
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    "#${milestone.number} ${milestone.title}",
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = { editingMilestone = milestone }, enabled = !state.actionLoading) { Text(tr("Edit")) }
                                TextButton(onClick = { deletingMilestone = milestone }, enabled = !state.actionLoading) { Text(tr("Delete")) }
                            }
                            Text(
                                milestone.state.replaceFirstChar { it.uppercase() } +
                                    " · ${milestone.openIssues} open · ${milestone.closedIssues} closed" +
                                    (milestone.dueOn?.take(10)?.let { " · Due $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            milestone.description?.takeIf { it.isNotBlank() }?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(tr("Close")) } }
    )

    if (creatingLabel || editingLabel != null) {
        val label = editingLabel
        var name by remember(label?.name, creatingLabel) { mutableStateOf(label?.name.orEmpty()) }
        var color by remember(label?.name, creatingLabel) { mutableStateOf(label?.color?.ifBlank { "d73a4a" } ?: "d73a4a") }
        var description by remember(label?.name, creatingLabel) { mutableStateOf(label?.description.orEmpty()) }
        AlertDialog(
            onDismissRequest = { creatingLabel = false; editingLabel = null },
            title = { Text(tr(if (label == null) "New label" else "Edit label")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text(tr("Name")) }, singleLine = true)
                    OutlinedTextField(color, { color = it.filter { ch -> ch.isLetterOrDigit() || ch == '#' }.take(7) }, label = { Text(tr("Color (6 hex digits)")) }, singleLine = true)
                    OutlinedTextField(description, { description = it }, label = { Text(tr("Description")) })
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveLabel(label?.name, name, color, description)
                        creatingLabel = false; editingLabel = null
                    },
                    enabled = name.isNotBlank() && !state.actionLoading
                ) { Text(tr("Save")) }
            },
            dismissButton = {
                TextButton(onClick = { creatingLabel = false; editingLabel = null }) { Text(tr("Cancel")) }
            }
        )
    }

    if (creatingMilestone || editingMilestone != null) {
        val milestone = editingMilestone
        var title by remember(milestone?.number, creatingMilestone) { mutableStateOf(milestone?.title.orEmpty()) }
        var description by remember(milestone?.number, creatingMilestone) { mutableStateOf(milestone?.description.orEmpty()) }
        var dueDate by remember(milestone?.number, creatingMilestone) { mutableStateOf(milestone?.dueOn?.take(10).orEmpty()) }
        var milestoneState by remember(milestone?.number, creatingMilestone) { mutableStateOf(milestone?.state ?: "open") }
        AlertDialog(
            onDismissRequest = { creatingMilestone = false; editingMilestone = null },
            title = { Text(tr(if (milestone == null) "New milestone" else "Edit milestone")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text(tr("Title")) }, singleLine = true)
                    OutlinedTextField(description, { description = it }, label = { Text(tr("Description")) })
                    OutlinedTextField(dueDate, { dueDate = it.filter { ch -> ch.isDigit() || ch == '-' }.take(10) }, label = { Text(tr("Due date (YYYY-MM-DD, optional)")) }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = milestoneState == "open", onClick = { milestoneState = "open" }, label = { Text(tr("Open")) })
                        FilterChip(selected = milestoneState == "closed", onClick = { milestoneState = "closed" }, label = { Text(tr("Closed")) })
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.saveMilestone(milestone?.number, title, milestoneState, description, dueDate)
                        creatingMilestone = false; editingMilestone = null
                    },
                    enabled = title.isNotBlank() && !state.actionLoading
                ) { Text(tr("Save")) }
            },
            dismissButton = {
                TextButton(onClick = { creatingMilestone = false; editingMilestone = null }) { Text(tr("Cancel")) }
            }
        )
    }

    deletingLabel?.let { label ->
        AlertDialog(
            onDismissRequest = { deletingLabel = null },
            title = { Text(tr("Delete label?")) },
            text = { Text(tr("Delete") + " \"${label.name}\"? " + tr("It will be removed from all issues and pull requests.")) },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteLabel(label.name); deletingLabel = null }) { Text(tr("Delete")) }
            },
            dismissButton = { TextButton(onClick = { deletingLabel = null }) { Text(tr("Cancel")) } }
        )
    }
    deletingMilestone?.let { milestone ->
        AlertDialog(
            onDismissRequest = { deletingMilestone = null },
            title = { Text(tr("Delete milestone?")) },
            text = { Text(tr("Delete") + " \"#${milestone.number} ${milestone.title}\"?") },
            confirmButton = {
                TextButton(onClick = { viewModel.deleteMilestone(milestone.number); deletingMilestone = null }) { Text(tr("Delete")) }
            },
            dismissButton = { TextButton(onClick = { deletingMilestone = null }) { Text(tr("Cancel")) } }
        )
    }
}

@Composable
private fun PinnedIssuesSection(state: IssuesUiState, viewModel: IssuesViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            tr("Pinned issues") + " (${state.pinnedIssues.size}/3)",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
        when {
            state.pinnedLoading -> AppLoadingIndicator(compact = true)
            state.pinnedError != null -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(state.pinnedError.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = viewModel::loadPinned) { Text(tr("Retry")) }
            }
            state.pinnedIssues.isEmpty() -> Text(
                tr("No pinned issues. Open an issue and choose Pin issue; pinning needs write access."),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> state.pinnedIssues.forEach { related ->
                IssueCard(related.issue, pinned = true) { viewModel.openRelated(related) }
            }
        }
        Spacer(Modifier.size(4.dp))
    }
}

@Composable
private fun IssueCard(issue: GitHubIssue, pinned: Boolean = false, onClick: () -> Unit) {
    androidx.compose.material3.Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (issue.state.equals("open", true)) RockIcon.Error.vector() else RockIcon.Check.vector(), contentDescription = issue.state)
                Column(Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(issue.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("#${issue.number} · ${issue.user.login}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (pinned) Text(tr("Pinned"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    Text(issue.state.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelMedium)
                }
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
    var showOrganise by remember { mutableStateOf(false) }
    Scaffold(topBar = { TopAppBar(title = { Text("Issue #${issue.number}") }, navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") } }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(issue.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("#${issue.number} · ${issue.user.login} · ${issue.state}")
                    Text("Updated ${formatIst(issue.updatedAt)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (issue.labels.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { issue.labels.forEach { AssistChip(onClick = {}, enabled = false, label = { Text(it.name) }) } }
                    Text("Assignees: ${issue.assignees.joinToString { it.login }.ifBlank { "None" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Milestone: ${issue.milestone?.let { "#${it.number} ${it.title}" } ?: "None"}", style = MaterialTheme.typography.bodySmall)
                    if (viewModel.isPinned(issue)) {
                        Text(tr("Pinned issue"), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = { showOrganise = true; viewModel.loadOrganiseOptions() }, enabled = !state.actionLoading) { Text(tr("Organise")) }
                        OutlinedButton(onClick = viewModel::toggleState, enabled = !state.actionLoading) {
                            Text(if (issue.state == "open") "Close issue" else "Reopen issue")
                        }
                        OutlinedButton(onClick = viewModel::togglePin, enabled = !state.actionLoading) {
                            Text(if (viewModel.isPinned(issue)) tr("Unpin issue") else tr("Pin issue"))
                        }
                    }
                    state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
                    if (state.actionLoading) CircularProgressIndicator(Modifier.size(22.dp))
                }
            }
            item {
                androidx.compose.material3.Card(Modifier.fillMaxWidth()) {
                    val body = issue.body?.takeIf(String::isNotBlank)
                    if (body == null) Text("No description.", Modifier.padding(16.dp))
                    else ContentTranslateText(body, Modifier.padding(16.dp))
                }
            }
            item { ReactionRow(issue.reactions, enabled = !state.actionLoading) { viewModel.addReaction(it) } }
            item { IssueArtifactsSection(state, viewModel) }
            item { SubIssuesSection(issue, state, viewModel) }
            item { Text("Comments (${issue.commentCount})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
            if (state.commentsLoading) item { AppLoadingIndicator(compact = true) }
            state.error?.let { message -> item { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Text(message, color = MaterialTheme.colorScheme.error); TextButton(onClick = onRetry) { Text(tr("Retry")) } } } }
            items(state.comments, key = { it.id }) { comment ->
                androidx.compose.material3.Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(comment.user.login, fontWeight = FontWeight.SemiBold)
                        Text(formatIst(comment.createdAt), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        ContentTranslateText(comment.body)
                        ReactionRow(comment.reactions, enabled = !state.actionLoading) { viewModel.addCommentReaction(comment.id, it) }
                    }
                }
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.commentDraft,
                        onValueChange = viewModel::onCommentDraftChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        label = { Text(tr("Reply / comment")) }
                    )
                    if (state.commentDraft.isNotBlank()) {
                        Text(tr("Draft saved on this phone until you post it"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = { viewModel.addComment(state.commentDraft) },
                        enabled = !state.actionLoading && state.commentDraft.isNotBlank(),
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
                    options.optionsError?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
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


@Composable
private fun IssueArtifactsSection(state: IssuesUiState, viewModel: IssuesViewModel) {
    val context = LocalContext.current
    var showAdd by remember { mutableStateOf(false) }
    var viewing by remember { mutableStateOf<IssueArtifact?>(null) }
    var editing by remember { mutableStateOf<IssueArtifact?>(null) }
    var deleting by remember { mutableStateOf<IssueArtifact?>(null) }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                tr("Artifacts") + " (${state.artifacts.size})",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            OutlinedButton(onClick = { showAdd = true }, enabled = !state.actionLoading) {
                Text(tr("Add artifact"))
            }
        }
        Text(
            tr("Plans, research, links and HTML attached to this issue. Available on GitHub Free, Team and Enterprise Cloud."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when {
            state.artifactsLoading -> AppLoadingIndicator(compact = true)
            state.artifactsError != null -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(state.artifactsError.orEmpty(), color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { viewModel.loadArtifacts() }) { Text(tr("Retry")) }
                    TextButton(onClick = { openUrl(viewModel.issueUrl()) }) {
                        Text(tr("Open issue on GitHub"))
                    }
                }
            }
            state.artifacts.isEmpty() -> Text(
                tr("No artifacts yet. Add a plan, Markdown document, link or HTML artifact."),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> state.artifacts.forEach { artifact ->
                androidx.compose.material3.Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(artifact.name, fontWeight = FontWeight.SemiBold)
                        Text(
                            artifact.typeLabel +
                                (artifact.creator?.login?.let { " · $it" } ?: "") +
                                (artifact.updatedAt?.let { " · Updated ${formatIst(it)}" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        (artifact.description?.takeIf(String::isNotBlank) ?: artifact.body)
                            .takeIf(String::isNotBlank)?.let { preview ->
                                Text(preview, maxLines = 4, overflow = TextOverflow.Ellipsis)
                            }
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(onClick = { viewing = artifact }) { Text(tr("View")) }
                            TextButton(onClick = { editing = artifact }, enabled = !state.actionLoading) {
                                Text(tr("Edit"))
                            }
                            TextButton(onClick = { deleting = artifact }, enabled = !state.actionLoading) {
                                Text(tr("Delete"))
                            }
                            TextButton(onClick = {
                                val url = viewModel.artifactUrl(artifact)
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, artifact.name)
                                    putExtra(Intent.EXTRA_TEXT, url)
                                }
                                runCatching {
                                    context.startActivity(Intent.createChooser(share, artifact.name))
                                }
                            }) { Text(tr("Share")) }
                            TextButton(onClick = { openUrl(viewModel.artifactUrl(artifact)) }) {
                                Text(tr("Open on GitHub"))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        ArtifactEditorDialog(
            title = tr("Add artifact"),
            initialType = "generic",
            initialName = "",
            initialBody = "",
            showTypePicker = true,
            onDismiss = { showAdd = false },
            onSave = { type, name, body ->
                showAdd = false
                viewModel.createArtifact(type, name, body)
            }
        )
    }
    editing?.let { artifact ->
        ArtifactEditorDialog(
            title = tr("Edit artifact"),
            initialType = artifact.type,
            initialName = artifact.name,
            initialBody = artifact.body,
            showTypePicker = false,
            onDismiss = { editing = null },
            onSave = { _, name, body ->
                editing = null
                viewModel.updateArtifact(artifact, name, body)
            }
        )
    }
    viewing?.let { artifact ->
        AlertDialog(
            onDismissRequest = { viewing = null },
            title = { Text(artifact.name) },
            text = {
                Column(
                    Modifier.fillMaxWidth().heightIn(max = 520.dp)
                        .verticalScroll(rememberArtifactScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        artifact.typeLabel +
                            (artifact.updatedAt?.let { " · Updated ${formatIst(it)}" } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (artifact.type == "embedded_html") {
                        Text(
                            tr("HTML source is shown here. Open on GitHub and choose Preview to render it in GitHub's sandbox; only preview HTML from sources you trust."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(artifact.body.ifBlank { tr("No content.") })
                }
            },
            confirmButton = {
                TextButton(onClick = { openUrl(viewModel.artifactUrl(artifact)) }) {
                    Text(tr("Open on GitHub"))
                }
            },
            dismissButton = {
                TextButton(onClick = { viewing = null }) { Text(tr("Close")) }
            }
        )
    }
    deleting?.let { artifact ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text(tr("Delete artifact?")) },
            text = {
                Text(tr("Deleting is permanent and also deletes its version history: ") + artifact.name)
            },
            confirmButton = {
                TextButton(onClick = { deleting = null; viewModel.deleteArtifact(artifact) }) {
                    Text(tr("Delete"))
                }
            },
            dismissButton = {
                TextButton(onClick = { deleting = null }) { Text(tr("Cancel")) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtifactEditorDialog(
    title: String,
    initialType: String,
    initialName: String,
    initialBody: String,
    showTypePicker: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var type by remember(initialType) { mutableStateOf(initialType) }
    var name by remember(initialName) { mutableStateOf(initialName) }
    var body by remember(initialBody) { mutableStateOf(initialBody) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                Modifier.fillMaxWidth().heightIn(max = 520.dp)
                    .verticalScroll(rememberArtifactScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (showTypePicker) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        IssueArtifactLinks.types.forEach { candidate ->
                            FilterChip(
                                selected = type == candidate,
                                onClick = { type = candidate },
                                label = { Text(IssueArtifactLinks.typeLabel(candidate)) }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(tr("Name")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = {
                        Text(
                            when (type) {
                                "link" -> tr("Link URL")
                                "embedded_html" -> tr("HTML source")
                                else -> tr("Markdown content")
                            }
                        )
                    },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    tr("Creating and editing need permission to update this issue. Guest mode is read-only."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(type, name, body) },
                enabled = name.isNotBlank() && body.isNotBlank()
            ) { Text(tr("Save")) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(tr("Cancel")) } }
    )
}

@Composable
private fun SubIssuesSection(issue: GitHubIssue, state: IssuesUiState, viewModel: IssuesViewModel) {
    val context = LocalContext.current
    var reference by remember(issue.number) { mutableStateOf("") }
    val hierarchy = state.hierarchy

    fun openOnGitHub(related: RelatedIssue) {
        val url = related.url.takeIf(String::isNotBlank)
            ?: "https://github.com/${related.repositoryFullName}/issues/${related.issue.number}"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            tr("Sub-issues") + if (hierarchy.total > 0) {
                " (${hierarchy.completed}/${hierarchy.total} " + tr("completed") + ")"
            } else "",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        hierarchy.parent?.let { parent ->
            Text(tr("Parent issue"), fontWeight = FontWeight.SemiBold)
            RelatedIssueRow(parent, viewModel, onOpenOnGitHub = { openOnGitHub(parent) })
        }
        when {
            state.hierarchyLoading -> AppLoadingIndicator(compact = true)
            state.hierarchyError != null -> Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(state.hierarchyError.orEmpty(), color = MaterialTheme.colorScheme.error)
                TextButton(onClick = { viewModel.loadHierarchy() }) { Text(tr("Retry")) }
            }
            hierarchy.subIssues.isEmpty() -> Text(
                tr("No sub-issues yet."),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            else -> hierarchy.subIssues.forEach { child ->
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    RelatedIssueRow(child, viewModel, onOpenOnGitHub = { openOnGitHub(child) })
                    TextButton(
                        onClick = { viewModel.removeSubIssue(child) },
                        enabled = !state.actionLoading
                    ) { Text(tr("Remove sub-issue")) }
                }
            }
        }
        OutlinedTextField(
            value = reference,
            onValueChange = { reference = it },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text(tr("Add existing issue: number, owner/repo#12, or issue link")) }
        )
        Button(
            onClick = { viewModel.addSubIssue(reference); reference = "" },
            enabled = !state.actionLoading && reference.isNotBlank(),
            modifier = Modifier.fillMaxWidth()
        ) { Text(tr("Add sub-issue")) }
        Text(
            tr("Adding and removing need access to update both issues. An issue that already has a parent is not moved, and a parent can have at most 100 sub-issues."),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun RelatedIssueRow(
    related: RelatedIssue,
    viewModel: IssuesViewModel,
    onOpenOnGitHub: () -> Unit
) {
    val sameRepository = viewModel.isSameRepository(related)
    androidx.compose.material3.Card(
        onClick = { if (sameRepository) viewModel.openRelated(related) else onOpenOnGitHub() },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(related.issue.title, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(
                (if (sameRepository) "#${related.issue.number}" else "${related.repositoryFullName}#${related.issue.number}") +
                    " · ${related.issue.user.login} · ${related.issue.state}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!sameRepository) {
                Text(
                    tr("In another repository; tap to open on GitHub."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
