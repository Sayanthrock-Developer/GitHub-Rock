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
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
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
    val truncated: Boolean = false
)

data class GistSummary(
    val id: String,
    val description: String,
    val public: Boolean,
    val htmlUrl: String,
    val updatedAt: String,
    val files: List<GistFileSummary>
)

internal fun parseGistSummary(json: JsonObject): GistSummary? {
    val id = json["id"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: return null
    val files = (json["files"] as? JsonObject)?.entries.orEmpty().map { (name, value) ->
        val file = value as? JsonObject
        GistFileSummary(
            filename = file?.get("filename")?.jsonPrimitive?.contentOrNull ?: name,
            language = file?.get("language")?.jsonPrimitive?.contentOrNull,
            size = file?.get("size")?.jsonPrimitive?.contentOrNull?.toLongOrNull(),
            content = file?.get("content")?.jsonPrimitive?.contentOrNull,
            truncated = file?.get("truncated")?.jsonPrimitive?.booleanOrNull == true
        )
    }.sortedBy { it.filename.lowercase() }
    return GistSummary(
        id = id,
        description = json["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        public = json["public"]?.jsonPrimitive?.booleanOrNull == true,
        htmlUrl = json["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        updatedAt = json["updated_at"]?.jsonPrimitive?.contentOrNull.orEmpty(),
        files = files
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
    val error: String? = null
)

@HiltViewModel
class GistsViewModel @Inject constructor(
    private val api: GitHubRestApi
) : ViewModel() {
    private val _state = MutableStateFlow(GistsUiState())
    val state: StateFlow<GistsUiState> = _state.asStateFlow()

    init { load() }

    private fun friendly(e: Throwable): String = when (e) {
        is HttpException -> when (e.code()) {
            401 -> "Sign in to GitHub to see your gists."
            403 -> "GitHub refused this (403). The signed-in account may not have gist permission; sign in again and allow gist access."
            404 -> "Not found (404)."
            422 -> "GitHub rejected the gist (422). Check the filename and content."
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
        _state.update { it.copy(detail = gist, detailLoading = true, error = null) }
        viewModelScope.launch {
            runCatching { parseGistSummary(api.gist(gist.id)) }
                .onSuccess { detail ->
                    _state.update { it.copy(detailLoading = false, detail = detail ?: gist) }
                }
                .onFailure { e ->
                    _state.update { it.copy(detailLoading = false, error = friendly(e)) }
                }
        }
    }

    fun closeDetail() = _state.update { it.copy(detail = null) }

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
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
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
            contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, 32.dp),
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
                            (if (detail.public) "Public" else "Secret") +
                                if (detail.updatedAt.isNotBlank()) " · Updated ${detail.updatedAt.take(10)}" else "",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (state.detailLoading) CircularProgressIndicator()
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
                    item { CircularProgressIndicator() }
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
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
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
