package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.util.ChecksumVerifier
import com.sayanthrock.githubrock.ui.icons.RockIcon
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Native repository workspace. GitHub browsing stays inside GitHub Rock; only the explicit external action opens GitHub. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepositoryHubScreen(repository: GitHubRepositoryModel?, onBack: () -> Unit, initialTag: String? = null, onOpenMoreOptions: () -> Unit = {}, viewModel: RepositoryHubViewModel = hiltViewModel(), downloadsViewModel: DownloadsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val downloads by downloadsViewModel.downloads.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var workspacePage by rememberSaveable { mutableStateOf("overview") }
    var nativeSection by rememberSaveable { mutableStateOf<RepoSection?>(null) }
    var confirmUninstall by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(repository?.id) { viewModel.start(repository) }
    val displayedRepository = state.repository ?: repository
    val appState = rememberRepositoryAppPackageState(downloads, state.releases)
    val repositoryContentListState = rememberLazyListState(
        initialFirstVisibleItemIndex = viewModel.contentScrollIndex,
        initialFirstVisibleItemScrollOffset = viewModel.contentScrollOffset
    )
    LaunchedEffect(viewModel, repositoryContentListState) {
        snapshotFlow {
            repositoryContentListState.firstVisibleItemIndex to
                repositoryContentListState.firstVisibleItemScrollOffset
        }
            .distinctUntilChanged()
            .collect { (index, offset) ->
                viewModel.saveContentScrollPosition(index, offset)
            }
    }

    when (workspacePage) {
        "manager" -> {
            BackHandler { workspacePage = "overview"; nativeSection = null }
            RepositoryDetailSectionScreen(repository = displayedRepository, section = nativeSection ?: RepoSection.Overview, onBack = { workspacePage = "overview"; nativeSection = null })
            return
        }
        "files" -> {
            BackHandler { workspacePage = "overview" }
            RepositoryFileManagerScreen(repository = displayedRepository, onBack = { workspacePage = "overview" })
            return
        }
    }

    val openUrl: (String) -> Unit = { url ->
        if (url.isNotBlank()) {
            nativeSection = when {
                url.contains("/issues", ignoreCase = true) -> RepoSection.Issues
                url.contains("/pulls", ignoreCase = true) -> RepoSection.Pulls
                url.contains("/actions", ignoreCase = true) -> RepoSection.Actions
                url.contains("/releases", ignoreCase = true) -> RepoSection.Releases
                url.contains("/tree/", ignoreCase = true) || url.contains("/blob/", ignoreCase = true) -> null
                else -> RepoSection.Code
            }
            workspacePage = if (url.contains("/tree/", ignoreCase = true) || url.contains("/blob/", ignoreCase = true)) "files" else "manager"
        }
    }

    val openGitHub: () -> Unit = {
        displayedRepository?.htmlUrl?.takeIf(String::isNotBlank)?.let { url ->
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: ActivityNotFoundException) {
                scope.launch { snackbar.showSnackbar("Unable to open GitHub") }
            } catch (_: IllegalArgumentException) {
                scope.launch { snackbar.showSnackbar("This GitHub link is not valid") }
            }
        }
    }

    val repositoryReady = displayedRepository != null && !state.loading && state.error == null
    Scaffold(
        snackbarHost = { SnackbarHost(snackbar) },
        topBar = {
            RepositoryWorkspaceTopBar(repository = displayedRepository, repositoryReady = repositoryReady, repositoryLoading = state.loading, repositoryHasError = state.error != null, onBack = onBack, onOpenManager = { nativeSection = RepoSection.Overview; workspacePage = "manager" }, onOpenFiles = { workspacePage = "files" }, onOpenGitHub = openGitHub, onOpenMoreOptions = onOpenMoreOptions, applicationStatus = appState?.statusLabel)
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            RepositoryHubContent(
                repository = displayedRepository,
                releases = state.releases,
                readme = state.readme,
                loading = state.loading,
                releasesLoading = state.releasesLoading,
                readmeLoading = state.readmeLoading,
                error = state.error,
                releasesError = state.releasesError,
                readmeError = state.readmeError,
                initialTag = initialTag,
                translationTarget = state.translationTarget,
                translatedBlocks = state.translatedBlocks,
                translationLoading = state.translationLoading,
                translationError = state.translationError,
                whatsNewTranslationTarget = state.whatsNewTranslationTarget,
                translatedReleaseTitle = state.translatedReleaseTitle,
                translatedReleaseBlocks = state.translatedReleaseBlocks,
                whatsNewTranslationLoading = state.whatsNewTranslationLoading,
                whatsNewTranslationError = state.whatsNewTranslationError,
                onSelectWhatsNewLanguage = viewModel::selectWhatsNewTranslationLanguage,
                onTranslateWhatsNew = viewModel::translateWhatsNew,
                onClearWhatsNewTranslation = viewModel::clearWhatsNewTranslation,
                onTranslate = viewModel::translateReadme,
                onClearTranslation = viewModel::clearTranslation,
                onRetry = viewModel::retry,
                onOpenUrl = openUrl,
                contributors = state.contributors,
                contributorsLoading = state.contributorsLoading,
                contributorsError = state.contributorsError,
                contentListState = repositoryContentListState,
                onDownload = { asset ->
                    val downloadUrl = asset.downloadUrl
                    val release = state.releases.firstOrNull { candidate -> candidate.assets.any { it.id == asset.id } }
                    downloadsViewModel.enqueue(
                        url = downloadUrl,
                        fileName = asset.name,
                        repositoryFullName = displayedRepository?.fullName,
                        releaseName = release?.name ?: release?.tagName,
                        releaseUrl = displayedRepository?.htmlUrl?.trimEnd('/')?.plus("/releases/tag/${release?.tagName}")?.takeIf { release != null },
                        assetId = asset.id,
                        expectedSha256 = ChecksumVerifier.parseGitHubSha256Digest(asset.digest),
                        fallbackUrl = asset.browserDownloadUrl?.takeIf { it.isNotBlank() && it != downloadUrl }
                    )
                    scope.launch { snackbar.showSnackbar("${asset.name} added to Downloads") }
                },
                onDownloadUrl = { url, fileName ->
                    downloadsViewModel.enqueue(
                        url = url,
                        fileName = fileName,
                        repositoryFullName = displayedRepository?.fullName
                    )
                    scope.launch { snackbar.showSnackbar("$fileName added to Downloads") }
                },
                modifier = Modifier.weight(1f)
            )
            appState?.let { installedApp ->
                RepositoryAppInstallPanel(
                    state = installedApp,
                    onInstall = { installRepositoryApk(context, installedApp).onFailure { problem -> scope.launch { snackbar.showSnackbar(problem.message ?: "Android could not open the package installer.") } } },
                    onEnableInstallPermission = { openRepositoryInstallPermissionSettings(context).onFailure { problem -> scope.launch { snackbar.showSnackbar(problem.message ?: "Android could not open installation settings.") } } },
                    onOpen = { openRepositoryApp(context, installedApp).onFailure { problem -> scope.launch { snackbar.showSnackbar(problem.message ?: "Android could not open this application.") } } },
                    onUninstall = { confirmUninstall = true }
                )
            }
        }
    }

    val uninstallTarget = appState
    if (confirmUninstall && uninstallTarget != null) {
        AlertDialog(
            onDismissRequest = { confirmUninstall = false },
            title = { Text("Uninstall ${uninstallTarget.appName}?") },
            text = { Text("Android will open its uninstall confirmation for ${uninstallTarget.packageName}. GitHub Rock cannot remove an app silently.") },
            confirmButton = { TextButton(onClick = { confirmUninstall = false; requestRepositoryAppUninstall(context, uninstallTarget).onFailure { problem -> scope.launch { snackbar.showSnackbar(problem.message ?: "Android could not open the uninstall screen.") } } }) { Text(tr("Continue")) } },
            dismissButton = { TextButton(onClick = { confirmUninstall = false }) { Text(tr("Cancel")) } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepositoryWorkspaceTopBar(repository: GitHubRepositoryModel?, repositoryReady: Boolean, repositoryLoading: Boolean, repositoryHasError: Boolean, onBack: () -> Unit, onOpenManager: () -> Unit, onOpenFiles: () -> Unit, onOpenGitHub: () -> Unit = {}, onOpenMoreOptions: () -> Unit = {}, applicationStatus: String? = null) {
    // Owner and repository name get separate lines so long owner names
    // (for example Sayanthrock-Developer) stay readable instead of truncating.
    val ownerName = repository?.fullName?.substringBefore('/', "")?.takeIf(String::isNotBlank)
    val repositoryName = repository?.fullName?.substringAfter('/', "")?.takeIf(String::isNotBlank)
        ?: repository?.fullName ?: "Repository"
    TopAppBar(
        title = {
            Column {
                ownerName?.let {
                    Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                }
                Text(repositoryName, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.Bold)
                Text(text = repository?.let { listOfNotNull(if (it.private) "Private" else "Public", it.defaultBranch, applicationStatus).joinToString(" · ") } ?: when { repositoryHasError -> "Repository unavailable"; repositoryLoading -> "Loading repository"; repositoryReady -> "Repository workspace"; else -> "Repository unavailable" }, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        navigationIcon = { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), contentDescription = tr("Back")) } },
        actions = {
            repository?.let {
                IconButton(onClick = onOpenManager, enabled = repositoryReady) { Icon(RockIcon.Code.vector(), contentDescription = tr("Manage repository")) }
                IconButton(onClick = onOpenFiles, enabled = repositoryReady) { Icon(RockIcon.FolderOpen.vector(), contentDescription = tr("Browse repository files")) }
                IconButton(onClick = onOpenGitHub, enabled = repositoryReady) { Icon(RockIcon.OpenInNew.vector(), contentDescription = tr("Open on GitHub")) }
                IconButton(onClick = onOpenMoreOptions) { Icon(RockIcon.Tune.vector(), contentDescription = tr("More options")) }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background)
    )
}

