package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.horizontalScroll
import androidx.compose.foundation.rememberScrollState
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
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.data.repository.CommunityData
import com.sayanthrock.githubrock.data.repository.CommunityItem
import com.sayanthrock.githubrock.data.repository.GitHubCommunityRepository
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RepositoryCommunityState(
    val loading: Boolean = true,
    val data: CommunityData? = null,
    val error: String? = null
)

@HiltViewModel
class RepositoryCommunityViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val communityRepository: GitHubCommunityRepository,
    private val tokenStore: TokenStore
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repoName: String = checkNotNull(savedStateHandle["repo"])
    val ownerLogin: String get() = owner
    val repositoryName: String get() = repoName
    private val _state = MutableStateFlow(RepositoryCommunityState())
    val state: StateFlow<RepositoryCommunityState> = _state.asStateFlow()
    private var started = false

    fun start() {
        if (started) return
        started = true
        load()
    }

    fun load() {
        _state.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            val signedIn = !tokenStore.guestMode() && tokenStore.read() != null
            runCatchingPreservingCancellation {
                communityRepository.load(owner, repoName, signedIn)
            }.onSuccess { data ->
                _state.update { it.copy(loading = false, data = data) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Community features could not be loaded."
                    )
                }
            }
        }
    }
}

private enum class CommunityTab(val title: String) {
    Discussions("Discussions"),
    Projects("Projects"),
    Packages("Packages"),
    Codespaces("Codespaces"),
    Security("Security")
}

@Composable
fun RepositoryCommunitySection(
    onOpenUrl: (String) -> Unit,
    viewModel: RepositoryCommunityViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var tab by remember { mutableStateOf(CommunityTab.Discussions) }
    LaunchedEffect(Unit) { viewModel.start() }
    val owner = viewModel.ownerLogin
    val repo = viewModel.repositoryName

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(
                tr("Discussions, Projects & more"),
                style = MaterialTheme.typography.titleLarge
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                CommunityTab.entries.forEach { entry ->
                    OutlinedButton(onClick = { tab = entry }) {
                        Text(if (tab == entry) "✓ ${entry.title}" else entry.title)
                    }
                }
            }
            when {
                state.loading -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(
                        tr("Loading…"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                state.error != null -> {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::load) { Text(tr("Retry")) }
                }
                else -> {
                    val data = state.data
                    if (data != null) {
                        when (tab) {
                            CommunityTab.Discussions -> {
                                if (data.discussionsEnabled == false) {
                                    Text(
                                        tr("Discussions are not enabled for this repository."),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                CommunityItems(
                                    data.discussions,
                                    "No discussions returned.",
                                    onOpenUrl
                                )
                                OutlinedButton(
                                    onClick = {
                                        onOpenUrl("https://github.com/$owner/$repo/discussions")
                                    }
                                ) { Text(tr("Open Discussions on GitHub")) }
                            }
                            CommunityTab.Projects -> {
                                CommunityItems(
                                    data.projects,
                                    "No linked Projects returned.",
                                    onOpenUrl
                                )
                                OutlinedButton(
                                    onClick = {
                                        onOpenUrl("https://github.com/$owner/$repo/projects")
                                    }
                                ) { Text(tr("Open Projects on GitHub")) }
                            }
                            CommunityTab.Packages -> {
                                CommunityItems(
                                    data.packages,
                                    "No packages returned for this owner.",
                                    onOpenUrl
                                )
                                OutlinedButton(
                                    onClick = {
                                        onOpenUrl("https://github.com/$owner?tab=packages")
                                    }
                                ) { Text(tr("Open Packages on GitHub")) }
                            }
                            CommunityTab.Codespaces -> {
                                CommunityItems(
                                    data.codespaces,
                                    "No codespaces returned for your account.",
                                    onOpenUrl
                                )
                                OutlinedButton(
                                    onClick = { onOpenUrl("https://github.com/codespaces") }
                                ) { Text(tr("Open Codespaces on GitHub")) }
                            }
                            CommunityTab.Security -> {
                                CommunityItems(
                                    data.securitySummary,
                                    "No security data returned.",
                                    onOpenUrl
                                )
                                OutlinedButton(
                                    onClick = {
                                        onOpenUrl("https://github.com/$owner/$repo/security")
                                    }
                                ) { Text(tr("Open Security on GitHub")) }
                            }
                        }
                        data.notes.forEach { note ->
                            Text(
                                note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                OutlinedButton(
                    onClick = { onOpenUrl("https://github.com/$owner/$repo/wiki") }
                ) { Text(tr("Wiki")) }
                OutlinedButton(
                    onClick = { onOpenUrl("https://github.com/sponsors/$owner") }
                ) { Text(tr("Sponsors")) }
                OutlinedButton(onClick = viewModel::load) { Text(tr("Refresh")) }
            }
        }
    }
}

@Composable
private fun CommunityItems(
    items: List<CommunityItem>,
    emptyText: String,
    onOpenUrl: (String) -> Unit
) {
    if (items.isEmpty()) {
        Text(tr(emptyText), color = MaterialTheme.colorScheme.onSurfaceVariant)
        return
    }
    items.forEach { item ->
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall)
            item.subtitle?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item.url?.let { url ->
                OutlinedButton(onClick = { onOpenUrl(url) }) { Text(tr("Open")) }
            }
        }
    }
}
