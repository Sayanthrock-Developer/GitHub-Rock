package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import coil3.compose.AsyncImage
import com.sayanthrock.githubrock.core.network.GitHubGraphQlApi
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.core.network.GraphQlRequest
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.IOException
import java.net.URLEncoder
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import retrofit2.HttpException

/**
 * Code history, branch compare and blame — the three code-reading tools
 * GitHub itself offers on a file/branch, brought inside the app.
 *
 * Behaviour only (no other client's code): history and compare use the
 * real REST endpoints (`GET /commits`, `GET /compare/{base}...{head}`),
 * blame uses the GraphQL `blame` field on the blob. Nothing is faked:
 * every number shown comes from GitHub, and refusals are shown honestly.
 */

data class CodeCommit(
    val sha: String,
    val headline: String,
    val authorName: String,
    val authorLogin: String?,
    val authorAvatarUrl: String?,
    val dateIso: String?
) {
    val shortSha: String get() = sha.take(7)
}

data class CompareFileChange(
    val filename: String,
    val status: String,
    val additions: Int,
    val deletions: Int,
    val patch: String?
)

data class BranchCompareResult(
    val status: String,
    val aheadBy: Int,
    val behindBy: Int,
    val totalCommits: Int,
    val commits: List<CodeCommit>,
    val files: List<CompareFileChange>
)

data class BlameRange(
    val startingLine: Int,
    val endingLine: Int,
    val commitSha: String,
    val headline: String,
    val authorName: String,
    val authorLogin: String?,
    val authorAvatarUrl: String?,
    val dateIso: String?
) {
    val shortSha: String get() = commitSha.take(7)
}

/** Pure parsing/validation, unit-tested without the network. */
object CodeHistoryLogic {

    fun parseCommit(json: JsonObject): CodeCommit? {
        val sha = json.str("sha") ?: return null
        val commit = json.obj("commit")
        val author = commit?.obj("author")
        val user = json.obj("author")
        val message = commit?.str("message").orEmpty()
        return CodeCommit(
            sha = sha,
            headline = message.lineSequence().firstOrNull()?.trim().orEmpty()
                .ifBlank { "(no commit message)" },
            authorName = author?.str("name") ?: user?.str("login") ?: "Unknown",
            authorLogin = user?.str("login"),
            authorAvatarUrl = user?.str("avatar_url"),
            dateIso = author?.str("date") ?: commit?.obj("committer")?.str("date")
        )
    }

    fun parseCommits(json: List<JsonObject>): List<CodeCommit> =
        json.mapNotNull(::parseCommit)

    fun parseCompare(json: JsonObject): BranchCompareResult = BranchCompareResult(
        status = json.str("status") ?: "unknown",
        aheadBy = json.int("ahead_by"),
        behindBy = json.int("behind_by"),
        totalCommits = json.int("total_commits"),
        commits = (json["commits"] as? JsonArray)
            ?.mapNotNull { (it as? JsonObject)?.let(::parseCommit) }.orEmpty(),
        files = (json["files"] as? JsonArray)
            ?.mapNotNull { element ->
                val file = element as? JsonObject ?: return@mapNotNull null
                val filename = file.str("filename") ?: return@mapNotNull null
                CompareFileChange(
                    filename = filename,
                    status = file.str("status") ?: "modified",
                    additions = file.int("additions"),
                    deletions = file.int("deletions"),
                    patch = file.str("patch")
                )
            }.orEmpty()
    )

    fun parseBlame(data: JsonObject?): List<BlameRange> {
        val ranges = data?.obj("repository")?.obj("object")?.obj("blame")
            ?.get("ranges") as? JsonArray ?: return emptyList()
        return ranges.mapNotNull { element ->
            val range = element as? JsonObject ?: return@mapNotNull null
            val commit = range.obj("commit") ?: return@mapNotNull null
            val sha = commit.str("oid") ?: return@mapNotNull null
            val author = commit.obj("author")
            val user = author?.obj("user")
            BlameRange(
                startingLine = range.int("startingLine"),
                endingLine = range.int("endingLine"),
                commitSha = sha,
                headline = commit.str("messageHeadline").orEmpty()
                    .ifBlank { "(no commit message)" },
                authorName = author?.str("name") ?: user?.str("login") ?: "Unknown",
                authorLogin = user?.str("login"),
                authorAvatarUrl = user?.str("avatarUrl"),
                dateIso = commit.str("committedDate")
            )
        }.sortedBy { it.startingLine }
    }

