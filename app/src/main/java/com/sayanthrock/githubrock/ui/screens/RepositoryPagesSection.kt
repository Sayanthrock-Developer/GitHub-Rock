package com.sayanthrock.githubrock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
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
import com.sayanthrock.githubrock.data.repository.GitHubRepository
import com.sayanthrock.githubrock.data.repository.PagesBuild
import com.sayanthrock.githubrock.data.repository.PagesSite
import com.sayanthrock.githubrock.data.repository.formatPagesTimeIst
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class RepositoryPagesState(
    val loading: Boolean = true,
    val site: PagesSite? = null,
    val builds: List<PagesBuild> = emptyList(),
    val error: String? = null,
    val busy: Boolean = false,
    val message: String? = null,
    val signedIn: Boolean = false
)

@HiltViewModel
class RepositoryPagesViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val githubRepository: GitHubRepository,
    private val tokenStore: TokenStore
) : ViewModel() {
    private val owner: String = checkNotNull(savedStateHandle["owner"])
    private val repoName: String = checkNotNull(savedStateHandle["repo"])
    private val _state = MutableStateFlow(RepositoryPagesState())
    val state: StateFlow<RepositoryPagesState> = _state.asStateFlow()
    private var started = false

    fun start() {
        if (started) return
        started = true
        load()
    }

    fun load() {
        _state.update {
            it.copy(
                loading = true,
                error = null,
                signedIn = !tokenStore.guestMode() && tokenStore.read() != null
            )
        }
        viewModelScope.launch {
            runCatchingPreservingCancellation {
                val site = githubRepository.pagesSite(owner, repoName)
                val builds = if (site == null) emptyList()
                else runCatchingPreservingCancellation {
                    githubRepository.pagesBuilds(owner, repoName)
                }.getOrDefault(emptyList())
                site to builds
            }.onSuccess { (site, builds) ->
                _state.update { it.copy(loading = false, site = site, builds = builds) }
            }.onFailure { error ->
                _state.update {
                    it.copy(
                        loading = false,
                        error = error.message ?: "GitHub Pages could not be loaded."
                    )
                }
            }
        }
    }

    private fun runAction(success: String, action: suspend () -> Unit) {
        if (_state.value.busy) return
        if (!_state.value.signedIn) {
            _state.update { it.copy(message = "Guest mode is read-only. Sign in to change GitHub Pages.") }
            return
        }
        _state.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            runCatchingPreservingCancellation { action() }
                .onSuccess {
                    _state.update { it.copy(busy = false, message = success) }
                    load()
                }
                .onFailure { error ->
                    _state.update {
                        it.copy(
                            busy = false,
                            message = error.message ?: "GitHub Pages change failed."
                        )
                    }
                }
        }
    }

    fun requestBuild() = runAction("Pages build requested.") {
        githubRepository.requestPagesBuild(owner, repoName)
    }

    fun enable(buildType: String, branch: String, path: String) =
        runAction("GitHub Pages enabled.") {
            githubRepository.createPagesSite(owner, repoName, buildType, branch, path)
        }

    fun update(
        customDomain: String?,
        httpsEnforced: Boolean?,
        buildType: String?,
        branch: String?,
        path: String?
    ) = runAction("GitHub Pages settings updated.") {
        githubRepository.updatePagesSite(
            owner, repoName, customDomain, httpsEnforced, buildType, branch, path
        )
    }

    fun disable() = runAction("GitHub Pages disabled.") {
        githubRepository.deletePagesSite(owner, repoName)
    }
}

private enum class PagesConfirm { EnableLegacy, EnableWorkflow, RequestBuild, Disable, SaveSettings }

