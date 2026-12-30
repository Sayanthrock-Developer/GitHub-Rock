package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import retrofit2.HttpException

data class ProjectBoardProject(
    val id: String,
    val title: String,
    val number: Int,
    val url: String?,
    val shortDescription: String?,
    val closed: Boolean
)

data class ProjectStatusOption(val id: String, val name: String)

data class ProjectBoardItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String?,
    val statusOptionId: String?,
    val statusName: String?
)

data class ProjectBoard(
    val project: ProjectBoardProject,
    val statusFieldId: String?,
    val statusOptions: List<ProjectStatusOption>,
    val items: List<ProjectBoardItem>,
    val totalCount: Int
)

data class RepositoryProjectsState(
    val loading: Boolean = true,
    val signedIn: Boolean = false,
    val projects: List<ProjectBoardProject> = emptyList(),
    val error: String? = null,
    val board: ProjectBoard? = null,
    val boardLoading: Boolean = false,
    val boardError: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val actionError: String? = null
)

internal data class IssueOrPullRequestRef(val owner: String, val repo: String, val number: Int)

/**
 * Accepts a plain number or "#12" for this repository, "owner/repo#12",
 * and a github.com issue/pull-request link. Anything else returns null so
 * the UI can explain the accepted forms instead of guessing.
 */
internal fun parseIssueOrPullRequestRef(
    input: String,
    defaultOwner: String,
    defaultRepo: String
): IssueOrPullRequestRef? {
    val text = input.trim()
        .removePrefix("https://github.com/")
        .removePrefix("http://github.com/")
        .removePrefix("www.github.com/")
        .trim('/')
    Regex("""^#?(\d+)$""").matchEntire(text)?.let { match ->
        val number = match.groupValues[1].toIntOrNull()?.takeIf { it > 0 } ?: return null
        return IssueOrPullRequestRef(defaultOwner, defaultRepo, number)
    }
    Regex("""^([\w.-]+)/([\w.-]+)#(\d+)$""").matchEntire(text)?.let { match ->
        val number = match.groupValues[3].toIntOrNull()?.takeIf { it > 0 } ?: return null
        return IssueOrPullRequestRef(match.groupValues[1], match.groupValues[2], number)
    }
    Regex("""^([\w.-]+)/([\w.-]+)/(?:issues|pull)/(\d+)(?:/.*)?$""")
        .matchEntire(text)?.let { match ->
            val number = match.groupValues[3].toIntOrNull()?.takeIf { it > 0 } ?: return null
            return IssueOrPullRequestRef(match.groupValues[1], match.groupValues[2], number)
        }
    return null
}

/** Honest, specific Projects error text; never hides a permission failure. */
internal fun projectErrorMessage(error: Throwable): String {
    val raw = error.message?.takeIf { it.isNotBlank() } ?: "unknown error"
    val lower = raw.lowercase()
    val httpCode = (error as? HttpException)?.code()
    return when {
        httpCode == 401 || "bad credentials" in lower ->
            "GitHub rejected the sign-in for Projects (HTTP 401). Sign in again and retry. " +
                "(GitHub said: $raw)"
        httpCode == 403 || "forbidden" in lower || "not accessible" in lower ||
            "insufficient" in lower || "permission" in lower || "scope" in lower ->
            "GitHub did not allow this Projects change. Board editing needs write access to " +
                "Projects: sign in again to grant the project permission. For the Sayanth Rock " +
                "Mobile GitHub App, the repository/organization Projects permission must be set " +
                "to write in the app settings and approved again. (GitHub said: $raw)"
        httpCode == 404 || "could not resolve" in lower || "not found" in lower ->
            "GitHub could not find that project, issue or pull request, or your sign-in cannot " +
                "see it. Check the number and the project access. (GitHub said: $raw)"
        else -> "Projects request failed: $raw"
    }
}

internal fun parseProjectList(data: JsonObject?): List<ProjectBoardProject> {
    val nodes = data?.get("repository")?.jsonObject
        ?.get("projectsV2")?.jsonObject
        ?.get("nodes")?.jsonArray ?: return emptyList()
    return nodes.mapNotNull { node ->
        val obj = runCatching { node.jsonObject }.getOrNull() ?: return@mapNotNull null
        parseProject(obj)
    }
}

