package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.repository.DownloadEnqueueResult
import com.sayanthrock.githubrock.data.repository.DownloadRepository
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.RockSkeletonList
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import retrofit2.HttpException

data class GistFileSummary(
    val filename: String,
    val language: String? = null,
    val size: Long? = null,
    val content: String? = null,
    val truncated: Boolean = false,
    val rawUrl: String = ""
)

data class GistSummary(
    val id: String,
    val description: String,
    val public: Boolean,
    val htmlUrl: String,
    val updatedAt: String,
    val files: List<GistFileSummary>,
    val ownerLogin: String = ""
)

data class GistComment(
    val id: Long,
    val authorLogin: String,
    val body: String,
    val createdAt: String
)

internal fun parseGistComment(json: JsonObject): GistComment? {
    val id = json["id"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: return null
    val body = json["body"]?.jsonPrimitive?.contentOrNull ?: return null
    val author = (json["user"] as? JsonObject)?.get("login")?.jsonPrimitive?.contentOrNull.orEmpty()
    return GistComment(
        id = id,
        authorLogin = author,
        body = body,
        createdAt = json["created_at"]?.jsonPrimitive?.contentOrNull.orEmpty()
    )
}

internal fun buildGistCommentBody(body: String): JsonObject = buildJsonObject {
    put("body", body.trim())
}

internal fun parseGistSummary(json: JsonObject): GistSummary? {
    val id = json["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val files = (json["files"] as? JsonObject)?.entries.orEmpty().map { (name, value) ->
        val file = value as? JsonObject
        GistFileSummary(
            filename = file?.get("filename")?.jsonPrimitive?.contentOrNull ?: name,
            language = file?.get("language")?.jsonPrimitive?.contentOrNull,
            size = file?.get("size")?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
            content = file?.get("content")?.jsonPrimitive?.contentOrNull,
            truncated = file?.get("truncated")?.jsonPrimitive?.booleanOrNull == true,
            rawUrl = file?.get("raw_url")?.jsonPrimitive?.contentOrNull.orEmpty()
        )
    }.sortedBy { it.filename.lowercase() }
    return GistSummary(
        id = id,
        description = json["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        public = json["public"]?.jsonPrimitive?.booleanOrNull == true,
        htmlUrl = json["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        updatedAt = json["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        files = files,
        ownerLogin = (json["owner"] as? JsonObject)?.get("login")?.jsonPrimitive?.contentOrNull.orEmpty()
    )
}

internal fun buildCreateGistBody(
    description: String,
    filename: String,
    content: String,
    public: Boolean
): JsonObject = buildJsonObject {
    put("description", description.trim())
    put("public", public)
    putJsonObject("files") {
        putJsonObject(filename.trim()) {
            put("content", content)
        }
    }
}

data class GistsUiState(
    val loading: Boolean = true,
    val gists: List<GistSummary> = emptyList(),
    val detail: GistSummary? = null,
    val detailLoading: Boolean = false,
    val creating: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val comments: List<GistComment> = emptyList(),
    val commentsLoading: Boolean = false,
    val commentsError: String? = null,
    val postingComment: Boolean = false,
    val starred: Boolean? = null,
    val starBusy: Boolean = false,
    val forkBusy: Boolean = false,
    val currentLogin: String? = null
)

@HiltViewModel
class GistsViewModel @Inject constructor(
    private val api: GitHubRestApi,
    private val downloads: DownloadRepository
) : ViewModel() {
    private val _state = MutableStateFlow(GistsUiState())
    val state: StateFlow<GistsUiState> = _state.asStateFlow()

    init { load() }

    private fun friendly(e: Throwable): String = when (e) {
        is HttpException -> when (e.code()) {
            401 -> "Sign in to GitHub to see your gists."
            403 -> "GitHub refused this (403). The signed-in account may not have gist permission; sign in again and allow gist access."
            404 -> "Not found (404)."
            422 -> "GitHub rejected this (422). You may not be able to fork your own gist, or the content was not accepted."
            else -> "GitHub error ${e.code()}: ${e.message()}"
        }
        else -> e.message ?: "Something went wrong."
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            runCatching { api.userGists().mapNotNull(::parseGistSummary) }
                .onSuccess { gists -> _state.update { it.copy(loading = false, gists = gists) } }
                .onFailure { e -> _state.update { it.copy(loading = false, error = friendly(e)) } }
        }
    }

    fun openDetail(gist: GistSummary) {
        _state.update {
            it.copy(
                detail = gist, detailLoading = true, error = null,
                comments = emptyList(), commentsError = null, starred = null
            )
        }
        viewModelScope.launch {
            runCatching { parseGistSummary(api.gist(gist.id)) }
                .onSuccess { detail ->
                    _state.update {
                        if (it.detail?.id != gist.id) it
                        else it.copy(detailLoading = false, detail = detail ?: gist)
                    }
                }
                .onFailure { e ->
                    _state.update {
                        if (it.detail?.id != gist.id) it
                        else it.copy(detailLoading = false, error = friendly(e))
                    }
                }
        }
        loadComments(gist.id)
        loadStarState(gist.id)
        if (_state.value.currentLogin == null) {
            viewModelScope.launch {
                runCatching { api.me().login }
                    .onSuccess { login -> _state.update { it.copy(currentLogin = login) } }
            }
        }
    }

    fun closeDetail() = _state.update {
        it.copy(detail = null, comments = emptyList(), commentsError = null, starred = null)
    }

    fun loadComments(gistId: String) {
        _state.update { it.copy(commentsLoading = true, commentsError = null) }
        viewModelScope.launch {
            runCatching { api.gistComments(gistId).mapNotNull(::parseGistComment) }
                .onSuccess { comments ->
                    _state.update {
                        if (it.detail?.id != gistId) it
                        else it.copy(commentsLoading = false, comments = comments)
                    }
                }
                .onFailure { e ->
                    _state.update {
                        if (it.detail?.id != gistId) it
                        else it.copy(commentsLoading = false, commentsError = friendly(e))
                    }
                }
        }
    }

    private fun loadStarState(gistId: String) {
        viewModelScope.launch {
            runCatching { api.isGistStarred(gistId) }
                .onSuccess { response ->
                    _state.update {
                        if (it.detail?.id != gistId) it
                        else when {
                            response.isSuccessful -> it.copy(starred = true)
                            response.code() == 404 -> it.copy(starred = false)
                            else -> it.copy(starred = null, error = friendly(HttpException(response)))
                        }
                    }
                }
                .onFailure { e ->
                    _state.update {
                        if (it.detail?.id != gistId) it
                        else it.copy(starred = null, error = friendly(e))
                    }
                }
        }
    }

    fun toggleStar(gist: GistSummary) {
        if (_state.value.starBusy) return
        val wasStarred = _state.value.starred == true
        _state.update { it.copy(starBusy = true, error = null, message = null) }
        viewModelScope.launch {
            runCatching {
                val response = if (wasStarred) api.unstarGist(gist.id) else api.starGist(gist.id)
                if (!response.isSuccessful) throw HttpException(response)
            }.onSuccess {
                _state.update {
                    it.copy(
                        starBusy = false,
                        starred = !wasStarred,
                        message = if (wasStarred) "Gist unstarred." else "Gist starred."
                    )
                }
            }.onFailure { e ->
                _state.update { it.copy(starBusy = false, error = friendly(e)) }
            }
        }
    }

    fun fork(gist: GistSummary) {
        if (_state.value.forkBusy) return
        _state.update { it.copy(forkBusy = true, error = null, message = null) }
        viewModelScope.launch {
            runCatching { parseGistSummary(api.forkGist(gist.id)) }
                .onSuccess { forked ->
                    _state.update {
                        it.copy(
                            forkBusy = false,
                            message = "Gist forked to your account. It is now in your gists list.",
                            gists = if (forked == null || it.gists.any { g -> g.id == forked.id }) it.gists
                            else listOf(forked) + it.gists
                        )
                    }
                }
                .onFailure { e ->
                    _state.update { it.copy(forkBusy = false, error = friendly(e)) }
                }
        }
    }

    fun addComment(gist: GistSummary, body: String, onDone: () -> Unit) {
        if (body.isBlank() || _state.value.postingComment) return
        _state.update { it.copy(postingComment = true, error = null, message = null) }
        viewModelScope.launch {
            runCatching { parseGistComment(api.createGistComment(gist.id, buildGistCommentBody(body))) }
                .onSuccess { comment ->
                    _state.update {
                        it.copy(
                            postingComment = false,
                            message = "Comment posted.",
                            comments = if (comment == null) it.comments else it.comments + comment
                        )
                    }
                    onDone()
                    if (comment == null) loadComments(gist.id)
                }
                .onFailure { e ->
                    _state.update { it.copy(postingComment = false, error = friendly(e)) }
                }
        }
    }

    fun deleteComment(gist: GistSummary, comment: GistComment) {
        viewModelScope.launch {
            runCatching {
                val response = api.deleteGistComment(gist.id, comment.id)
                if (!response.isSuccessful) throw HttpException(response)
            }.onSuccess {
                _state.update {
                    it.copy(
                        message = "Comment deleted.",
                        comments = it.comments.filterNot { c -> c.id == comment.id }
                    )
                }
            }.onFailure { e -> _state.update { it.copy(error = friendly(e)) } }
        }
    }

    fun downloadFile(file: GistFileSummary) {
        val rawUrl = file.rawUrl.trim()
        if (rawUrl.isBlank()) {
            _state.update { it.copy(error = "GitHub did not provide a raw download URL for this gist file.") }
            return
        }
        viewModelScope.launch {
            val result = runCatching { downloads.enqueue(rawUrl, file.filename) }
            _state.update { state ->
                result.fold(
                    onSuccess = { enqueueResult ->
                        when (enqueueResult) {
                            DownloadEnqueueResult.Queued -> state.copy(message = "Added to Downloads", error = null)
                            DownloadEnqueueResult.AlreadyActive -> state.copy(message = "Already downloading", error = null)
                            is DownloadEnqueueResult.AlreadyDownloaded -> state.copy(message = "Already downloaded", error = null)
                            DownloadEnqueueResult.InvalidUrl -> state.copy(error = "GitHub returned an invalid raw download URL.")
                            is DownloadEnqueueResult.NotEnoughStorage -> state.copy(error = "Not enough storage for this download.")
                        }
                    },
                    onFailure = { state.copy(error = friendly(it)) }
                )
            }
        }
    }

    fun create(description: String, filename: String, content: String, public: Boolean, onDone: () -> Unit) {
        if (filename.isBlank() || content.isBlank()) {
            _state.update { it.copy(error = "Filename and content are required.") }
            return
        }
        _state.update { it.copy(creating = true, error = null, message = null) }
        viewModelScope.launch {
            runCatching {
                parseGistSummary(api.createGist(buildCreateGistBody(description, filename, content, public)))
            }.onSuccess { created ->
                _state.update {
                    it.copy(
                        creating = false,
                        message = "Gist created.",
                        gists = listOfNotNull(created) + it.gists.filterNot { g -> g.id == created?.id }
                    )
                }
                onDone()
            }.onFailure { e ->
                _state.update { it.copy(creating = false, error = friendly(e)) }
            }
        }
    }

    fun delete(gist: GistSummary) {
        viewModelScope.launch {
            runCatching {
                val response = api.deleteGist(gist.id)
                if (!response.isSuccessful) throw HttpException(response)
            }.onSuccess {
                _state.update {
                    it.copy(
                        detail = null,
                        comments = emptyList(),
                        starred = null,
                        message = "Gist deleted.",
                        gists = it.gists.filterNot { g -> g.id == gist.id }
                    )
                }
            }.onFailure { e -> _state.update { it.copy(error = friendly(e)) } }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GistsEntryCard(onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(tr("Gists"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    tr("See, read, create and delete your gists inside GitHub Rock."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GistsScreen(
    onOpenGitHubUrl: (String) -> Unit,
    onBack: () -> Unit,
    viewModel: GistsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var showCreate by rememberSaveable { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<GistSummary?>(null) }
    var forkTarget by remember { mutableStateOf<GistSummary?>(null) }
    var deleteCommentTarget by remember { mutableStateOf<GistComment?>(null) }
    var commentDraft by rememberSaveable(state.detail?.id) { mutableStateOf("") }
    val visible = remember(state.gists, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) state.gists else state.gists.filter { gist ->
            gist.description.lowercase().contains(q) ||
                gist.files.any { it.filename.lowercase().contains(q) }
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(tr("Gists")) },
                navigationIcon = {
                    IconButton(onClick = if (state.detail != null) viewModel::closeDetail else onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = tr("Back"))
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::load) {
                        Icon(Icons.Default.Refresh, contentDescription = tr("Refresh gists"))
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 24.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            state.message?.let { message ->
                item { Text(tr(message), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold) }
            }
            state.error?.let { error ->
                item {
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(tr(error), color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = viewModel::load) { Text(tr("Retry")) }
                        }
                    }
                }
            }
            val detail = state.detail
            if (detail != null) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            detail.description.ifBlank { detail.files.firstOrNull()?.filename ?: detail.id },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            listOfNotNull(
                                if (detail.public) "Public" else "Secret",
                                detail.ownerLogin.takeIf { it.isNotBlank() }?.let { "@$it" },
                                detail.updatedAt.takeIf { it.isNotBlank() }?.let { "Updated ${it.take(10)}" }
                            ).joinToString(" · "),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.detailLoading) AppLoadingIndicator(compact = true)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (detail.htmlUrl.isNotBlank()) {
                                OutlinedButton(onClick = { onOpenGitHubUrl(detail.htmlUrl) }) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = null)
                                    Text(tr("Open on GitHub"))
                                }
                            }
                            OutlinedButton(onClick = { deleteTarget = detail }) {
                                Text(tr("Delete gist"), color = MaterialTheme.colorScheme.error)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { viewModel.toggleStar(detail) },
                                enabled = !state.starBusy
                            ) {
                                Icon(
                                    if (state.starred == true) Icons.Default.Star else Icons.Default.StarBorder,
                                    contentDescription = null,
                                    tint = if (state.starred == true) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    tr(
                                        when {
                                            state.starBusy -> "Working…"
                                            state.starred == true -> "Starred · Unstar"
                                            state.starred == false -> "Star"
                                            else -> "Star (state unknown)"
                                        }
                                    )
                                )
                            }
                            OutlinedButton(
                                onClick = { forkTarget = detail },
                                enabled = !state.forkBusy
                            ) {
                                Icon(Icons.Default.CallSplit, contentDescription = null)
                                Text(tr(if (state.forkBusy) "Forking…" else "Fork"))
                            }
                        }
                    }
                }
                items(detail.files, key = { it.filename }) { file ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(file.filename, fontWeight = FontWeight.Bold)
                            val meta = listOfNotNull(file.language, file.size?.let { "$it bytes" }).joinToString(" · ")
                            if (meta.isNotBlank()) {
                                Text(meta, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                            }
                            if (file.rawUrl.isNotBlank()) {
                                OutlinedButton(onClick = { viewModel.downloadFile(file) }) {
                                    Icon(Icons.Default.Download, contentDescription = null)
                                    Text(tr("Download file"))
                                }
                            }
                            val content = file.content
                            if (content != null) {
                                Text(
                                    if (content.length > 20000) content.take(20000) + "\n…" else content,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                if (file.truncated || content.length > 20000) {
                                    Text(
                                        tr("Large file shown partly. Open on GitHub for the full content."),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            } else if (!state.detailLoading) {
                                Text(
                                    tr("Content could not be loaded here. Open on GitHub to read it."),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            tr("Comments") + " (${state.comments.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (state.commentsLoading) AppLoadingIndicator(compact = true)
                        state.commentsError?.let { commentsError ->
                            Text(tr(commentsError), color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { viewModel.loadComments(detail.id) }) {
                                Text(tr("Retry comments"))
                            }
                        }
                        if (!state.commentsLoading && state.comments.isEmpty() && state.commentsError == null) {
                            Text(
                                tr("No comments yet."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedTextField(
                            value = commentDraft,
                            onValueChange = { commentDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            label = { Text(tr("Add a comment")) }
                        )
                        Button(
                            onClick = {
                                viewModel.addComment(detail, commentDraft) { commentDraft = "" }
                            },
                            enabled = commentDraft.isNotBlank() && !state.postingComment,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(tr(if (state.postingComment) "Posting…" else "Post comment"))
                        }
                    }
                }
                items(state.comments, key = { it.id }) { comment ->
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                "@${comment.authorLogin}" +
                                    if (comment.createdAt.isNotBlank()) " · ${comment.createdAt.take(10)}" else "",
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(comment.body)
                            if (state.currentLogin != null &&
                                comment.authorLogin.equals(state.currentLogin, ignoreCase = true)
                            ) {
                                OutlinedButton(onClick = { deleteCommentTarget = comment }) {
                                    Icon(Icons.Default.Delete, contentDescription = null)
                                    Text(tr("Delete my comment"), color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            } else {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            tr("Your shareable code snippets and notes, loaded from GitHub."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                            label = { Text(tr("Search gists")) }
                        )
                        Button(onClick = { showCreate = true }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Code, contentDescription = null)
                            Text(tr("Create gist"))
                        }
                    }
                }
                if (state.loading) {
                    item { RockSkeletonList(label = tr("Loading gists...")) }
                } else if (visible.isEmpty() && state.error == null) {
                    item {
                        Text(
                            if (query.isBlank()) tr("No gists yet. Create your first gist above.")
                            else tr("No gists match your search."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(visible, key = { it.id }) { gist ->
                    Card(onClick = { viewModel.openDetail(gist) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                gist.description.ifBlank { gist.files.firstOrNull()?.filename ?: gist.id },
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                gist.files.joinToString(", ") { it.filename },
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Text(
                                (if (gist.public) "Public" else "Secret") +
                                    if (gist.updatedAt.isNotBlank()) " · Updated ${gist.updatedAt.take(10)}" else "",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreate) {
        CreateGistDialog(
            creating = state.creating,
            onDismiss = { showCreate = false },
            onCreate = { description, filename, content, public ->
                viewModel.create(description, filename, content, public) { showCreate = false }
            }
        )
    }
    deleteTarget?.let { gist ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text(tr("Delete this gist?")) },
            text = { Text(tr("This deletes the gist on GitHub. It cannot be undone.")) },
            confirmButton = {
                TextButton(onClick = { deleteTarget = null; viewModel.delete(gist) }) {
                    Text(tr("Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(tr("Cancel")) }
            }
        )
    }
    forkTarget?.let { gist ->
        AlertDialog(
            onDismissRequest = { forkTarget = null },
            title = { Text(tr("Fork this gist?")) },
            text = { Text(tr("A copy of this gist will be created in your GitHub account.")) },
            confirmButton = {
                TextButton(onClick = { forkTarget = null; viewModel.fork(gist) }) {
                    Text(tr("Fork"))
                }
            },
            dismissButton = {
                TextButton(onClick = { forkTarget = null }) { Text(tr("Cancel")) }
            }
        )
    }
    deleteCommentTarget?.let { comment ->
        AlertDialog(
            onDismissRequest = { deleteCommentTarget = null },
            title = { Text(tr("Delete this comment?")) },
            text = { Text(tr("This deletes your comment on GitHub. It cannot be undone.")) },
            confirmButton = {
                TextButton(onClick = {
                    deleteCommentTarget = null
                    state.detail?.let { viewModel.deleteComment(it, comment) }
                }) {
                    Text(tr("Delete"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCommentTarget = null }) { Text(tr("Cancel")) }
            }
        )
    }
}

@Composable
private fun CreateGistDialog(
    creating: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, String, Boolean) -> Unit
) {
    var description by rememberSaveable { mutableStateOf("") }
    var filename by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var public by rememberSaveable { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(tr("Create gist")) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(tr("Description")) },
                    singleLine = true
                )
                OutlinedTextField(
                    value = filename,
                    onValueChange = { filename = it },
                    label = { Text(tr("Filename")) },
                    placeholder = { Text("notes.txt") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text(tr("Content")) },
                    minLines = 5
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Public gist"), fontWeight = FontWeight.Bold)
                        Text(
                            if (public) tr("Anyone can find it.") else tr("Secret: only people with the link can see it."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Switch(checked = public, onCheckedChange = { public = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !creating && filename.isNotBlank() && content.isNotBlank(),
                onClick = { onCreate(description, filename, content, public) }
            ) { Text(if (creating) tr("Creating…") else tr("Create")) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(tr("Cancel")) }
        }
    )
}