@Composable
fun RepositoryPagesSection(
    onOpenUrl: (String) -> Unit,
    viewModel: RepositoryPagesViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var confirm by remember { mutableStateOf<PagesConfirm?>(null) }
    var branch by remember { mutableStateOf("main") }
    var path by remember { mutableStateOf("/") }
    var customDomain by remember(state.site?.customDomain) {
        mutableStateOf(state.site?.customDomain.orEmpty())
    }
    var httpsEnforced by remember(state.site?.httpsEnforced) {
        mutableStateOf(state.site?.httpsEnforced == true)
    }
    LaunchedEffect(Unit) { viewModel.start() }

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Text(tr("GitHub Pages"), style = MaterialTheme.typography.titleLarge)
            when {
                state.loading -> {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text(tr("Loading GitHub Pages…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                state.error != null -> {
                    Text(state.error.orEmpty(), color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = viewModel::load) { Text(tr("Retry")) }
                }
                state.site == null -> {
                    Text(
                        tr("No GitHub Pages site is enabled for this repository, or GitHub is hiding it from this account."),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (state.signedIn) {
                        OutlinedTextField(
                            value = branch,
                            onValueChange = { branch = it },
                            label = { Text(tr("Source branch")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            OutlinedButton(onClick = { path = "/" }) {
                                Text(if (path == "/") "✓ /" else "/")
                            }
                            OutlinedButton(onClick = { path = "/docs" }) {
                                Text(if (path == "/docs") "✓ /docs" else "/docs")
                            }
                        }
                        Button(
                            onClick = { confirm = PagesConfirm.EnableLegacy },
                            enabled = !state.busy && branch.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr("Enable Pages from branch")) }
                        OutlinedButton(
                            onClick = { confirm = PagesConfirm.EnableWorkflow },
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text(tr("Enable Pages with GitHub Actions")) }
                    } else {
                        Text(
                            tr("Guest mode is read-only. Sign in to enable GitHub Pages."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    val site = state.site
                    if (site == null) {
                        Text(
                            tr("GitHub Pages status is temporarily unavailable."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                    Text(
                        tr("Status") + ": " + (site.status ?: "unknown") +
                            (site.buildType?.let { " · $it" } ?: "") +
                            if (site.public == false) " · private" else "",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    site.htmlUrl?.let { url ->
                        Text(url, color = MaterialTheme.colorScheme.primary)
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            Button(onClick = { onOpenUrl(url) }) { Text(tr("Open site")) }
                            OutlinedButton(onClick = {
                                val cm = context.getSystemService(ClipboardManager::class.java)
                                cm?.setPrimaryClip(ClipData.newPlainText("GitHub Pages", url))
                                Toast.makeText(context, "Pages URL copied", Toast.LENGTH_SHORT).show()
                            }) { Text(tr("Copy")) }
                            OutlinedButton(onClick = {
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, url)
                                }
                                if (runCatching { context.startActivity(Intent.createChooser(intent, "Share Pages site")) }.isFailure) {
                                    Toast.makeText(context, "No app available to share", Toast.LENGTH_SHORT).show()
                                }
                            }) { Text(tr("Share")) }
                        }
                    }
                    if (site.buildType == "workflow") {
                        Text(
                            tr("Built by a GitHub Actions workflow."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (site.sourceBranch != null) {
                        Text(
                            tr("Source") + ": ${site.sourceBranch} ${site.sourcePath ?: "/"}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        tr("Custom domain") + ": " + (site.customDomain ?: "none") +
                            " · HTTPS " + when (site.httpsEnforced) {
                                true -> "enforced"
                                false -> "not enforced"
                                null -> "unknown"
                            } + (site.httpsCertificateState?.let { " · certificate $it" } ?: ""),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    state.builds.firstOrNull()?.let { latest ->
                        Text(
                            tr("Latest build") + ": " + (latest.status ?: "unknown") +
                                (formatPagesTimeIst(latest.updatedAt ?: latest.createdAt)
                                    ?.let { " · $it" } ?: "") +
                                (latest.errorMessage?.let { " · $it" } ?: ""),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    state.builds.drop(1).take(4).forEach { build ->
                        Text(
                            "• " + (build.status ?: "unknown") +
                                (formatPagesTimeIst(build.updatedAt ?: build.createdAt)
                                    ?.let { " · $it" } ?: "") +
                                (build.errorMessage?.let { " · $it" } ?: ""),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (state.signedIn) {
                        OutlinedTextField(
                            value = customDomain,
                            onValueChange = { customDomain = it },
                            label = { Text(tr("Custom domain (empty removes it)")) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            OutlinedButton(onClick = { httpsEnforced = !httpsEnforced }) {
                                Text(if (httpsEnforced) "✓ HTTPS enforced" else "HTTPS enforced")
                            }
                            OutlinedButton(
                                onClick = { confirm = PagesConfirm.SaveSettings },
                                enabled = !state.busy
                            ) { Text(tr("Save Pages settings")) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            if (site.buildType != "workflow") {
                                OutlinedButton(
                                    onClick = { confirm = PagesConfirm.RequestBuild },
                                    enabled = !state.busy
                                ) { Text(tr("Request build")) }
                            }
                            OutlinedButton(
                                onClick = { confirm = PagesConfirm.Disable },
                                enabled = !state.busy
                            ) { Text(tr("Disable Pages")) }
                            OutlinedButton(onClick = viewModel::load, enabled = !state.busy) {
                                Text(tr("Refresh"))
                            }
                        }
                    } else {
                        Text(
                            tr("Guest mode is read-only."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    }
                }
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }

    confirm?.let { action ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(tr("Confirm GitHub Pages change")) },
            text = {
                Text(
                    when (action) {
                        PagesConfirm.EnableLegacy ->
                            "Enable GitHub Pages from branch $branch ($path)? This needs Pages and Administration write permission."
                        PagesConfirm.EnableWorkflow ->
                            "Enable GitHub Pages with GitHub Actions build type? A workflow must deploy the site."
                        PagesConfirm.RequestBuild -> "Request a new GitHub Pages build now?"
                        PagesConfirm.Disable ->
                            "Disable GitHub Pages for this repository? The site will stop being served."
                        PagesConfirm.SaveSettings ->
                            "Save custom domain and HTTPS settings for GitHub Pages?"
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    when (action) {
                        PagesConfirm.EnableLegacy -> viewModel.enable("legacy", branch, path)
                        PagesConfirm.EnableWorkflow -> viewModel.enable("workflow", branch, path)
                        PagesConfirm.RequestBuild -> viewModel.requestBuild()
                        PagesConfirm.Disable -> viewModel.disable()
                        PagesConfirm.SaveSettings -> viewModel.update(
                            customDomain = customDomain,
                            httpsEnforced = httpsEnforced,
                            buildType = null,
                            branch = null,
                            path = null
                        )
                    }
                }) { Text(tr("Confirm")) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = null }) { Text(tr("Cancel")) }
            }
        )
    }
}
