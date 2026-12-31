package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.model.GitHubNotification
import com.sayanthrock.githubrock.core.model.target
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.repository.GitHubIssuesRepository
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class NotificationReaderState(
    val loading: Boolean = false,
    val detail: String = "",
    val error: String? = null
)

/**
 * Fetches the exact item a notification is about so tapping it shows what
 * it is, readable inside the app, instead of only opening the repository.
 */
@HiltViewModel
class NotificationReaderViewModel @Inject constructor(
    private val repository: GitHubRepository,
    private val issuesRepository: GitHubIssuesRepository,
    private val graphQlApi: GitHubGraphQlApi
) : ViewModel() {
    private val _state = MutableStateFlow(NotificationReaderState())
    val state: StateFlow<NotificationReaderState> = _state.asStateFlow()
    private var loadedId: String? = null

    fun load(notification: GitHubNotification) {
        if (loadedId == notification.id) return
        loadedId = notification.id
        _state.update { NotificationReaderState(loading = true) }
        viewModelScope.launch {
            runCatching { detailText(notification) }
                .onSuccess { text ->
                    _state.update { NotificationReaderState(detail = text) }
                }
                .onFailure { error ->
                    _state.update {
                        NotificationReaderState(
                            error = error.message
                                ?: "This item could not be loaded from GitHub."
                        )
                    }
                }
        }
    }

    private suspend fun detailText(notification: GitHubNotification): String {
        val owner = notification.repository.owner.login.trim()
        val repo = notification.repository.name.trim()
        val target = notification.target()
        val targetId = target.targetId
        if (owner.isBlank() || repo.isBlank() || targetId.isNullOrBlank()) {
            return "Open the full item below to read it in the app."
        }
        return when (target.section) {
            "issues" -> {
                val number = targetId.toInt()
                val issue = issuesRepository.issue(owner, repo, number)
                val comments = runCatching {
                    issuesRepository.comments(owner, repo, number)
                }.getOrDefault(emptyList())
                buildString {
                    appendLine("Issue #$number · ${issue.state} · @${issue.user.login}")
                    issue.body?.takeIf(String::isNotBlank)?.let {
                        appendLine()
                        appendLine(it)
                    }
                    comments.takeLast(5).forEach { comment ->
                        appendLine()
                        appendLine("@${comment.user.login}:")
                        appendLine(comment.body)
                    }
                }.trim()
            }
            "pulls" -> {
                val number = targetId.toInt()
                val pull = repository.pullDetail(owner, repo, number)
                val comments = runCatching {
                    repository.issueComments(owner, repo, number)
                }.getOrDefault(emptyList())
                buildString {
                    appendLine(
                        "Pull request #$number · " +
                            (if (pull.merged) "merged" else pull.state) +
                            " · @${pull.user.login} · " +
                            "${pull.head.ref} → ${pull.base.ref}"
                    )
                    appendLine(
                        "${pull.changedFiles} files · " +
                            "+${pull.additions} −${pull.deletions}"
                    )
                    pull.body?.takeIf(String::isNotBlank)?.let {
                        appendLine()
                        appendLine(it)
                    }
                    comments.takeLast(5).forEach { comment ->
                        appendLine()
                        appendLine("@${comment.user.login}:")
                        appendLine(comment.body)
                    }
                }.trim()
            }
            "releases" -> {
                val release = repository.releaseById(owner, repo, targetId.toLong())
                buildString {
                    appendLine(
                        "Release ${release.name ?: release.tagName} · ${release.tagName}"
                    )
                    release.publishedAt?.let { appendLine("Published ${it.take(10)}") }
                    release.body?.takeIf(String::isNotBlank)?.let {
                        appendLine()
                        appendLine(it)
                    }
                    if (release.assets.isNotEmpty()) {
                        appendLine()
                        appendLine(
                            "Files: " + release.assets.joinToString(", ") { it.name }
                        )
                    }
                }.trim()
            }
            "commits" -> {
                val commit = repository.commit(owner, repo, targetId)
                val commitObj = commit["commit"]?.jsonObject
                val message = commitObj?.get("message")
                    ?.jsonPrimitive?.contentOrNull.orEmpty()
                val author = commitObj?.get("author")?.jsonObject
                val authorName = author?.get("name")?.jsonPrimitive?.contentOrNull
                val authorDate = author?.get("date")?.jsonPrimitive?.contentOrNull
                buildString {
                    appendLine("Commit ${targetId.take(12)}")
                    listOfNotNull(authorName, authorDate?.take(10))
                        .takeIf { it.isNotEmpty() }
                        ?.let { appendLine(it.joinToString(" · ")) }
                    if (message.isNotBlank()) {
                        appendLine()
                        appendLine(message)
                    }
                    commit["files"]?.jsonArray?.forEach { fileEl ->
                        val file = fileEl.jsonObject
                        appendLine()
                        appendLine(
                            file["filename"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        )
                        file["patch"]?.jsonPrimitive?.contentOrNull?.let {
                            appendLine(it)
                        }
                    }
                }.trim()
            }
            "discussions" -> discussionText(owner, repo, targetId.toInt())
            "actions" -> {
                val suiteId = targetId.toLong()
                val suite = repository.checkSuite(owner, repo, suiteId)
                val runs = runCatching {
                    repository.checkSuiteRuns(owner, repo, suiteId)
                }.getOrDefault(emptyList())
                buildString {
                    appendLine("Check suite $suiteId")
                    listOf(
                        "Status" to suite["status"]?.jsonPrimitive?.contentOrNull,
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
            }
            else -> "Open the full item below to read it in the app."
        }
    }

    private suspend fun discussionText(owner: String, repo: String, number: Int): String {
        val safeOwner = owner.replace("\"", "").replace("\\", "")
        val safeRepo = repo.replace("\"", "").replace("\\", "")
        val query = "query { repository(owner: \"$safeOwner\", name: \"$safeRepo\") " +
            "{ discussion(number: $number) { number title body updatedAt isAnswered " +
            "category { name } author { login } " +
            "comments(first: 20) { nodes { body author { login } } } } } }"
        val response = graphQlApi.query(GraphQlRequest(query))
        check(response.errors.isEmpty()) {
            response.errors.firstOrNull()?.message
                ?: "Discussion could not be loaded from GitHub."
        }
        val discussion = response.data?.get("repository")?.jsonObject
            ?.get("discussion")?.jsonObject
            ?: return "Discussion #$number could not be found on GitHub."
        return buildString {
            appendLine(
                "Discussion #$number" +
                    (discussion["category"]?.jsonObject?.get("name")
                        ?.jsonPrimitive?.contentOrNull?.let { " · $it" } ?: "") +
                    (discussion["author"]?.jsonObject?.get("login")
                        ?.jsonPrimitive?.contentOrNull?.let { " · @$it" } ?: "")
            )
            discussion["body"]?.jsonPrimitive?.contentOrNull
                ?.takeIf(String::isNotBlank)?.let {
                    appendLine()
                    appendLine(it)
                }
            discussion["comments"]?.jsonObject?.get("nodes")?.jsonArray
                ?.takeLast(5)?.forEach { node ->
                    val comment = node.jsonObject
                    appendLine()
                    appendLine(
                        "@" + (comment["author"]?.jsonObject?.get("login")
                            ?.jsonPrimitive?.contentOrNull ?: "unknown") + ":"
                    )
                    appendLine(
                        comment["body"]?.jsonPrimitive?.contentOrNull.orEmpty()
                    )
                }
        }.trim()
    }
}

/** Readable exact-item view shown when a notification is tapped. */
@Composable
fun NotificationReaderDialog(
    notification: GitHubNotification,
    onDismiss: () -> Unit,
    onOpenFullItem: () -> Unit,
    onCopy: (String) -> Unit,
    onOpenBrowser: () -> Unit,
    viewModel: NotificationReaderViewModel = hiltViewModel()
) {
    LaunchedEffect(notification.id) { viewModel.load(notification) }
    val state by viewModel.state.collectAsState()
    val target = notification.target()
    val fullLabel = when (target.section) {
        "issues" -> "Open issue"
        "pulls" -> "Open pull request"
        "releases" -> "Open release"
        "discussions" -> "Open discussion"
        "commits" -> "Open commit"
        "actions" -> "Open checks"
        else -> "Open repository"
    }
    val copyText = buildString {
        appendLine(notification.subject.title)
        appendLine("Repository: ${notification.repository.fullName}")
        appendLine("Type: ${notification.subject.type.replace('_', ' ')}")
        appendLine("Reason: ${notification.reason.replace('_', ' ')}")
        appendLine("Updated: ${notification.updatedAt.take(19).replace('T', ' ')}")
        if (state.detail.isNotBlank()) {
            appendLine()
            append(state.detail)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    notification.subject.type.replace('_', ' '),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    notification.subject.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    notification.repository.fullName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            SelectionContainer {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Reason: ${notification.reason.replace('_', ' ')}\n" +
                            "Updated: " +
                            "${notification.updatedAt.take(19).replace('T', ' ')}\n" +
                            "State: ${if (notification.unread) "Unread" else "Read"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    when {
                        state.loading -> Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator()
                            Text(tr("Loading this item from GitHub…"))
                        }
                        state.error != null -> Text(
                            state.error.orEmpty(),
                            color = MaterialTheme.colorScheme.error
                        )
                        state.detail.isNotBlank() -> Text(
                            state.detail,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onOpenFullItem) { Text(tr(fullLabel)) }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                OutlinedButton(onClick = { onCopy(copyText) }) {
                    Text(tr("Copy"))
                }
                TextButton(onClick = onOpenBrowser) { Text(tr("Browser")) }
                TextButton(onClick = onDismiss) { Text(tr("Close")) }
            }
        }
    )
}
