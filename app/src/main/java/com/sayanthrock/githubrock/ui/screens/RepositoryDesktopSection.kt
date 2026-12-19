package com.sayanthrock.githubrock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.sayanthrock.githubrock.core.security.TokenStore
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.runCatchingPreservingCancellation
import com.sayanthrock.githubrock.data.repository.DesktopBranch
import com.sayanthrock.githubrock.data.repository.DesktopCommit
import com.sayanthrock.githubrock.data.repository.DesktopCompare
import com.sayanthrock.githubrock.data.repository.GitHubDesktopRepository
import com.sayanthrock.githubrock.data.repository.cloneCommands
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RepositoryDesktopState(
    val loading: Boolean = true,
    val branches: List<DesktopBranch> = emptyList(),
    val selectedBranch: String? = null,
    val commits: List<DesktopCommit> = emptyList(),
    val compare: DesktopCompare? = null,
    val error: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val signedIn: Boolean = false
)

@HiltViewModel
class RepositoryDesktopViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val desktopRepository: GitHubDesktopRepository,
    private val tokenStore: TokenStore
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repoName: String = checkNotNull(savedStateHandle["repo"])
    val ownerLogin: String get() = owner
    val repositoryName: String get() = repoName
    private val _state = MutableStateFlow(RepositoryDesktopState())
    val state: StateFlow<RepositoryDesktopState> = _state.asStateFlow()
    private var started = false

    fun start(defaultBranch: String) {
        if (started) return
        started = true
        load(defaultBranch)
    }

    fun load(defaultBranch: String? = null) {
        val requestedBranch = defaultBranch ?: _state.value.selectedBranch
        _state.update {
            it.copy(
                loading = true,
                error = null,
                signedIn = !tokenStore.guestMode() && tokenStore.read() != null
            )
        }
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                val branches = desktopRepository.branches(owner, repoName)
                val selected = requestedBranch?.takeIf { name ->
                    branches.any { it.name == name }
                } ?: branches.firstOrNull()?.name
                val commits = selected?.let {
                    desktopRepository.commits(owner, repoName, it)
                }.orEmpty()
                Triple(branches, selected, commits)
            }.onSuccess { (branches, selected, commits) ->
                _state.update {
                    it.copy(
                        loading = false,
                        branches = branches,
                        selectedBranch = selected,
                        commits = commits
                    )
                }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "Branches could not be loaded."
                    )
                }
            }
        }
    }

    fun selectBranch(branch: String) {
        _state.update { it.copy(selectedBranch = branch, loading = true, compare = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                desktopRepository.commits(owner, repoName, branch)
            }.onSuccess { commits ->
                _state.update { it.copy(loading = false, commits = commits) }
            }.onFailure { error ->
                _state.update {
                    it.copy(loading = false, message = error.message)
                }
            }
        }
    }

    private fun action(success: String, block: suspend () -> Unit) {
        if (_state.value.busy) return
        if (!_state.value.signedIn) {
            _state.update {
                it.copy(message = "Guest mode is read-only. Sign in to change branches.")
            }
            return
        }
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation { block() }
                .onSuccess {
                    _state.update { it.copy(busy = false, message = success) }
                    load()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(busy = false, message = error.message ?: "Action failed.")
                    }
                }
        }
    }

    fun createBranch(name: String) {
        val from = _state.value.selectedBranch ?: return
        action("Branch created from $from.") {
            desktopRepository.createBranch(owner, repoName, name, from)
        }
    }

    fun deleteBranch(name: String) = action("Branch deleted.") {
        desktopRepository.deleteBranch(owner, repoName, name)
    }

    fun compare(base: String, head: String) {
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                desktopRepository.compare(owner, repoName, base, head)
            }.onSuccess { compare ->
                _state.update { it.copy(busy = false, compare = compare) }
            }.onFailure { error ->
                _state.update { it.copy(busy = false, message = error.message) }
            }
        }
    }

    fun createPullRequest(title: String, head: String, base: String) =
        action("Pull request created.") {
            desktopRepository.createPullRequest(owner, repoName, title, head, base, "")
        }
}

