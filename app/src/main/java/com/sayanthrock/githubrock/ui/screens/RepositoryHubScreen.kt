package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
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
import com.sayanthrock.githubrock.core.navigation.GitHubExternalLinkLauncher
import com.sayanthrock.githubrock.core.util.ChecksumVerifier
import com.sayanthrock.githubrock.ui.icons.RockIcon
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/** Native repository workspace. GitHub browsing stays inside GitHub Rock; only the explicit external action opens GitHub. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RepositoryHubScreen(
    repository: GitHubRepositoryModel?,
    onBack: () -> Unit,
    initialTag: String? = null,
    initialSectionName: String? = null,
    initialTargetId: String? = null,
    viewModel: RepositoryHubViewModel = hiltViewModel(),
    downloadsViewModel: DownloadsViewModel = hiltViewModel(),
    installedAppsViewModel: RepositoryInstalledAppsViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val installedByRepo by installedAppsViewModel.installedByRepo.collectAsStateWithLifecycle()
    val downloads by downloadsViewModel.downloads.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var workspacePage by rememberSaveable { mutableStateOf("overview") }
    var nativeSectionName by rememberSaveable { mutableStateOf<String?>(null) }
    // Notification / search deep link: open the exact native section
    // (issues, pulls, releases, actions, code) inside the app.
    LaunchedEffect(initialSectionName, initialTargetId) {
        val section = when (initialSectionName?.lowercase()) {
            "issues" -> RepoSection.Issues
            "pulls", "pull" -> RepoSection.Pulls
            "releases", "release" -> RepoSection.Releases
            "actions" -> RepoSection.Actions
            "insights", "traffic" -> RepoSection.Insights
            "code", "discussions", "discussion", "commits", "commit" -> RepoSection.Code
            "collaborators", "collaborator" -> RepoSection.Collaborators
            else -> null
        }
        if (section != null) {
            nativeSectionName = when (initialSectionName?.lowercase()) {
                "discussions", "discussion" -> "Discussions"
                "commits", "commit" -> "Commits"
                else -> section.name
            }
            workspacePage = "manager"
        }
    }
    val nativeSection = RepoSection.entries.firstOrNull { it.name == nativeSectionName }
    var showOptionsSheet by rememberSaveable { mutableStateOf(false) }
    var showUnlinkConfirm by rememberSaveable { mutableStateOf(false) }
    var showForkSheet by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(state.actionMessage) {
        state.actionMessage?.let { message ->
            snackbar.showSnackbar(message)
            viewModel.consumeActionMessage()
        }
    }
    LaunchedEffect(repository?.id) { viewModel.start(repository) }
    val displayedRepository = state.repository ?: repository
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
            BackHandler { workspacePage = "overview"; nativeSectionName = null }
            RepositoryDetailSectionScreen(repository = displayedRepository, section = nativeSection ?: RepoSection.Overview, initialTargetId = initialTargetId, sectionNameOverride = nativeSectionName, onBack = { workspacePage = "overview"; nativeSectionName = null })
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
            nativeSectionName = when {
                url.contains("/issues", ignoreCase = true) -> RepoSection.Issues.name
                url.contains("/pulls", ignoreCase = true) -> RepoSection.Pulls.name
                url.contains("/actions", ignoreCase = true) -> RepoSection.Actions.name
                url.contains("/releases", ignoreCase = true) -> RepoSection.Releases.name
                url.contains("/tree/", ignoreCase = true) || url.contains("/blob/", ignoreCase = true) -> null
                else -> RepoSection.Code.name
            }
            workspacePage = if (url.contains("/tree/", ignoreCase = true) || url.contains("/blob/", ignoreCase = true)) "files" else "manager"
        }
    }

    val openGitHub: () -> Unit = {
        val repoUrl = displayedRepository?.htmlUrl?.takeIf(String::isNotBlank)
            ?: displayedRepository?.fullName?.takeIf(String::isNotBlank)?.let { "https://github.com/$it" }
        if (repoUrl == null) {
            scope.launch { snackbar.showSnackbar("Repository link is not available yet") }
        } else if (!GitHubExternalLinkLauncher.open(context, repoUrl)) {
            scope.launch { snackbar.showSnackbar("Unable to open GitHub") }
        }
    }

    val shareRepository: () -> Unit = {
        val repoUrl = displayedRepository?.htmlUrl?.takeIf(String::isNotBlank)
        if (repoUrl == null) {
            scope.launch { snackbar.showSnackbar("Repository link is not available yet") }
        }
        repoUrl?.let { url ->
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, url)
                putExtra(Intent.EXTRA_SUBJECT, displayedRepository.fullName)
            }
            try {
                context.startActivity(Intent.createChooser(sendIntent, "Share repository"))
            } catch (_: ActivityNotFoundException) {
                scope.launch { snackbar.showSnackbar("No app available to share") }
            }
        }
    }

    val repositoryReady = displayedRepository != null && !state.loading && state.error == null
    Scaffold(
        snackbarHost = {
            SnackbarHost(
                snackbar,
                Modifier.padding(bottom = com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current)
            )
        },
        topBar = {
            RepositoryWorkspaceTopBar(repository = displayedRepository, repositoryReady = repositoryReady, repositoryLoading = state.loading, repositoryHasError = state.error != null, onBack = onBack, onOpenManager = { nativeSectionName = RepoSection.Overview.name; workspacePage = "manager" }, onOpenFiles = { workspacePage = "files" }, isFavourite = state.isFavourite, onToggleFavourite = viewModel::toggleFavourite, onOpenOptionsSheet = { showOptionsSheet = true })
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
                initialReleaseId = if (initialSectionName?.lowercase() in listOf("releases", "release")) initialTargetId?.toLongOrNull() else null,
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
                installedStatus = normalizeRepoFullName(displayedRepository?.fullName)?.let(installedByRepo::get),
                offlineSavedAtEpochMillis = state.offlineSavedAtEpochMillis,
                downloads = downloads,
                isTracked = state.linkedTrackedAppId != null,
                onTrackRepo = {
                    val repoStatus = normalizeRepoFullName(displayedRepository?.fullName)?.let(installedByRepo::get)
                    val latestRelease = state.releases.firstOrNull { !it.draft }
                    viewModel.trackRepository(
                        packageName = repoStatus?.packageName,
                        installedVersionName = repoStatus?.versionName,
                        latestVersionName = latestRelease?.tagName,
                        latestReleaseUrl = latestRelease?.htmlUrl
                    )
                },
                onInstallDownload = { item ->
                    downloadsViewModel.installDownload(item) { message ->
                        scope.launch { snackbar.showSnackbar(message) }
                    }
                },
                onUninstallPackage = { pkg ->
                    requestPackageUninstall(context, pkg).onFailure { err ->
                        scope.launch { snackbar.showSnackbar(err.message ?: "Unable to uninstall application.") }
                    }
                },
                onDownload = { asset ->
                    val primaryUrl = asset.browserDownloadUrl?.takeIf(String::isNotBlank) ?: asset.downloadUrl
                    val fallbackUrl = asset.downloadUrl.takeIf { it.isNotBlank() && it != primaryUrl }
                        ?: asset.browserDownloadUrl?.takeIf { it.isNotBlank() && it != primaryUrl }
                    val release = state.releases.firstOrNull { candidate -> candidate.assets.any { it.id == asset.id } }
                    downloadsViewModel.enqueue(
                        url = primaryUrl,
                        fileName = asset.name,
                        repositoryFullName = displayedRepository?.fullName,
                        releaseName = release?.name ?: release?.tagName,
                        releaseUrl = displayedRepository?.htmlUrl?.trimEnd('/')?.plus("/releases/tag/${release?.tagName}")?.takeIf { release != null },
                        assetId = asset.id,
                        expectedSha256 = ChecksumVerifier.parseGitHubSha256Digest(asset.digest),
                        fallbackUrl = fallbackUrl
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
        }
    }

    if (showOptionsSheet) {
        RepositoryOptionsSheet(
            repositoryName = displayedRepository?.fullName,
            isStarred = state.isStarred == true,
            starBusy = state.starBusy,
            isFavourite = state.isFavourite,
            isLinked = state.linkedTrackedAppId != null,
            onDismiss = { showOptionsSheet = false },
            onOpenRepository = { showOptionsSheet = false; openGitHub() },
            onToggleStar = { showOptionsSheet = false; viewModel.toggleStar() },
            onToggleFavourite = { showOptionsSheet = false; viewModel.toggleFavourite() },
            onShare = { showOptionsSheet = false; shareRepository() },
            onTrackUpdates = {
                showOptionsSheet = false
                val repoStatus = normalizeRepoFullName(displayedRepository?.fullName)?.let(installedByRepo::get)
                val latestRelease = state.releases.firstOrNull { !it.draft }
                viewModel.trackRepository(
                    packageName = repoStatus?.packageName,
                    installedVersionName = repoStatus?.versionName,
                    latestVersionName = latestRelease?.tagName,
                    latestReleaseUrl = latestRelease?.htmlUrl
                )
            },
            onCopyLink = {
                showOptionsSheet = false
                val repoUrl = displayedRepository?.htmlUrl?.takeIf(String::isNotBlank)
                if (repoUrl == null) {
                    scope.launch { snackbar.showSnackbar("Repository link is not available yet") }
                } else {
                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                    clipboard?.setPrimaryClip(ClipData.newPlainText("Repository link", repoUrl))
                    scope.launch { snackbar.showSnackbar("Repository link copied") }
                }
            },
            onFork = { showOptionsSheet = false; showForkSheet = true },
            forkCount = displayedRepository?.forks ?: 0,
            isFork = displayedRepository?.fork == true,
            onSyncFork = { showOptionsSheet = false; showForkSheet = true },
            onRefresh = { showOptionsSheet = false; viewModel.retry(); viewModel.refreshStarAndLinkState() },
            onUnlink = { showOptionsSheet = false; if (state.linkedTrackedAppId != null) showUnlinkConfirm = true else viewModel.unlinkFromRepo() }
        )
    }

    if (showForkSheet) {
        displayedRepository?.let { repo ->
            ForkRepositorySheet(
                repository = repo,
                owners = state.forkOwners,
                ownersLoading = state.forkOwnersLoading,
                busy = state.forkBusy,
                error = state.forkError,
                createdFork = state.createdFork,
                onLoadOwners = viewModel::loadForkOwners,
                onCreateFork = viewModel::createFork,
                onSyncFork = viewModel::syncFork,
                onOpenFork = { url ->
                    if (!GitHubExternalLinkLauncher.open(context, url)) {
                        scope.launch { snackbar.showSnackbar("Unable to open fork") }
                    }
                },
                onDismiss = { showForkSheet = false }
            )
        }
    }

    if (showUnlinkConfirm) {
        AlertDialog(
            onDismissRequest = { showUnlinkConfirm = false },
            title = { Text(tr("Unlink from this repo")) },
            text = { Text(tr("Remove the tracked app link to this repository? Update checks for it will stop.")) },
            confirmButton = {
                TextButton(onClick = { showUnlinkConfirm = false; viewModel.unlinkFromRepo() }) { Text(tr("Unlink")) }
            },
            dismissButton = {
                TextButton(onClick = { showUnlinkConfirm = false }) { Text(tr("Cancel")) }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RepositoryOptionsSheet(
    repositoryName: String?,
    isStarred: Boolean,
    starBusy: Boolean,
    isFavourite: Boolean,
    isLinked: Boolean,
    onDismiss: () -> Unit,
    onOpenRepository: () -> Unit,
    onToggleStar: () -> Unit,
    onToggleFavourite: () -> Unit,
    onShare: () -> Unit,
    onTrackUpdates: () -> Unit = {},
    onCopyLink: () -> Unit,
    onFork: () -> Unit,
    forkCount: Int,
    isFork: Boolean,
    onSyncFork: () -> Unit,
    onRefresh: () -> Unit,
    onUnlink: () -> Unit
) {
    // Liquid-glass themes use translucent surface colours; a menu sheet must
    // stay fully opaque so page content never shows through its rows.
    val sheetColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = sheetColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = Color.Black.copy(alpha = 0.55f)
    ) {
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = 16.dp)) {
            Text(
                tr("Repository options"),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 4.dp)
            )
            repositoryName?.takeIf(String::isNotBlank)?.let { name ->
                Text(
                    name,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp)
                )
            }
            RepositoryOptionRow(RockIcon.OpenInNew, tr("Open repository"), onOpenRepository)
            RepositoryOptionRow(RockIcon.Star, if (isStarred) tr("Unstar") else tr("Star"), onToggleStar, selected = isStarred, enabled = !starBusy)
            RepositoryOptionRow(RockIcon.Favorite, if (isFavourite) tr("Remove favourite") else tr("Favorite"), onToggleFavourite, selected = isFavourite)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(role = Role.Button, onClick = onShare).padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(20.dp))
                Text(tr("Share repository"), style = MaterialTheme.typography.bodyLarge)
            }
            RepositoryOptionRow(RockIcon.Copy, tr("Copy repository link"), onCopyLink)
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = !isLinked, role = Role.Button, onClick = onTrackUpdates).padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.VerifiedUser,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (isLinked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.width(20.dp))
                Column {
                    Text(
                        if (isLinked) tr("Tracking updates in GitHub Rock") else tr("Track updates in GitHub Rock"),
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (isLinked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        tr("Built-in release checks without external apps"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            RepositoryOptionRow(RockIcon.Sync, tr("Fork") + " $forkCount", onFork)
            if (isFork) RepositoryOptionRow(RockIcon.Refresh, tr("Sync fork with upstream"), onSyncFork)
            RepositoryOptionRow(RockIcon.Refresh, tr("Refresh"), onRefresh)
            HorizontalDivider(Modifier.padding(horizontal = 24.dp, vertical = 8.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = isLinked, role = Role.Button, onClick = onUnlink).padding(horizontal = 24.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.Default.LinkOff,
                    contentDescription = null,
                    modifier = Modifier.size(24.dp),
                    tint = if (isLinked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
                Spacer(Modifier.width(20.dp))
                Text(
                    if (isLinked) tr("Unlink from this repo") else tr("Unlink from this repo (not linked)"),
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isLinked) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
                )
            }
        }
    }
}

@Composable
private fun RepositoryOptionRow(icon: RockIcon, label: String, onClick: () -> Unit, selected: Boolean = false, enabled: Boolean = true) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 24.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            icon.vector(selected),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
        Spacer(Modifier.width(20.dp))
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
        )
    }
}

@Composable
private fun CircularOverlayButton(onClick: () -> Unit, contentDescription: String, enabled: Boolean = true, content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier.size(36.dp).clip(CircleShape).clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 1f)
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun RepositoryWorkspaceTopBar(repository: GitHubRepositoryModel?, repositoryReady: Boolean, repositoryLoading: Boolean, repositoryHasError: Boolean, onBack: () -> Unit, onOpenManager: () -> Unit, onOpenFiles: () -> Unit, isFavourite: Boolean = false, onToggleFavourite: () -> Unit = {}, onOpenOptionsSheet: () -> Unit = {}) {
    // Owner and repository name get separate lines so long owner names
    // (for example Sayanthrock-Developer) stay readable instead of truncating.
    val ownerName = repository?.fullName?.substringBefore('/', "")?.takeIf(String::isNotBlank)
    val repositoryName = repository?.fullName?.substringAfter('/', "")?.takeIf(String::isNotBlank)
        ?: repository?.fullName ?: "Repository"
    TopAppBar(
        title = {
            Column {
                // Two compact lines only, so the repository name keeps
                // the widest possible space beside the action icons.
                Text(
                    text = listOfNotNull(ownerName, repository?.let { if (it.private) "Private" else "Public" }, repository?.defaultBranch).joinToString(" · ").ifBlank { when { repositoryHasError -> "Repository unavailable"; repositoryLoading -> "Loading repository"; repositoryReady -> "Repository workspace"; else -> "Repository unavailable" } },
                    maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold
                )
                Text(repositoryName, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            }
        },
        navigationIcon = {
            CircularOverlayButton(onClick = onBack, contentDescription = tr("Back")) {
                Icon(RockIcon.Back.vector(), contentDescription = tr("Back"))
            }
        },
        actions = {
            repository?.let {
                IconButton(onClick = onOpenManager, enabled = repositoryReady, modifier = Modifier.size(36.dp)) { Icon(RockIcon.Code.vector(), contentDescription = tr("Manage repository")) }
                IconButton(onClick = onOpenFiles, enabled = repositoryReady, modifier = Modifier.size(36.dp)) { Icon(RockIcon.FolderOpen.vector(), contentDescription = tr("Browse repository files")) }
                CircularOverlayButton(onClick = onToggleFavourite, contentDescription = if (isFavourite) tr("Remove favourite") else tr("Favorite")) {
                    Icon(
                        RockIcon.Favorite.vector(isFavourite),
                        contentDescription = if (isFavourite) tr("Remove favourite") else tr("Favorite"),
                        tint = if (isFavourite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(4.dp))
                CircularOverlayButton(onClick = onOpenOptionsSheet, contentDescription = tr("Repository options")) {
                    Icon(Icons.Default.MoreVert, contentDescription = tr("Repository options"))
                }
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0.94f),
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.97f),
        )
    )
}

