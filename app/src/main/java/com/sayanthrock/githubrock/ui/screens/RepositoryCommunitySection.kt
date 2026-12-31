package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class DiscussionPollOption(
    val id: String,
    val option: String,
    val totalVoteCount: Int,
    val viewerHasVoted: Boolean
)

data class DiscussionPoll(
    val question: String,
    val totalVoteCount: Int,
    val viewerCanVote: Boolean,
    val viewerHasVoted: Boolean,
    val options: List<DiscussionPollOption>
)

data class DiscussionCommentSummary(
    val id: String,
    val body: String,
    val author: String?,
    val isAnswer: Boolean,
    val viewerCanMarkAsAnswer: Boolean,
    val viewerCanUnmarkAsAnswer: Boolean
)

data class RepositoryDiscussion(
    val number: Int,
    val title: String,
    val url: String,
    val category: String?,
    val categoryIsAnswerable: Boolean = false,
    val author: String?,
    val commentCount: Int,
    val body: String = "",
    val updatedAt: String?,
    val isAnswered: Boolean = false,
    val poll: DiscussionPoll? = null,
    val comments: List<DiscussionCommentSummary> = emptyList()
)

/** GraphQL node IDs are opaque; only plain ID characters may be inlined. */
internal fun safeDiscussionNodeId(id: String): String? =
    id.trim().takeIf { it.isNotEmpty() && it.all { c -> c.isLetterOrDigit() || c in "_=-" } }

internal fun discussionPollVoteMutation(pollOptionId: String): String {
    val safeId = requireNotNull(safeDiscussionNodeId(pollOptionId)) {
        "This poll option cannot be voted on from the app. Refresh and try again."
    }
    return "mutation { addDiscussionPollVote(input: {pollOptionId: \"$safeId\"}) " +
        "{ pollOption { id totalVoteCount viewerHasVoted } } }"
}

internal fun discussionAnswerMutation(commentId: String, markAsAnswer: Boolean): String {
    val safeId = requireNotNull(safeDiscussionNodeId(commentId)) {
        "This comment cannot be marked from the app. Refresh and try again."
    }
    val field = if (markAsAnswer) {
        "markDiscussionCommentAsAnswer"
    } else {
        "unmarkDiscussionCommentAsAnswer"
    }
    return "mutation { $field(input: {id: \"$safeId\"}) { discussion { isAnswered } } }"
}

data class RepositoryDiscussionsState(
    val loading: Boolean = true,
    val enabled: Boolean? = null,
    val totalCount: Int = 0,
    val discussions: List<RepositoryDiscussion> = emptyList(),
    val error: String? = null,
    val signedIn: Boolean = false,
    val busyId: String? = null,
    val actionMessage: String? = null
)

/**
 * Real GitHub Discussions for this repository, read through the free
 * GraphQL API (Discussions have no REST list endpoint). Only shown as
 * connected when GitHub actually returns data: guest mode, a repository
 * with Discussions disabled, and API errors are each stated honestly.
 * Poll votes use addDiscussionPollVote and accepted answers use
 * markDiscussionCommentAsAnswer / unmarkDiscussionCommentAsAnswer; both
 * need write discussion permission (classic OAuth write:discussion, or
 * the GitHub App discussions:write permission). GitHub decides who may
 * vote or mark an answer (viewerCanVote / viewerCanMarkAsAnswer), and a
 * refusal is shown as GitHub's own error, never faked as success.
 */
