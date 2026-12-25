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

data class RepositoryDiscussion(
    val number: Int,
    val title: String,
    val url: String,
    val category: String?,
    val author: String?,
    val commentCount: Int,
    val updatedAt: String?
)

data class RepositoryDiscussionsState(
    val loading: Boolean = true,
    val enabled: Boolean? = null,
    val totalCount: Int = 0,
    val discussions: List<RepositoryDiscussion> = emptyList(),
    val error: String? = null,
    val signedIn: Boolean = false
)

/**
 * Real GitHub Discussions for this repository, read through the free
 * GraphQL API (Discussions have no REST list endpoint). Only shown as
 * connected when GitHub actually returns data: guest mode, a repository
 * with Discussions disabled, and API errors are each stated honestly.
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

    fun start() {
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
                val query = "query { repository(owner: \"$safeOwner\", name: \"$safeRepo\") " +
                    "{ hasDiscussionsEnabled discussions(first: 20, " +
                    "orderBy: {field: UPDATED_AT, direction: DESC}) " +
                    "{ totalCount nodes { number title url updatedAt " +
                    "category { name } author { login } comments { totalCount } } } } }"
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
            RepositoryDiscussion(
                number = obj["number"]?.jsonPrimitive?.intOrNull ?: 0,
                title = title,
                url = url,
                category = obj["category"]?.jsonObject?.get("name")
                    ?.jsonPrimitive?.contentOrNull,
                author = obj["author"]?.jsonObject?.get("login")
                    ?.jsonPrimitive?.contentOrNull,
                commentCount = obj["comments"]?.jsonObject?.get("totalCount")
                    ?.jsonPrimitive?.intOrNull ?: 0,
                updatedAt = obj["updatedAt"]?.jsonPrimitive?.contentOrNull
            )
        }
        return Triple(enabled, total, parsed)
    }
}

@Composable
fun RepositoryCommunitySection(
    onOpenUrl: (String) -> Unit,
    viewModel: RepositoryDiscussionsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { viewModel.start() }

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
                    state.discussions.forEach { discussion ->
                        Column(
                            Modifier.fillMaxWidth()
                                .clickable { onOpenUrl(discussion.url) },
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
                                    discussion.updatedAt?.take(10)
                                ).joinToString(" · "),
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