    /**
     * A ref the compare endpoint can take: branch, tag or SHA. Spaces and
     * the range operators themselves would corrupt `base...head`, so they
     * are rejected here instead of sent to GitHub as a broken request.
     */
    fun isValidRef(ref: String): Boolean {
        val value = ref.trim()
        return value.isNotEmpty() && value.length <= 255 &&
            value.none { it.isWhitespace() || it == '~' || it == '^' || it == ':' ||
                it == '?' || it == '*' || it == '[' || it == '\\' } &&
            !value.contains("..") && !value.startsWith("/") && !value.endsWith("/") &&
            !value.endsWith(".lock")
    }

    /** `base...head` with each side URL-encoded for the path segment. */
    fun compareBaseHead(base: String, head: String): String =
        "${encodeRef(base.trim())}...${encodeRef(head.trim())}"

    private fun encodeRef(ref: String): String =
        URLEncoder.encode(ref, Charsets.UTF_8.name())
            .replace("+", "%20")
            .replace("%2F", "/")

    /** GraphQL variables for blame; the expression is `ref:path`. */
    fun blameVariables(owner: String, repo: String, ref: String, path: String): JsonObject =
        buildJsonObject {
            put("owner", owner)
            put("name", repo)
            put("expression", "${ref.trim()}:${path.trim('/')}")
        }

    const val BLAME_QUERY: String =
        "query(\$owner: String!, \$name: String!, \$expression: String!) { " +
            "repository(owner: \$owner, name: \$name) { " +
            "object(expression: \$expression) { ... on Blob { " +
            "blame { ranges { startingLine endingLine commit { oid messageHeadline committedDate " +
            "author { name user { login avatarUrl } } } } } } } } }"

    private fun JsonObject.str(key: String): String? =
        this[key]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }

    private fun JsonObject.int(key: String): Int =
        this[key]?.jsonPrimitive?.intOrNull ?: 0

    private fun JsonObject.obj(key: String): JsonObject? =
        runCatching { this[key]?.jsonObject }.getOrNull()
}

enum class CodeToolTab(val title: String) {
    History("History"),
    Compare("Compare"),
    Blame("Blame")
}

data class CodeHistoryState(
    val tab: CodeToolTab = CodeToolTab.History,
    val loading: Boolean = false,
    val error: String? = null,
    val commits: List<CodeCommit> = emptyList(),
    val historyPage: Int = 1,
    val historyHasMore: Boolean = false,
    val branches: List<String> = emptyList(),
    val compare: BranchCompareResult? = null,
    val blame: List<BlameRange> = emptyList(),
    val blameLoaded: Boolean = false
)