@HiltViewModel
class RepositoryDiscussionsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val graphQlApi: GitHubGraphQlApi,
    private val tokenStore: TokenStore
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repoName: String = checkNotNull(savedStateHandle["repo"])
    private val _state = MutableStateFlow(RepositoryDiscussionsState())
    val state: StateFlow<RepositoryDiscussionsState> = _state.asStateFlow()
    private var started = false

    private var exactNumber: Int? = null
    fun start(initialDiscussionNumber: Int? = null) {
        exactNumber = initialDiscussionNumber
        if (started) return
        started = true
        load()
    }

    fun load() {
        val signedIn = !tokenStore.guestMode() && tokenStore.read() != null
        _state.update { it.copy(loading = signedIn, error = null, signedIn = signedIn) }
        if (!signedIn) return
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                val safeOwner = owner.replace("\"", "").replace("\\", "")
                val safeRepo = repoName.replace("\"", "").replace("\\", "")
                val exact = exactNumber?.let {
                    "exact: discussion(number: $it) { number title url body updatedAt isAnswered " +
                        "category { name isAnswerable } author { login } " +
                        "poll { question totalVoteCount viewerCanVote viewerHasVoted " +
                        "options(first: 10) { nodes { id option totalVoteCount viewerHasVoted } } } " +
                        "comments(first: 20) { totalCount nodes { id body isAnswer " +
                        "viewerCanMarkAsAnswer viewerCanUnmarkAsAnswer author { login } } } } "
                }.orEmpty()
                val query = "query { repository(owner: \"$safeOwner\", name: \"$safeRepo\") " +
                    "{ hasDiscussionsEnabled " + exact + "discussions(first: 20, " +
                    "orderBy: {field: UPDATED_AT, direction: DESC}) " +
                    "{ totalCount nodes { number title url body updatedAt isAnswered " +
                    "category { name isAnswerable } author { login } " +
                    "poll { question totalVoteCount viewerCanVote viewerHasVoted " +
                    "options(first: 10) { nodes { id option totalVoteCount viewerHasVoted } } } " +
                    "comments(first: 10) { totalCount nodes { id body isAnswer " +
                    "viewerCanMarkAsAnswer viewerCanUnmarkAsAnswer author { login } } } " +
                    "} } } }"
                val response = graphQlApi.query(GraphQlRequest(query))
                check(response.errors.isEmpty()) {
                    response.errors.firstOrNull()?.message
                        ?: "Discussions could not be loaded from GitHub."
                }
                parseDiscussions(response.data)
            }.onSuccess { parsed ->
                _state.update {
                    it.copy(
                        loading = false,
                        enabled = parsed.first,
                        totalCount = parsed.second,
                        discussions = parsed.third
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Discussions could not be loaded."
                    )
                }
            }
        }
    }

    fun votePoll(option: DiscussionPollOption) {
        runDiscussionMutation(
            busyId = option.id,
            mutation = runCatching { discussionPollVoteMutation(option.id) },
            successMessage = "Vote counted on GitHub."
        )
    }

    fun setAnswer(comment: DiscussionCommentSummary, markAsAnswer: Boolean) {
        runDiscussionMutation(
            busyId = comment.id,
            mutation = runCatching { discussionAnswerMutation(comment.id, markAsAnswer) },
            successMessage = if (markAsAnswer) {
                "Marked as the accepted answer on GitHub."
            } else {
                "Accepted answer removed on GitHub."
            }
        )
    }

    private fun runDiscussionMutation(
        busyId: String,
        mutation: Result<String>,
        successMessage: String
    ) {
        if (_state.value.busyId != null) return
        val query = mutation.getOrElse { error ->
            _state.update { it.copy(actionMessage = error.message) }
            return
        }
        _state.update { it.copy(busyId = busyId, actionMessage = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                val response = graphQlApi.query(GraphQlRequest(query))
                check(response.errors.isEmpty()) {
                    val githubMessage = response.errors.firstOrNull()?.message
                        ?: "GitHub did not allow this discussion change."
                    "$githubMessage If you signed in before discussion write " +
                        "permission was added, sign in again so GitHub can grant " +
                        "write:discussion (or discussions:write for the GitHub App)."
                }
            }.onSuccess {
                _state.update { it.copy(busyId = null, actionMessage = successMessage) }
                load()
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        busyId = null,
                        actionMessage = error.message
                            ?: "GitHub did not allow this discussion change."
                    )
                }
            }
        }
    }

    private fun parseDiscussions(
        data: JsonObject?
    ): Triple<Boolean?, Int, List<RepositoryDiscussion>> {
        val repository = data?.get("repository")?.jsonObject
            ?: return Triple(null, 0, emptyList())
        val enabled = repository["hasDiscussionsEnabled"]
            ?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull()
        val discussions = repository["discussions"]?.jsonObject
        val total = discussions?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0
        val nodes = discussions?.get("nodes")?.jsonArray ?: return Triple(enabled, total, emptyList())
        val parsed = nodes.mapNotNull { node ->
            val obj = runCatching { node.jsonObject }.getOrNull() ?: return@mapNotNull null
            val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val url = obj["url"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val comments = obj["comments"]?.jsonObject
            RepositoryDiscussion(
                number = obj["number"]?.jsonPrimitive?.intOrNull ?: 0,
                title = title,
                url = url,
                category = obj["category"]?.jsonObject?.get("name")
                    ?.jsonPrimitive?.contentOrNull,
                categoryIsAnswerable = obj["category"]?.jsonObject?.get("isAnswerable")
                    ?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                author = obj["author"]?.jsonObject?.get("login")
                    ?.jsonPrimitive?.contentOrNull,
                commentCount = comments?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0,
                body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                updatedAt = obj["updatedAt"]?.jsonPrimitive?.contentOrNull,
                isAnswered = obj["isAnswered"]?.jsonPrimitive?.contentOrNull
                    ?.toBooleanStrictOrNull() ?: false,
                poll = parsePoll(obj["poll"]?.let { runCatching { it.jsonObject }.getOrNull() }),
                comments = parseComments(comments)
            )
        }
        val exactObj = repository["exact"]?.let { runCatching { it.jsonObject }.getOrNull() }
        val exactParsed = exactObj?.let { obj ->
            val comments = obj["comments"]?.jsonObject
            RepositoryDiscussion(
                number = obj["number"]?.jsonPrimitive?.intOrNull ?: 0,
                title = obj["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                url = obj["url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                category = obj["category"]?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull,
                categoryIsAnswerable = obj["category"]?.jsonObject?.get("isAnswerable")?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                author = obj["author"]?.jsonObject?.get("login")?.jsonPrimitive?.contentOrNull,
                commentCount = comments?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0,
                body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                updatedAt = obj["updatedAt"]?.jsonPrimitive?.contentOrNull,
                isAnswered = obj["isAnswered"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                poll = parsePoll(obj["poll"]?.let { runCatching { it.jsonObject }.getOrNull() }),
                comments = parseComments(comments)
            )
        }
        val merged = if (exactParsed != null && parsed.none { it.number == exactParsed.number }) {
            listOf(exactParsed) + parsed
        } else parsed
        return Triple(enabled, total, merged)
    }

    private fun parsePoll(poll: JsonObject?): DiscussionPoll? {
        if (poll == null) return null
        val question = poll["question"]?.jsonPrimitive?.contentOrNull ?: return null
        val optionNodes = poll["options"]?.jsonObject?.get("nodes")?.jsonArray
            ?: return null
        val options = optionNodes.mapNotNull { node ->
            val obj = runCatching { node.jsonObject }.getOrNull() ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val option = obj["option"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            DiscussionPollOption(
                id = id,
                option = option,
                totalVoteCount = obj["totalVoteCount"]?.jsonPrimitive?.intOrNull ?: 0,
                viewerHasVoted = obj["viewerHasVoted"]?.jsonPrimitive?.contentOrNull
                    ?.toBooleanStrictOrNull() ?: false
            )
        }
        if (options.isEmpty()) return null
        return DiscussionPoll(
            question = question,
            totalVoteCount = poll["totalVoteCount"]?.jsonPrimitive?.intOrNull ?: 0,
            viewerCanVote = poll["viewerCanVote"]?.jsonPrimitive?.contentOrNull
                ?.toBooleanStrictOrNull() ?: false,
            viewerHasVoted = poll["viewerHasVoted"]?.jsonPrimitive?.contentOrNull
                ?.toBooleanStrictOrNull() ?: false,
            options = options
        )
    }

    private fun parseComments(comments: JsonObject?): List<DiscussionCommentSummary> {
        val nodes = comments?.get("nodes")?.jsonArray ?: return emptyList()
        return nodes.mapNotNull { node ->
            val obj = runCatching { node.jsonObject }.getOrNull() ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            DiscussionCommentSummary(
                id = id,
                body = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                author = obj["author"]?.jsonObject?.get("login")
                    ?.jsonPrimitive?.contentOrNull,
                isAnswer = obj["isAnswer"]?.jsonPrimitive?.contentOrNull
                    ?.toBooleanStrictOrNull() ?: false,
                viewerCanMarkAsAnswer = obj["viewerCanMarkAsAnswer"]?.jsonPrimitive
                    ?.contentOrNull?.toBooleanStrictOrNull() ?: false,
                viewerCanUnmarkAsAnswer = obj["viewerCanUnmarkAsAnswer"]?.jsonPrimitive
                    ?.contentOrNull?.toBooleanStrictOrNull() ?: false
            )
        }
    }
}

@Composable
fun RepositoryCommunitySection(
    onOpenUrl: (String) -> Unit,
    initialDiscussionNumber: Int? = null,
    viewModel: RepositoryDiscussionsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var expandedNumber by remember(initialDiscussionNumber) { mutableStateOf(initialDiscussionNumber) }
    LaunchedEffect(initialDiscussionNumber) { viewModel.start(initialDiscussionNumber) }

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("Discussions"), style = MaterialTheme.typography.titleLarge)
            when {
                !state.signedIn -> {
                    Text(
                        tr("Sign in to load this repository's GitHub Discussions in the app."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.loading -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        tr("Loading Discussions from GitHub…"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.error != null -> {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::load) { Text(tr("Retry")) }
                }
                state.enabled == false -> {
                    Text(
                        tr("Discussions are not enabled for this repository."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.discussions.isEmpty() -> {
                    Text(
                        tr("No discussions yet in this repository."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                else -> {
                    Text(
                        tr("Connected · ") + state.totalCount + tr(" discussions, newest activity first"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.actionMessage?.let { message ->
                        Text(tr(message), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    state.discussions.forEach { discussion ->
                      Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable { expandedNumber = if (expandedNumber == discussion.number) null else discussion.number },
                            verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                        ) {
                            Text(
                                "#${discussion.number} ${discussion.title}",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                listOfNotNull(
                                    discussion.category,
                                    discussion.author?.let { "@$it" },
                                    "${discussion.commentCount} comments",
                                    if (discussion.isAnswered) "Answered" else null,
                                    if (discussion.poll != null) "Poll" else null,
                                    discussion.updatedAt?.take(10)
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (expandedNumber == discussion.number) {
                            if (discussion.body.isNotBlank()) {
                                Text(discussion.body, style = MaterialTheme.typography.bodyMedium)
                            }
                            discussion.comments.forEach { comment ->
                                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                    comment.author?.let {
                                        Text("@$it", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Text(comment.body, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                            OutlinedButton(onClick = { onOpenUrl(discussion.url) }) {
                                Text(tr("Open on GitHub"))
                            }
                        }
                        if (discussion.poll != null || discussion.categoryIsAnswerable) {
                            val expanded = expandedNumber == discussion.number
                            OutlinedButton(
                                onClick = {
                                    expandedNumber = if (expanded) null else discussion.number
                                }
                            ) {
                                Text(tr(if (expanded) "Hide poll / answer" else "Poll / answer"))
                            }
                            if (expanded) {
                                DiscussionPollAndAnswer(
                                    discussion = discussion,
                                    busyId = state.busyId,
                                    onVote = viewModel::votePoll,
                                    onSetAnswer = viewModel::setAnswer
                                )
                            }
                        }
                      }
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscussionPollAndAnswer(
    discussion: RepositoryDiscussion,
    busyId: String?,
    onVote: (DiscussionPollOption) -> Unit,
    onSetAnswer: (DiscussionCommentSummary, Boolean) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        discussion.poll?.let { poll ->
            Text(poll.question, style = MaterialTheme.typography.titleSmall)
            Text(
                "${poll.totalVoteCount} votes" +
                    if (poll.viewerHasVoted) " \u00b7 You voted" else "",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            poll.options.forEach { option ->
                OutlinedButton(
                    onClick = { onVote(option) },
                    enabled = poll.viewerCanVote && !poll.viewerHasVoted && busyId == null,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        option.option + " \u00b7 ${option.totalVoteCount}" +
                            if (option.viewerHasVoted) " \u00b7 Your vote" else ""
                    )
                }
            }
            if (!poll.viewerCanVote && !poll.viewerHasVoted) {
                Text(
                    tr("GitHub does not allow your account to vote in this poll."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (discussion.categoryIsAnswerable) {
            Text(
                tr(
                    if (discussion.isAnswered) {
                        "Accepted answer chosen"
                    } else {
                        "No accepted answer yet"
                    }
                ),
                style = MaterialTheme.typography.titleSmall
            )
            if (discussion.comments.isEmpty()) {
                Text(
                    tr("No comments yet to mark as the answer."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            discussion.comments.forEach { comment ->
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    Text(
                        listOfNotNull(
                            comment.author?.let { "@$it" },
                            if (comment.isAnswer) "Accepted answer" else null
                        ).joinToString(" \u00b7 "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(comment.body.take(280), style = MaterialTheme.typography.bodyMedium)
                    when {
                        comment.isAnswer && comment.viewerCanUnmarkAsAnswer ->
                            OutlinedButton(
                                onClick = { onSetAnswer(comment, false) },
                                enabled = busyId == null
                            ) { Text(tr("Unmark as answer")) }
                        !comment.isAnswer && comment.viewerCanMarkAsAnswer ->
                            OutlinedButton(
                                onClick = { onSetAnswer(comment, true) },
                                enabled = busyId == null
                            ) { Text(tr("Mark as answer")) }
                    }
                }
            }
        }
    }
}