@Composable
fun RepositoryDesktopSection(
    defaultBranch: String,
    onOpenUrl: (String) -> Unit,
    viewModel: RepositoryDesktopViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var newBranch by remember { mutableStateOf("") }
    var compareBase by remember(defaultBranch) { mutableStateOf(defaultBranch) }
    var prTitle by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf<String?>(null) }
    var confirmCreatePr by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { viewModel.start(defaultBranch) }
    val owner = viewModel.ownerLogin
    val repo = viewModel.repositoryName

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("Branches & commits"), style = MaterialTheme.typography.titleLarge)
            Text(
                tr("API-backed branch and history tools. This is not a local Git clone; clone commands below run on your computer."),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when {
                state.loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                state.error != null -> {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { viewModel.load(defaultBranch) }) {
                        Text(tr("Retry"))
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
                    ) {
                        state.branches.forEach { branch ->
                            OutlinedButton(onClick = { viewModel.selectBranch(branch.name) }) {
                                Text(
                                    (if (state.selectedBranch == branch.name) "✓ " else "") +
                                        branch.name +
                                        if (branch.isProtected) " 🔒" else ""
                                )
                            }
                        }
                    }
                    state.commits.take(10).forEach { commit ->
                        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                            Text(
                                commit.message.ifBlank { commit.sha.take(7) },
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                listOfNotNull(
                                    commit.sha.take(7),
                                    commit.author,
                                    commit.date?.take(10)
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            commit.url?.let { url ->
                                OutlinedButton(onClick = { onOpenUrl(url) }) {
                                    Text(tr("Open commit / diff"))
                                }
                            }
                        }
                    }
                    if (state.signedIn) {
                        OutlinedTextField(
                            value = newBranch,
                            onValueChange = { newBranch = it },
                            label = { Text(tr("New branch from selected")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            Button(
                                onClick = {
                                    viewModel.createBranch(newBranch)
                                    newBranch = ""
                                },
                                enabled = !state.busy && newBranch.isNotBlank()
                            ) { Text(tr("Create branch")) }
                            state.selectedBranch?.takeIf { it != defaultBranch }?.let { branch ->
                                OutlinedButton(
                                    onClick = { confirmDelete = branch },
                                    enabled = !state.busy
                                ) { Text(tr("Delete selected branch")) }
                            }
                        }
                        OutlinedTextField(
                            value = compareBase,
                            onValueChange = { compareBase = it },
                            label = { Text(tr("Compare base branch")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            OutlinedButton(
                                onClick = {
                                    state.selectedBranch?.let {
                                        viewModel.compare(compareBase, it)
                                    }
                                },
                                enabled = !state.busy && compareBase.isNotBlank()
                            ) { Text(tr("Compare with selected")) }
                        }
                        state.compare?.let { compare ->
                            Text(
                                "${compare.status ?: "compared"} · ahead ${compare.aheadBy ?: "?"} · " +
                                    "behind ${compare.behindBy ?: "?"} · " +
                                    "${compare.totalCommits ?: "?"} commits · " +
                                    "${compare.filesChanged ?: "?"} files",
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            compare.url?.let { url ->
                                OutlinedButton(onClick = { onOpenUrl(url) }) {
                                    Text(tr("Open comparison"))
                                }
                            }
                        }
                        OutlinedTextField(
                            value = prTitle,
                            onValueChange = { prTitle = it },
                            label = { Text(tr("Pull request title (selected → base)")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Button(
                            onClick = { confirmCreatePr = true },
                            enabled = !state.busy && prTitle.isNotBlank() &&
                                state.selectedBranch != null &&
                                state.selectedBranch != compareBase,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr("Create pull request from selected branch")) }
                    } else {
                        Text(
                            tr("Guest mode is read-only."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            cloneCommands(owner, repo).forEach { (label, command) ->
                Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    OutlinedButton(onClick = {
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm?.setPrimaryClip(ClipData.newPlainText(label, command))
                        Toast.makeText(context, "$label clone command copied", Toast.LENGTH_SHORT)
                            .show()
                    }) { Text("Copy $label clone") }
                }
                Text(
                    command,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.message?.let {
                Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    confirmDelete?.let { branch ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text(tr("Delete branch?")) },
            text = { Text("Delete branch $branch on GitHub? This cannot be undone here.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = null
                    viewModel.deleteBranch(branch)
                }) { Text(tr("Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text(tr("Cancel")) }
            }
        )
    }
    if (confirmCreatePr) {
        AlertDialog(
            onDismissRequest = { confirmCreatePr = false },
            title = { Text(tr("Create pull request?")) },
            text = {
                Text(
                    "Create pull request \"${prTitle}\" from " +
                        "${state.selectedBranch} into $compareBase?"
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirmCreatePr = false
                    state.selectedBranch?.let { head ->
                        viewModel.createPullRequest(prTitle, head, compareBase)
                    }
                    prTitle = ""
                }) { Text(tr("Create")) }
            },
            dismissButton = {
                TextButton(onClick = { confirmCreatePr = false }) { Text(tr("Cancel")) }
            }
        )
    }
}