private fun parseProject(obj: JsonObject): ProjectBoardProject? {
    val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
    val title = obj["title"]?.jsonPrimitive?.contentOrNull ?: return null
    return ProjectBoardProject(
        id = id,
        title = title,
        number = obj["number"]?.jsonPrimitive?.intOrNull ?: 0,
        url = obj["url"]?.jsonPrimitive?.contentOrNull,
        shortDescription = obj["shortDescription"]?.jsonPrimitive?.contentOrNull
            ?.takeIf { it.isNotBlank() },
        closed = obj["closed"]?.jsonPrimitive?.contentOrNull?.toBooleanStrictOrNull() == true
    )
}

internal fun parseProjectBoard(data: JsonObject?): ProjectBoard? {
    val node = data?.get("node")?.jsonObject ?: return null
    val project = parseProject(node) ?: return null

    val fields = node["fields"]?.jsonObject?.get("nodes")?.jsonArray.orEmpty()
        .mapNotNull { fieldNode ->
            val field = runCatching { fieldNode.jsonObject }.getOrNull()
                ?: return@mapNotNull null
            val fieldId = field["id"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val fieldName = field["name"]?.jsonPrimitive?.contentOrNull
                ?: return@mapNotNull null
            val options = field["options"]?.jsonArray.orEmpty().mapNotNull { optionNode ->
                val option = runCatching { optionNode.jsonObject }.getOrNull()
                    ?: return@mapNotNull null
                val optionId = option["id"]?.jsonPrimitive?.contentOrNull
                    ?: return@mapNotNull null
                val optionName = option["name"]?.jsonPrimitive?.contentOrNull
                    ?: return@mapNotNull null
                ProjectStatusOption(optionId, optionName)
            }
            Triple(fieldId, fieldName, options)
        }
    val statusField = fields.firstOrNull { it.second.equals("Status", ignoreCase = true) }

    val itemsObject = node["items"]?.jsonObject
    val totalCount = itemsObject?.get("totalCount")?.jsonPrimitive?.intOrNull ?: 0
    val items = itemsObject?.get("nodes")?.jsonArray.orEmpty().mapNotNull { itemNode ->
        val item = runCatching { itemNode.jsonObject }.getOrNull() ?: return@mapNotNull null
        val itemId = item["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
        val content = item["content"]?.let { runCatching { it.jsonObject }.getOrNull() }
        val typeName = content?.get("__typename")?.jsonPrimitive?.contentOrNull
        val title = content?.get("title")?.jsonPrimitive?.contentOrNull
            ?: "Unavailable item"
        val number = content?.get("number")?.jsonPrimitive?.intOrNull
        val repository = content?.get("repository")?.jsonObject
            ?.get("nameWithOwner")?.jsonPrimitive?.contentOrNull
        val state = content?.get("state")?.jsonPrimitive?.contentOrNull
        val subtitle = when (typeName) {
            "Issue" -> listOfNotNull(
                number?.let { "#$it" }, repository, "Issue", state
            ).joinToString(" · ")
            "PullRequest" -> listOfNotNull(
                number?.let { "#$it" }, repository, "Pull request", state
            ).joinToString(" · ")
            "DraftIssue" -> "Draft item"
            else -> item["type"]?.jsonPrimitive?.contentOrNull ?: "Project item"
        }
        val statusValue = item["fieldValues"]?.jsonObject?.get("nodes")?.jsonArray.orEmpty()
            .mapNotNull { valueNode -> runCatching { valueNode.jsonObject }.getOrNull() }
            .firstOrNull { value ->
                val valueFieldId = value["field"]?.jsonObject
                    ?.get("id")?.jsonPrimitive?.contentOrNull
                statusField != null && valueFieldId == statusField.first
            }
        ProjectBoardItem(
            id = itemId,
            title = title,
            subtitle = subtitle,
            url = content?.get("url")?.jsonPrimitive?.contentOrNull,
            statusOptionId = statusValue?.get("optionId")?.jsonPrimitive?.contentOrNull,
            statusName = statusValue?.get("name")?.jsonPrimitive?.contentOrNull
        )
    }
    return ProjectBoard(
        project = project,
        statusFieldId = statusField?.first,
        statusOptions = statusField?.third.orEmpty(),
        items = items,
        totalCount = totalCount
    )
}

/**
 * Real GitHub Projects (v2) for this repository through the GraphQL API:
 * list projects, open a board grouped by its Status field, move a card to
 * another status (or clear it), add an existing issue/pull request, and
 * create a draft item. Every change is a real GitHub mutation followed by
 * a board reload; permission failures are shown as GitHub reported them.
 */
@HiltViewModel
class RepositoryProjectsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val graphQlApi: GitHubGraphQlApi,
    private val tokenStore: TokenStore
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repoName: String = checkNotNull(savedStateHandle["repo"])
    private val _state = MutableStateFlow(RepositoryProjectsState())
    val state: StateFlow<RepositoryProjectsState> = _state.asStateFlow()
    private var started = false

    fun start() {
        if (started) return
        started = true
        loadProjects()
    }

    fun loadProjects() {
        val signedIn = !tokenStore.guestMode() && tokenStore.read() != null
        _state.update { it.copy(loading = signedIn, error = null, signedIn = signedIn) }
        if (!signedIn) return
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                val data = execute(
                    LIST_QUERY,
                    buildJsonObject {
                        put("owner", owner)
                        put("repo", repoName)
                    }
                )
                parseProjectList(data)
            }.onSuccess { projects ->
                _state.update { it.copy(loading = false, projects = projects) }
            }.onFailure { error ->
                _state.update { it.copy(loading = false, error = projectErrorMessage(error)) }
            }
        }
    }

    fun openProject(project: ProjectBoardProject) {
        _state.update {
            it.copy(boardLoading = true, boardError = null, message = null, actionError = null)
        }
        viewModelScope.launch {
            runCatchingPreservingCancellation { loadBoard(project.id) }
                .onSuccess { board ->
                    _state.update { it.copy(boardLoading = false, board = board) }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(boardLoading = false, boardError = projectErrorMessage(error))
                    }
                }
        }
    }

    fun closeBoard() {
        _state.update {
            it.copy(board = null, boardError = null, message = null, actionError = null)
        }
    }

    fun refreshBoard() {
        val projectId = _state.value.board?.project?.id ?: return
        _state.update { it.copy(boardLoading = true, boardError = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation { loadBoard(projectId) }
                .onSuccess { board ->
                    _state.update { it.copy(boardLoading = false, board = board) }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(boardLoading = false, boardError = projectErrorMessage(error))
                    }
                }
        }
    }

    /** Moves one card; a null option clears its Status value on GitHub. */
    fun changeStatus(item: ProjectBoardItem, option: ProjectStatusOption?) {
        val board = _state.value.board ?: return
        val fieldId = board.statusFieldId ?: return
        if (item.statusOptionId == option?.id) return
        runAction(
            successMessage = if (option == null) {
                "Status cleared for \"${item.title}\""
            } else {
                "\"${item.title}\" moved to ${option.name}"
            }
        ) {
            if (option == null) {
                execute(
                    CLEAR_STATUS_MUTATION,
                    buildJsonObject {
                        put("projectId", board.project.id)
                        put("itemId", item.id)
                        put("fieldId", fieldId)
                    }
                )
            } else {
                execute(
                    UPDATE_STATUS_MUTATION,
                    buildJsonObject {
                        put("projectId", board.project.id)
                        put("itemId", item.id)
                        put("fieldId", fieldId)
                        put("optionId", option.id)
                    }
                )
            }
            loadBoard(board.project.id)
        }
    }

    fun addIssueOrPullRequest(input: String) {
        val board = _state.value.board ?: return
        val ref = parseIssueOrPullRequestRef(input, owner, repoName)
        if (ref == null) {
            _state.update {
                it.copy(
                    actionError = "Enter an issue or pull request number for this repository " +
                        "(for example 12), owner/repo#12, or a github.com issue/pull-request link.",
                    message = null
                )
            }
            return
        }
        runAction(successMessage = "Added ${ref.owner}/${ref.repo}#${ref.number} to the board") {
            val data = execute(
                RESOLVE_CONTENT_QUERY,
                buildJsonObject {
                    put("owner", ref.owner)
                    put("repo", ref.repo)
                    put("number", ref.number)
                }
            )
            val content = data?.get("repository")?.jsonObject
                ?.get("issueOrPullRequest")?.jsonObject
            val contentId = content?.get("id")?.jsonPrimitive?.contentOrNull
                ?: throw IllegalStateException(
                    "GitHub could not find ${ref.owner}/${ref.repo}#${ref.number}."
                )
            execute(
                ADD_ITEM_MUTATION,
                buildJsonObject {
                    put("projectId", board.project.id)
                    put("contentId", contentId)
                }
            )
            loadBoard(board.project.id)
        }
    }

    fun createDraftItem(title: String, body: String) {
        val board = _state.value.board ?: return
        if (title.isBlank()) {
            _state.update {
                it.copy(actionError = "A draft item needs a title.", message = null)
            }
            return
        }
        runAction(successMessage = "Draft item created on the board") {
            execute(
                ADD_DRAFT_MUTATION,
                buildJsonObject {
                    put("projectId", board.project.id)
                    put("title", title.trim())
                    put("body", body.trim())
                }
            )
            loadBoard(board.project.id)
        }
    }

    private fun runAction(successMessage: String, action: suspend () -> ProjectBoard) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null, actionError = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation { action() }
                .onSuccess { board ->
                    _state.update {
                        it.copy(busy = false, board = board, message = successMessage)
                    }
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(busy = false, actionError = projectErrorMessage(error))
                    }
                }
        }
    }

    private suspend fun loadBoard(projectId: String): ProjectBoard {
        val data = execute(BOARD_QUERY, buildJsonObject { put("id", projectId) })
        return parseProjectBoard(data)
            ?: throw IllegalStateException("GitHub did not return this project board.")
    }

    private suspend fun execute(query: String, variables: JsonObject): JsonObject? {
        val response = graphQlApi.query(GraphQlRequest(query, variables))
        check(response.errors.isEmpty()) {
            response.errors.firstOrNull()?.message
                ?: "GitHub rejected the Projects request."
        }
        return response.data
    }

    private companion object {
        const val LIST_QUERY = """
            query(${'$'}owner: String!, ${'$'}repo: String!) {
              repository(owner: ${'$'}owner, name: ${'$'}repo) {
                projectsV2(first: 20, orderBy: {field: UPDATED_AT, direction: DESC}) {
                  nodes { id title number url shortDescription closed }
                }
              }
            }
        """
        const val BOARD_QUERY = """
            query(${'$'}id: ID!) {
              node(id: ${'$'}id) {
                ... on ProjectV2 {
                  id title number url shortDescription closed
                  fields(first: 20) {
                    nodes {
                      ... on ProjectV2SingleSelectField {
                        id name
                        options { id name }
                      }
                    }
                  }
                  items(first: 100) {
                    totalCount
                    nodes {
                      id type
                      content {
                        __typename
                        ... on Issue {
                          title number url state
                          repository { nameWithOwner }
                        }
                        ... on PullRequest {
                          title number url state
                          repository { nameWithOwner }
                        }
                        ... on DraftIssue { title body }
                      }
                      fieldValues(first: 20) {
                        nodes {
                          ... on ProjectV2ItemFieldSingleSelectValue {
                            name optionId
                            field {
                              ... on ProjectV2SingleSelectField { id name }
                            }
                          }
                        }
                      }
                    }
                  }
                }
              }
            }
        """
        const val RESOLVE_CONTENT_QUERY = """
            query(${'$'}owner: String!, ${'$'}repo: String!, ${'$'}number: Int!) {
              repository(owner: ${'$'}owner, name: ${'$'}repo) {
                issueOrPullRequest(number: ${'$'}number) {
                  __typename
                  ... on Issue { id }
                  ... on PullRequest { id }
                }
              }
            }
        """
        const val UPDATE_STATUS_MUTATION = """
            mutation(${'$'}projectId: ID!, ${'$'}itemId: ID!, ${'$'}fieldId: ID!, ${'$'}optionId: String!) {
              updateProjectV2ItemFieldValue(input: {
                projectId: ${'$'}projectId
                itemId: ${'$'}itemId
                fieldId: ${'$'}fieldId
                value: { singleSelectOptionId: ${'$'}optionId }
              }) { projectV2Item { id } }
            }
        """
        const val CLEAR_STATUS_MUTATION = """
            mutation(${'$'}projectId: ID!, ${'$'}itemId: ID!, ${'$'}fieldId: ID!) {
              clearProjectV2ItemFieldValue(input: {
                projectId: ${'$'}projectId
                itemId: ${'$'}itemId
                fieldId: ${'$'}fieldId
              }) { projectV2Item { id } }
            }
        """
        const val ADD_ITEM_MUTATION = """
            mutation(${'$'}projectId: ID!, ${'$'}contentId: ID!) {
              addProjectV2ItemById(input: {
                projectId: ${'$'}projectId
                contentId: ${'$'}contentId
              }) { item { id } }
            }
        """
        const val ADD_DRAFT_MUTATION = """
            mutation(${'$'}projectId: ID!, ${'$'}title: String!, ${'$'}body: String) {
              addProjectV2DraftIssue(input: {
                projectId: ${'$'}projectId
                title: ${'$'}title
                body: ${'$'}body
              }) { projectItem { id } }
            }
        """
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RepositoryProjectsSection(
    onOpenUrl: (String) -> Unit,
    viewModel: RepositoryProjectsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.start() }

    var addMode by rememberSaveable { mutableStateOf("existing") }
    var refInput by rememberSaveable { mutableStateOf("") }
    var draftTitle by rememberSaveable { mutableStateOf("") }
    var draftBody by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(state.message) {
        val message = state.message.orEmpty()
        if (message.startsWith("Added ") || message.startsWith("Draft item created")) {
            refInput = ""
            draftTitle = ""
            draftBody = ""
        }
    }

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("Projects"), style = MaterialTheme.typography.titleLarge)
            when {
                !state.signedIn -> {
                    Text(
                        tr("Sign in to load this repository's GitHub Projects in the app."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.loading -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        tr("Loading Projects from GitHub…"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.error != null -> {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::loadProjects) { Text(tr("Retry")) }
                }
                state.board == null && !state.boardLoading -> {
                    if (state.projects.isEmpty()) {
                        Text(
                            tr("No projects found for this repository."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            tr("Tap a project to open its board. Status changes, adding " +
                                "issues/pull requests and draft items are saved on GitHub."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                        state.projects.forEach { project ->
                            Column(
                                Modifier.fillMaxWidth()
                                    .clickable { viewModel.openProject(project) }
                                    .padding(vertical = RockSpacing.xs),
                                verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                            ) {
                                Text(
                                    "#${project.number} ${project.title}" +
                                        if (project.closed) " · Closed" else "",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                project.shortDescription?.let { description ->
                                    Text(
                                        description,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = viewModel::loadProjects) {
                        Text(tr("Refresh projects"))
                    }
                }
                else -> {
                    if (state.boardLoading) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                        Text(
                            tr("Loading board from GitHub…"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.boardError?.let { boardError ->
                        Text(boardError, color = MaterialTheme.colorScheme.error)
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            OutlinedButton(onClick = viewModel::refreshBoard) {
                                Text(tr("Retry"))
                            }
                            OutlinedButton(onClick = viewModel::closeBoard) {
                                Text(tr("Back to projects"))
                            }
                        }
                    }
                    state.board?.let { board ->
                        Text(
                            "#${board.project.number} ${board.project.title}",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            OutlinedButton(onClick = viewModel::closeBoard) {
                                Text(tr("Back to projects"))
                            }
                            OutlinedButton(
                                onClick = viewModel::refreshBoard,
                                enabled = !state.busy && !state.boardLoading
                            ) { Text(tr("Refresh board")) }
                            board.project.url?.let { url ->
                                OutlinedButton(onClick = { onOpenUrl(url) }) {
                                    Text(tr("Open on GitHub"))
                                }
                            }
                        }
                        if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                        state.message?.let { message ->
                            Text(message, color = MaterialTheme.colorScheme.primary)
                        }
                        state.actionError?.let { actionError ->
                            Text(actionError, color = MaterialTheme.colorScheme.error)
                        }

                        Text(
                            tr("Add item"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            FilterChip(
                                selected = addMode == "existing",
                                onClick = { addMode = "existing" },
                                label = { Text(tr("Issue / pull request")) }
                            )
                            FilterChip(
                                selected = addMode == "draft",
                                onClick = { addMode = "draft" },
                                label = { Text(tr("Draft item")) }
                            )
                        }
                        if (addMode == "existing") {
                            OutlinedTextField(
                                value = refInput,
                                onValueChange = { refInput = it },
                                label = { Text(tr("Issue/PR number, owner/repo#12, or link")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { viewModel.addIssueOrPullRequest(refInput) },
                                enabled = !state.busy && refInput.isNotBlank()
                            ) { Text(tr("Add to board")) }
                        } else {
                            OutlinedTextField(
                                value = draftTitle,
                                onValueChange = { draftTitle = it },
                                label = { Text(tr("Draft item title")) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = draftBody,
                                onValueChange = { draftBody = it },
                                label = { Text(tr("Draft item details (optional)")) },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { viewModel.createDraftItem(draftTitle, draftBody) },
                                enabled = !state.busy && draftTitle.isNotBlank()
                            ) { Text(tr("Create draft item")) }
                        }

                        if (board.statusFieldId == null) {
                            Text(
                                tr("This project has no Status field on GitHub, so cards " +
                                    "cannot be moved by status here. Adding items still works."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (board.totalCount > board.items.size) {
                            Text(
                                "Showing first ${board.items.size} of ${board.totalCount} items.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (board.items.isEmpty()) {
                            Text(
                                tr("No items on this board yet. Add an issue, pull " +
                                    "request or draft item above."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val columns: List<Pair<ProjectStatusOption?, String>> =
                            listOf(null to "No status") +
                                board.statusOptions.map { option -> option to option.name }
                        Row(
                            Modifier.fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                        ) {
                            columns.forEach { (option, columnTitle) ->
                                val columnItems = board.items.filter {
                                    it.statusOptionId == option?.id
                                }
                                Column(
                                    Modifier.width(248.dp)
                                        .background(
                                            MaterialTheme.colorScheme.surfaceContainerLow,
                                            RoundedCornerShape(RockRadius.md)
                                        )
                                        .padding(RockSpacing.sm),
                                    verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                                ) {
                                    Text(
                                        "$columnTitle · ${columnItems.size}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (columnItems.isEmpty()) {
                                        Text(
                                            tr("No cards"),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    columnItems.forEach { item ->
                                        Column(
                                            Modifier.fillMaxWidth()
                                                .background(
                                                    MaterialTheme.colorScheme.surface,
                                                    RoundedCornerShape(RockRadius.md)
                                                )
                                                .then(
                                                    if (item.url != null) {
                                                        Modifier.clickable {
                                                            onOpenUrl(item.url)
                                                        }
                                                    } else {
                                                        Modifier
                                                    }
                                                )
                                                .padding(RockSpacing.sm),
                                            verticalArrangement =
                                                Arrangement.spacedBy(RockSpacing.xxs)
                                        ) {
                                            Text(
                                                item.title,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                item.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color =
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            if (board.statusFieldId != null) {
                                                Text(
                                                    tr("Move to"),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme
                                                        .onSurfaceVariant
                                                )
                                                FlowRow(
                                                    horizontalArrangement =
                                                        Arrangement.spacedBy(RockSpacing.xxs)
                                                ) {
                                                    FilterChip(
                                                        selected = item.statusOptionId == null,
                                                        onClick = {
                                                            viewModel.changeStatus(item, null)
                                                        },
                                                        enabled = !state.busy,
                                                        label = { Text(tr("No status")) }
                                                    )
                                                    board.statusOptions.forEach { status ->
                                                        FilterChip(
                                                            selected =
                                                                item.statusOptionId == status.id,
                                                            onClick = {
                                                                viewModel.changeStatus(
                                                                    item,
                                                                    status
                                                                )
                                                            },
                                                            enabled = !state.busy,
                                                            label = { Text(status.name) }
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
                }
            }
        }
    }
}