@HiltViewModel
class CodeHistoryViewModel @Inject constructor(
    private val api: GitHubRestApi,
    private val graphQlApi: GitHubGraphQlApi
) : ViewModel() {
    private val _state = MutableStateFlow(CodeHistoryState())
    val state: StateFlow<CodeHistoryState> = _state.asStateFlow()

    private var owner = ""
    private var repo = ""
    private var branch = "main"
    private var path: String? = null
    private var startedKey: String? = null

    fun start(owner: String, repo: String, branch: String, path: String?, tab: CodeToolTab) {
        val key = "$owner/$repo@$branch/${path.orEmpty()}"
        this.owner = owner
        this.repo = repo
        this.branch = branch.ifBlank { "main" }
        this.path = path?.takeIf { it.isNotBlank() }
        if (startedKey == key) {
            _state.update { it.copy(tab = tab) }
            return
        }
        startedKey = key
        _state.value = CodeHistoryState(tab = tab)
        loadHistory(page = 1, append = false)
        loadBranches()
        if (tab == CodeToolTab.Blame) loadBlame()
    }

    fun selectTab(tab: CodeToolTab) {
        _state.update { it.copy(tab = tab, error = null) }
        if (tab == CodeToolTab.Blame && !_state.value.blameLoaded) loadBlame()
    }

    fun loadMoreHistory() {
        val current = _state.value
        if (current.loading || !current.historyHasMore) return
        loadHistory(page = current.historyPage + 1, append = true)
    }

    private fun loadHistory(page: Int, append: Boolean) = viewModelScope.launch {
        _state.update { it.copy(loading = true, error = null) }
        try {
            val raw = api.repositoryCommits(
                owner, repo,
                sha = branch,
                path = path,
                perPage = PAGE_SIZE,
                page = page
            )
            val parsed = CodeHistoryLogic.parseCommits(raw)
            _state.update { current ->
                current.copy(
                    loading = false,
                    commits = if (append) {
                        (current.commits + parsed).distinctBy { it.sha }
                    } else {
                        parsed
                    },
                    historyPage = page,
                    historyHasMore = raw.size >= PAGE_SIZE
                )
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Throwable) {
            _state.update { it.copy(loading = false, error = friendlyError(error, "history")) }
        }
    }

    private fun loadBranches() = viewModelScope.launch {
        runCatching { api.branches(owner, repo) }
            .onSuccess { branches ->
                _state.update { it.copy(branches = branches.map { branch -> branch.name }) }
            }
    }

    fun compare(base: String, head: String) {
        val cleanBase = base.trim()
        val cleanHead = head.trim()
        when {
            !CodeHistoryLogic.isValidRef(cleanBase) || !CodeHistoryLogic.isValidRef(cleanHead) ->
                _state.update { it.copy(error = "Enter two valid branch names, tags or commit SHAs.") }
            cleanBase == cleanHead ->
                _state.update { it.copy(error = "Choose two different refs to compare.") }
            else -> viewModelScope.launch {
                _state.update { it.copy(loading = true, error = null, compare = null) }
                try {
                    val raw = api.compareCommits(
                        owner, repo,
                        CodeHistoryLogic.compareBaseHead(cleanBase, cleanHead)
                    )
                    _state.update {
                        it.copy(loading = false, compare = CodeHistoryLogic.parseCompare(raw))
                    }
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Throwable) {
                    _state.update {
                        it.copy(loading = false, error = friendlyError(error, "compare"))
                    }
                }
            }
        }
    }

    fun loadBlame() {
        val filePath = path
        if (filePath == null) {
            _state.update {
                it.copy(
                    blameLoaded = true,
                    error = "Open a file first, then blame shows who changed each line."
                )
            }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(loading = true, error = null) }
            try {
                val response = graphQlApi.query(
                    GraphQlRequest(
                        CodeHistoryLogic.BLAME_QUERY,
                        CodeHistoryLogic.blameVariables(owner, repo, branch, filePath)
                    )
                )
                val graphError = response.errors.firstOrNull()?.message
                val ranges = CodeHistoryLogic.parseBlame(response.data)
                _state.update {
                    it.copy(
                        loading = false,
                        blame = ranges,
                        blameLoaded = true,
                        error = when {
                            ranges.isNotEmpty() -> null
                            graphError != null -> graphError
                            else -> "GitHub returned no blame for this file on $branch."
                        }
                    )
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Throwable) {
                _state.update {
                    it.copy(
                        loading = false,
                        blameLoaded = true,
                        error = friendlyError(error, "blame")
                    )
                }
            }
        }
    }

    private fun friendlyError(error: Throwable, what: String): String = when (error) {
        is HttpException -> when (error.code()) {
            401 -> "Sign in again, then open $what."
            403 -> "GitHub refused this $what request (rate limit or no access)."
            404 -> "Not found on GitHub. Check the branch or file still exists."
            422 -> "GitHub could not compare those refs. Check both names."
            else -> "GitHub returned ${error.code()} for $what. Try again."
        }
        is IOException -> "No connection. Check the network and try again."
        else -> error.message ?: "Could not load $what. Try again."
    }

    private companion object {
        const val PAGE_SIZE = 30
    }
}

/**
 * Full-screen code tools for one repository (and optionally one file):
 * commit history, branch compare and blame, all read live from GitHub.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CodeHistoryCompareBlameDialog(
    owner: String,
    repo: String,
    branch: String,
    path: String?,
    initialTab: CodeToolTab,
    onDismiss: () -> Unit,
    viewModel: CodeHistoryViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var baseRef by rememberSaveable(owner, repo, branch) { mutableStateOf(branch) }
    var headRef by rememberSaveable(owner, repo) { mutableStateOf("") }
    var expandedPatch by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(owner, repo, branch, path, initialTab) {
        viewModel.start(owner, repo, branch, path, initialTab)
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(Modifier.fillMaxSize()) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                tr(path?.substringAfterLast('/') ?: "Code history"),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "$owner/$repo • $branch" +
                                    (path?.let { " • $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = tr("Close"))
                        }
                    }
                )
                Row(
                    Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = RockSpacing.screen, vertical = RockSpacing.xxs),
                    horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                ) {
                    CodeToolTab.entries.forEach { tab ->
                        FilterChip(
                            selected = state.tab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            label = { Text(tr(tab.title)) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                if (state.loading) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(RockSpacing.md),
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Text(tr("Loading from GitHub…"))
                    }
                }
                state.error?.let { message ->
                    Text(
                        message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(horizontal = RockSpacing.screen, vertical = RockSpacing.xs)
                    )
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = RockSpacing.screen,
                        end = RockSpacing.screen,
                        top = RockSpacing.xs,
                        bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current
                    ),
                    verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                ) {
                    when (state.tab) {
                        CodeToolTab.History -> {
                            if (!state.loading && state.commits.isEmpty() && state.error == null) {
                                item { EmptyNote(tr("No commits found for this branch or file.")) }
                            }
                            items(state.commits, key = { it.sha }) { commit ->
                                CommitCard(commit)
                            }
                            if (state.historyHasMore) {
                                item {
                                    OutlinedButton(
                                        onClick = viewModel::loadMoreHistory,
                                        enabled = !state.loading,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) { Text(tr("Load older commits")) }
                                }
                            }
                        }
                        CodeToolTab.Compare -> {
                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                                    Text(
                                        tr("Compare two branches, tags or commit SHAs. GitHub shows how far ahead or behind they are, the commits between them and every changed file."),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = baseRef,
                                        onValueChange = { baseRef = it },
                                        label = { Text(tr("Base")) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    OutlinedTextField(
                                        value = headRef,
                                        onValueChange = { headRef = it },
                                        label = { Text(tr("Compare with (head)")) },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (state.branches.isNotEmpty()) {
                                        Text(
                                            tr("Branches — tap to fill the head field:"),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                                        ) {
                                            state.branches.forEach { name ->
                                                FilterChip(
                                                    selected = headRef == name,
                                                    onClick = { headRef = name },
                                                    label = { Text(name) },
                                                    modifier = Modifier.heightIn(min = 48.dp)
                                                )
                                            }
                                        }
                                    }
                                    Button(
                                        onClick = { viewModel.compare(baseRef, headRef) },
                                        enabled = !state.loading,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                    ) { Text(tr("Compare")) }
                                }
                            }
                            state.compare?.let { result ->
                                item {
                                    CodeCard {
                                        Text(
                                            "${result.status.replaceFirstChar { it.uppercase() }} • " +
                                                "${result.aheadBy} ahead • ${result.behindBy} behind • " +
                                                "${result.totalCommits} commits • ${result.files.size} files changed",
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            "+${result.files.sumOf { it.additions }} " +
                                                "−${result.files.sumOf { it.deletions }} lines",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                items(result.commits, key = { "compare-${it.sha}" }) { commit ->
                                    CommitCard(commit)
                                }
                                items(result.files, key = { "file-${it.filename}" }) { file ->
                                    CodeCard {
                                        Text(
                                            file.filename,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            "${file.status} • +${file.additions} −${file.deletions}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (file.patch != null) {
                                            TextButton(
                                                onClick = {
                                                    expandedPatch =
                                                        if (expandedPatch == file.filename) null
                                                        else file.filename
                                                },
                                                modifier = Modifier.heightIn(min = 48.dp)
                                            ) {
                                                Text(
                                                    tr(
                                                        if (expandedPatch == file.filename) {
                                                            "Hide diff"
                                                        } else {
                                                            "Show diff"
                                                        }
                                                    )
                                                )
                                            }
                                            if (expandedPatch == file.filename) {
                                                Text(
                                                    file.patch,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontFamily = FontFamily.Monospace
                                                )
                                            }
                                        } else {
                                            Text(
                                                tr("GitHub did not include a diff for this file (binary or too large)."),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        CodeToolTab.Blame -> {
                            if (path == null) {
                                item {
                                    EmptyNote(
                                        tr("Blame works per file. Close this, open a file in Code, then tap Blame on it.")
                                    )
                                }
                            } else if (!state.loading && state.blame.isEmpty() && state.error == null) {
                                item { EmptyNote(tr("No blame ranges returned for this file.")) }
                            }
                            items(
                                state.blame,
                                key = { "${it.startingLine}-${it.commitSha}" }
                            ) { range ->
                                CodeCard {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AuthorAvatar(range.authorAvatarUrl, range.authorName)
                                        Column(Modifier.weight(1f)) {
                                            Text(
                                                if (range.startingLine == range.endingLine) {
                                                    "Line ${range.startingLine}"
                                                } else {
                                                    "Lines ${range.startingLine}–${range.endingLine}"
                                                },
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                range.headline,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${range.authorLogin?.let { "@$it" } ?: range.authorName}" +
                                                    " • ${range.shortSha}" +
                                                    (range.dateIso?.let { " • ${it.take(10)}" } ?: ""),
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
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

@Composable
private fun CodeCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.md),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f)
        )
    ) {
        Column(
            Modifier.padding(RockSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
        ) { content() }
    }
}

@Composable
private fun EmptyNote(text: String) {
    CodeCard {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun AuthorAvatar(url: String?, name: String) {
    if (url.isNullOrBlank()) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    name.firstOrNull()?.uppercase() ?: "?",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    } else {
        AsyncImage(
            model = url,
            contentDescription = name,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
        )
    }
}

@Composable
private fun CommitCard(commit: CodeCommit) {
    CodeCard {
        Row(
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AuthorAvatar(commit.authorAvatarUrl, commit.authorName)
            Column(Modifier.weight(1f)) {
                Text(
                    commit.headline,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    "${commit.authorLogin?.let { "@$it" } ?: commit.authorName}" +
                        " • ${commit.shortSha}" +
                        (commit.dateIso?.let { " • ${it.take(10)}" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
