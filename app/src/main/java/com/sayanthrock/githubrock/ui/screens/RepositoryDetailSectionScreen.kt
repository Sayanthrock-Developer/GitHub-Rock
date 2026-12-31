package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Opens the native repository detail workspace on a specific section.
 * Notification targets open the exact issue, pull request, discussion or
 * commit inside the app; the browser is never used for these.
 */
@Composable
fun RepositoryDetailSectionScreen(
    repository: GitHubRepositoryModel?,
    section: RepoSection,
    onBack: () -> Unit,
    initialTargetId: String? = null,
    sectionNameOverride: String? = null
) {
    if (sectionNameOverride == "Discussions") {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current)) {
            Button(onClick = onBack) { Text(tr("Back")) }
            RepositoryCommunitySection(
                onOpenUrl = {},
                initialDiscussionNumber = initialTargetId?.toIntOrNull()
            )
        }
        return
    }
    if (sectionNameOverride == "Commits" && !initialTargetId.isNullOrBlank()) {
        CommitReaderScreen(sha = initialTargetId, onBack = onBack)
        return
    }
    if (section == RepoSection.Actions && !initialTargetId.isNullOrBlank()) {
        CheckSuiteReaderScreen(checkSuiteId = initialTargetId, onBack = onBack)
        return
    }
    if (section == RepoSection.Issues) {
        IssuesScreen(onBack = onBack, initialIssueNumber = initialTargetId?.toIntOrNull())
        return
    }
    if (section == RepoSection.Pulls) {
        PullRequestsParityScreen(onBack = onBack, initialPullNumber = initialTargetId?.toIntOrNull())
        return
    }
    val viewModel: RepositoryDetailViewModel = hiltViewModel()
    LaunchedEffect(section) { viewModel.select(section) }
    RepositoryDetailScreen(
        repository = repository,
        onBack = onBack,
        viewModel = viewModel,
        initialExpandedReleaseId = if (section == RepoSection.Releases) {
            initialTargetId?.toLongOrNull()
        } else null
    )
}

@HiltViewModel
class CommitReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: GitHubRepository
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repo: String = checkNotNull(savedStateHandle["repo"])
    var commit by mutableStateOf<JsonObject?>(null)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    private var loadedSha: String? = null

    fun load(sha: String) {
        if (loadedSha == sha) return
        loadedSha = sha
        loading = true
        error = null
        viewModelScope.launch {
            runCatching { repository.commit(owner, repo, sha) }
                .onSuccess { commit = it }
                .onFailure { error = it.message ?: "Commit could not be loaded from GitHub." }
            loading = false
        }
    }
}

@Composable
private fun CommitReaderScreen(
    sha: String,
    onBack: () -> Unit,
    viewModel: CommitReaderViewModel = hiltViewModel()
) {
    LaunchedEffect(sha) { viewModel.load(sha) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(onClick = onBack) { Text(tr("Back")) }
        Text(tr("Commit"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(sha, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        when {
            viewModel.loading -> Text(tr("Loading commit from GitHub…"))
            viewModel.error != null -> Text(viewModel.error.orEmpty(), color = MaterialTheme.colorScheme.error)
            else -> viewModel.commit?.let { commit ->
                val commitObj = commit["commit"]?.jsonObject
                val message = commitObj?.get("message")?.jsonPrimitive?.contentOrNull.orEmpty()
                val author = commitObj?.get("author")?.jsonObject
                val authorName = author?.get("name")?.jsonPrimitive?.contentOrNull
                val authorDate = author?.get("date")?.jsonPrimitive?.contentOrNull
                SelectionContainer {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodyLarge)
                        listOfNotNull(authorName, authorDate?.take(10)).takeIf { it.isNotEmpty() }?.let {
                            Text(it.joinToString(" · "), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        commit["stats"]?.jsonObject?.let { stats ->
                            Text(
                                "+${stats["additions"]?.jsonPrimitive?.contentOrNull ?: "0"} " +
                                    "−${stats["deletions"]?.jsonPrimitive?.contentOrNull ?: "0"}",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        commit["files"]?.jsonArray?.forEach { fileEl ->
                            val file = fileEl.jsonObject
                            Text(
                                file["filename"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                                fontWeight = FontWeight.SemiBold
                            )
                            file["patch"]?.jsonPrimitive?.contentOrNull?.let { patch ->
                                Text(patch, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}

@HiltViewModel
class CheckSuiteReaderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val repository: GitHubRepository
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repo: String = checkNotNull(savedStateHandle["repo"])
    var detail by mutableStateOf<String>("")
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var loading by mutableStateOf(false)
        private set
    private var loadedId: String? = null

    fun load(checkSuiteId: String) {
        if (loadedId == checkSuiteId) return
        loadedId = checkSuiteId
        loading = true
        error = null
        viewModelScope.launch {
            runCatching {
                val id = checkSuiteId.toLong()
                val suite = repository.checkSuite(owner, repo, id)
                val runs = runCatching {
                    repository.checkSuiteRuns(owner, repo, id)
                }.getOrDefault(emptyList())
                buildString {
                    listOf(
                        "Status" to suite["status"]
                            ?.jsonPrimitive?.contentOrNull,
                        "Conclusion" to suite["conclusion"]
                            ?.jsonPrimitive?.contentOrNull,
                        "Branch" to suite["head_branch"]
                            ?.jsonPrimitive?.contentOrNull,
                        "Commit" to suite["head_sha"]
                            ?.jsonPrimitive?.contentOrNull?.take(12)
                    ).forEach { (label, value) ->
                        if (!value.isNullOrBlank()) appendLine("$label: $value")
                    }
                    runs.forEach { run ->
                        appendLine()
                        appendLine(
                            "${run.name} · ${run.status}" +
                                (run.conclusion?.let { " · $it" } ?: "")
                        )
                    }
                }.trim()
            }.onSuccess { detail = it }
                .onFailure {
                    error = it.message
                        ?: "Checks could not be loaded from GitHub."
                }
            loading = false
        }
    }
}

@Composable
private fun CheckSuiteReaderScreen(
    checkSuiteId: String,
    onBack: () -> Unit,
    viewModel: CheckSuiteReaderViewModel = hiltViewModel()
) {
    LaunchedEffect(checkSuiteId) { viewModel.load(checkSuiteId) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Button(onClick = onBack) { Text(tr("Back")) }
        Text(
            tr("Checks"),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Text(
            "Check suite $checkSuiteId",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        when {
            viewModel.loading -> Text(tr("Loading checks from GitHub…"))
            viewModel.error != null -> Text(
                viewModel.error.orEmpty(),
                color = MaterialTheme.colorScheme.error
            )
            viewModel.detail.isNotBlank() -> SelectionContainer {
                Text(viewModel.detail, style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
