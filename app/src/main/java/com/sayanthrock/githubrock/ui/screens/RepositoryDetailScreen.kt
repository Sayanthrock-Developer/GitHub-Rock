package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.ChecksumVerifier
import com.sayanthrock.githubrock.core.util.IssueFormFieldType
import com.sayanthrock.githubrock.core.util.IssueForms

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import coil3.compose.AsyncImage
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.ContentEntry
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.GitHubIssue
import com.sayanthrock.githubrock.core.model.PullRequestSummary
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.RepositoryInsights
import com.sayanthrock.githubrock.core.model.TrafficDay
import com.sayanthrock.githubrock.core.model.WorkflowJob
import com.sayanthrock.githubrock.core.model.WorkflowRun
import com.sayanthrock.githubrock.core.model.Workflow
import com.sayanthrock.githubrock.core.util.DiffLineKind
import com.sayanthrock.githubrock.core.util.MarkdownBlockKind
import com.sayanthrock.githubrock.core.util.MarkdownRenderer
import com.sayanthrock.githubrock.core.util.ReleaseNotes
import com.sayanthrock.githubrock.core.util.SourceArchiveDownload
import com.sayanthrock.githubrock.core.util.TextDiff
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.ContentTranslateText
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.RockExpressiveHeroCard
import com.sayanthrock.githubrock.ui.components.RockEyebrowLabel
import com.sayanthrock.githubrock.ui.components.RockFilterPill
import com.sayanthrock.githubrock.ui.components.CodeEditor
import com.sayanthrock.githubrock.ui.components.WorkflowLogViewer
import com.sayanthrock.githubrock.ui.theme.RockSpacing

@Composable
@OptIn(ExperimentalMaterial3Api::class)
fun RepositoryDetailScreen(
    repository: GitHubRepositoryModel?,
    onBack: () -> Unit,
    viewModel: RepositoryDetailViewModel = hiltViewModel(),
    initialExpandedReleaseId: Long? = null
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val downloadsViewModel: DownloadsViewModel = hiltViewModel()
    var mergePull by remember { mutableStateOf<PullRequestSummary?>(null) }
    var logJob by remember { mutableStateOf<WorkflowJob?>(null) }
    var runAction by remember { mutableStateOf<WorkflowRun?>(null) }
    var expandedRelease by remember(initialExpandedReleaseId) { mutableStateOf(initialExpandedReleaseId) }
    var dispatchWorkflow by remember { mutableStateOf<Workflow?>(null) }
    var selectedIssue by remember { mutableStateOf<GitHubIssue?>(null) }
    var issueCommentDraft by remember { mutableStateOf("") }
    var selectedPull by remember { mutableStateOf<PullRequestSummary?>(null) }
    var reviewDraft by remember { mutableStateOf("") }
    var showCreateIssue by remember { mutableStateOf(false) }
    var newIssueTitle by remember { mutableStateOf("") }
    var newIssueBody by remember { mutableStateOf("") }
    var selectedIssueTemplatePath by remember { mutableStateOf<String?>(null) }
    var issueFormError by remember { mutableStateOf<String?>(null) }
    val issueFormValues = remember { androidx.compose.runtime.mutableStateMapOf<String, String>() }
    val issueFormSelected = remember { androidx.compose.runtime.mutableStateMapOf<String, Set<String>>() }
    var showCreatePull by remember { mutableStateOf(false) }
    var newPullTitle by remember { mutableStateOf("") }
    var newPullHead by remember { mutableStateOf("") }
    var newPullBody by remember { mutableStateOf("") }
    var issueStateAction by remember { mutableStateOf<GitHubIssue?>(null) }
    var showIssueMetadata by remember { mutableStateOf(false) }
    var issueLabelsDraft by remember { mutableStateOf("") }
    var issueAssigneesDraft by remember { mutableStateOf("") }
    var issueMilestoneDraft by remember { mutableStateOf("") }
    var showForkConfirmation by remember { mutableStateOf(false) }
    var showCreateRelease by remember { mutableStateOf(false) }
    var newReleaseTag by remember { mutableStateOf("") }
    var newReleaseName by remember { mutableStateOf("") }
    var newReleaseNotes by remember { mutableStateOf("") }
    var newReleasePrerelease by remember { mutableStateOf(false) }
    var newReleasePublish by remember { mutableStateOf(false) }
    var newReleaseGenerateNotes by remember { mutableStateOf(false) }
    var newReleaseTargetBranch by remember { mutableStateOf("") }
    var publishReleaseTarget by remember { mutableStateOf<Release?>(null) }
    var deleteReleaseTarget by remember { mutableStateOf<Release?>(null) }
    var editReleaseTarget by remember { mutableStateOf<Release?>(null) }
    var editReleaseName by remember { mutableStateOf("") }
    var editReleaseNotes by remember { mutableStateOf("") }
    var editReleasePrerelease by remember { mutableStateOf(false) }
    var showNewFile by remember { mutableStateOf(false) }
    var newFilePath by remember { mutableStateOf("") }
    var fileMoveTarget by remember { mutableStateOf<ContentEntry?>(null) }
    var fileDeleteTarget by remember { mutableStateOf<ContentEntry?>(null) }
    var destinationPath by remember { mutableStateOf("") }
    var fileOperationBranch by remember { mutableStateOf("") }
    var fileOperationMessage by remember { mutableStateOf("") }
    var codeToolPath by remember { mutableStateOf<String?>(null) }
    var codeToolTab by remember { mutableStateOf(CodeToolTab.History) }
    var showCodeTools by remember { mutableStateOf(false) }
    LaunchedEffect(repository?.id, repository?.defaultBranch) {
        repository?.let { viewModel.setRepositoryDefaults(it.defaultBranch) }
    }
    state.reader?.let { reader ->
        RepositoryFileReaderPage(
            path = reader.path,
            content = reader.content,
            rawUrl = reader.rawUrl,
            sizeBytes = reader.sizeBytes,
            loading = state.loading,
            error = state.error,
            onBack = viewModel::closeReader,
            onEdit = {
                viewModel.closeReader()
                viewModel.openFile(reader.path)
            },
            onDownload = reader.rawUrl?.let { url ->
                {
                    downloadsViewModel.enqueue(
                        url = url,
                        fileName = reader.path.substringAfterLast('/').ifBlank { "download" },
                        repositoryFullName = repository?.fullName
                    )
                    Toast.makeText(context, "Added to Downloads", Toast.LENGTH_SHORT).show()
                }
            }
        )
        return
    }
    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(repository?.fullName ?: "Repository", fontWeight = FontWeight.Bold) },
            navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "Back") } },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background.copy(alpha = .92f))
        )
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = RockSpacing.screen, vertical = RockSpacing.xxs),
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
        ) {
            RepoSection.entries.forEach { section ->
                RockFilterPill(
                    selected = state.section == section,
                    label = section.title,
                    onClick = { viewModel.select(section) }
                )
            }
        }
        if (state.loading) AppLoadingIndicator(Modifier.fillMaxWidth(), compact = true)
        state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(16.dp)) }
        state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(horizontal = 16.dp)) }
        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 24.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state.section) {
                RepoSection.Overview -> item {
                    RockExpressiveHeroCard(contentPadding = PaddingValues(18.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            RockEyebrowLabel(tr("OVERVIEW"))
                            RepositoryDetailSelectableText(repository)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { viewModel.setRepositoryStarred(true) }, Modifier.weight(1f), shape = androidx.compose.foundation.shape.CircleShape) { Text(tr("Star")) }
                                OutlinedButton(onClick = { viewModel.setRepositoryStarred(false) }, Modifier.weight(1f), shape = androidx.compose.foundation.shape.CircleShape) { Text(tr("Unstar")) }
                                OutlinedButton(onClick = { showForkConfirmation = true }, Modifier.weight(1f), shape = androidx.compose.foundation.shape.CircleShape) { Text(tr("Fork") + " ${repository?.forks ?: 0}") }
                            }
                            FilledTonalButton(
                                onClick = {
                                    val details = buildString {
                                        append(repository?.name ?: "Repository")
                                        append("\n")
                                        append(repository?.fullName ?: "Repository")
                                        append("\n")
                                        append(repository?.description ?: "No repository description.")
                                        append("\nLanguage: ${repository?.language ?: "Not specified"}")
                                        append("\nDefault branch: ${repository?.defaultBranch ?: "main"}")
                                        append("\n${repository?.stars ?: 0} stars • ${repository?.forks ?: 0} forks • ${repository?.openIssues ?: 0} open issues")
                                    }
                                    val clipboard = context.getSystemService(ClipboardManager::class.java)
                                    clipboard?.setPrimaryClip(ClipData.newPlainText("Repository details", details))
                                    Toast.makeText(context, "Repository details copied", Toast.LENGTH_SHORT).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = androidx.compose.foundation.shape.CircleShape
                            ) {
                                Text(tr("Copy repository details"))
                            }
                            if (repository?.private == true) Text(tr("Private repository"), color = MaterialTheme.colorScheme.primary)
                            Text(
                                tr("Hash algorithm") + ": " + when {
                                    !state.hashAlgorithmLoaded -> tr("Checking…")
                                    state.hashAlgorithm != null -> state.hashAlgorithm?.label ?: tr("Unknown")
                                    else -> tr("Unknown")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                RepoSection.Code -> {
                    if (state.editor == null) {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(
                                        "Branch: ${state.currentBranch.ifBlank { repository?.defaultBranch ?: "main" }}",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    OutlinedButton(onClick = { showNewFile = true }) { Text(tr("New text file")) }
                                }
                                Row(
                                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(onClick = {
                                        codeToolPath = state.currentPath.takeIf { it.isNotBlank() }
                                        codeToolTab = CodeToolTab.History
                                        showCodeTools = true
                                    }) { Text(tr("History")) }
                                    OutlinedButton(onClick = {
                                        codeToolPath = null
                                        codeToolTab = CodeToolTab.Compare
                                        showCodeTools = true
                                    }) { Text(tr("Compare branches")) }
                                    // Source archive of the selected branch, queued in
                                    // Downloads with real progress/pause/cancel/remove.
                                    SourceArchiveDownload.Format.entries.forEach { format ->
                                        OutlinedButton(
                                            onClick = {
                                                val repo = repository ?: return@OutlinedButton
                                                val branch = state.currentBranch.ifBlank { repo.defaultBranch }
                                                downloadsViewModel.enqueue(
                                                    url = SourceArchiveDownload.archiveUrl(
                                                        repo.owner.login, repo.name, branch, format
                                                    ),
                                                    fileName = SourceArchiveDownload.fileName(repo.name, branch, format),
                                                    repositoryFullName = repo.fullName
                                                )
                                                Toast.makeText(context, "Added to Downloads", Toast.LENGTH_SHORT).show()
                                            },
                                            enabled = repository != null
                                        ) { Text(tr(format.label)) }
                                    }
                                }
                                if (state.branches.isNotEmpty()) {
                                    Row(
                                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        state.branches.forEach { branch ->
                                            FilterChip(
                                                selected = branch.name == state.currentBranch,
                                                onClick = { viewModel.selectBranch(branch.name) },
                                                label = { Text(branch.name) }
                                            )
                                        }
                                    }
                                }
                                Row(
                                    Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        if (state.currentPath.isBlank()) "Repository root" else state.currentPath,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (state.currentPath.isNotBlank()) {
                                        TextButton(onClick = viewModel::openParentDirectory) { Text(tr("Up one folder")) }
                                    }
                                }
                            }
                        }
                        items(state.contents, key = { it.path }) { entry ->
                            ListItem(
                                headlineContent = {
                                    Text(
                                        entry.name,
                                        color = if (entry.type == "dir") MaterialTheme.colorScheme.onSurface
                                        else MaterialTheme.colorScheme.primary,
                                        fontWeight = if (entry.type == "dir") FontWeight.Normal else FontWeight.SemiBold
                                    )
                                },
                                supportingContent = { Text(entry.path) },
                                leadingContent = { Icon(if (entry.type == "dir") Icons.Default.Folder else Icons.Default.Description, null) },
                                modifier = Modifier.fillMaxWidth().clickable {
                                    if (entry.type == "dir") viewModel.openDirectory(entry.path)
                                    else viewModel.openFileForReading(entry)
                                }
                            )
                            if (entry.type == "dir") {
                                TextButton(onClick = { viewModel.openDirectory(entry.path) }) { Text(tr("Open folder")) }
                            } else {
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { TextButton(onClick = { viewModel.openFileForReading(entry) }) { Text(tr("View file")) }; TextButton(onClick = { viewModel.openFile(entry.path) }) { Text(tr("Edit file")) } }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        codeToolPath = entry.path
                                        codeToolTab = CodeToolTab.History
                                        showCodeTools = true
                                    }) { Text(tr("History")) }
                                    TextButton(onClick = {
                                        codeToolPath = entry.path
                                        codeToolTab = CodeToolTab.Blame
                                        showCodeTools = true
                                    }) { Text(tr("Blame")) }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    TextButton(onClick = {
                                        fileMoveTarget = entry
                                        destinationPath = entry.path
                                        fileOperationBranch = "github-rock/move-${System.currentTimeMillis() / 1000}"
                                        fileOperationMessage = "Move ${entry.path}"
                                    }) { Text(tr("Rename / move")) }
                                    TextButton(onClick = {
                                        fileDeleteTarget = entry
                                        fileOperationBranch = "github-rock/delete-${System.currentTimeMillis() / 1000}"
                                        fileOperationMessage = "Delete ${entry.path}"
                                    }) { Text(tr("Delete file")) }
                                }
                            }
                        }
                    } else {
                        item {
                            CodeEditorCard(
                                editor = requireNotNull(state.editor),
                                loading = state.loading,
                                demo = repository?.id?.let { it < 0 } == true,
                                onContentChange = viewModel::updateEditorContent,
                                onClose = viewModel::closeEditor,
                                onSave = viewModel::saveEditor,
                                onSaveDirect = viewModel::saveEditorDirectly
                            )
                        }
                    }
                }
                RepoSection.Issues -> {
                    item { OutlinedButton(onClick = { showCreateIssue = true }, Modifier.fillMaxWidth()) { Text(tr("New issue")) } }
                    items(state.issues, key = { it.id }) { issue ->
                        SummaryCard("#${issue.number} ${issue.title}", "${issue.state} • ${issue.user.login} • ${issue.commentCount} comments")
                        TextButton(onClick = {
                            selectedIssue = issue
                            issueCommentDraft = ""
                            issueLabelsDraft = issue.labels.joinToString(", ") { it.name }
                            issueAssigneesDraft = issue.assignees.joinToString(", ") { it.login }
                            issueMilestoneDraft = issue.milestone?.number?.toString().orEmpty()
                            viewModel.loadIssueComments(issue.number)
                        }) { Text(tr("Open issue")) }
                    }
                }
                RepoSection.Pulls -> {
                    item {
                        CopilotCodeReviewCard(
                            repository = repository,
                            state = state.copilotReview,
                            busy = state.copilotReviewBusy,
                            onUpdate = viewModel::updateCopilotCodeReview,
                            onOpenUrl = { url ->
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                            }
                        )
                    }
                    item { OutlinedButton(onClick = { showCreatePull = true }, Modifier.fillMaxWidth()) { Text(tr("New pull request")) } }
                    items(state.pulls, key = { it.id }) { pull ->
                        SummaryCard(
                            "#${pull.number} ${pull.title}",
                            buildString {
                                if (pull.draft) append("Draft • ") else append("${pull.state} • ")
                                if (pull.autoMerge != null) append("Auto-merge on • ")
                                append(pull.user.login)
                            }
                        )
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(onClick = { selectedPull = pull; reviewDraft = ""; viewModel.loadPullReviews(pull.number) }) { Text(tr("Open reviews")) }
                            if (pull.state == "open" && pull.draft != true) {
                                TextButton(onClick = { mergePull = pull }) { Text(tr("Merge…")) }
                            }
                            if (pull.state == "open") {
                                TextButton(
                                    onClick = { viewModel.setPullDraft(pull.number, !pull.draft) },
                                    enabled = !state.loading
                                ) { Text(tr(if (pull.draft) "Ready for review" else "Convert to draft")) }
                                if (!pull.draft) {
                                    TextButton(
                                        onClick = { viewModel.setPullAutoMerge(pull.number, pull.autoMerge == null) },
                                        enabled = !state.loading
                                    ) { Text(tr(if (pull.autoMerge == null) "Turn on auto-merge" else "Turn off auto-merge")) }
                                }
                            }
                        }
                    }
                }
                RepoSection.Actions -> {
                    items(state.workflows, key = { it.id }) { workflow ->
                        SummaryCard(workflow.name, workflow.path)
                        TextButton(onClick = { dispatchWorkflow = workflow }) { Text(tr("Run workflow")) }
                    }
                    items(state.runs, key = { it.id }) { run ->
                        SummaryCard(run.displayTitle.ifBlank { run.name ?: "Workflow run" }, "${run.status} • ${run.conclusion ?: "pending"}")
                        if (run.htmlUrl.isNotBlank()) TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(run.htmlUrl))) } }) { Text(tr("Open on GitHub")) }
                        if (run.status == "in_progress" || run.status == "queued") TextButton(onClick = { runAction = run }) { Text(tr("Cancel")) }
                        if (run.conclusion == "failure" || run.conclusion == "cancelled") TextButton(onClick = { runAction = run }) { Text(tr("Rerun")) }
                    }
                    items(state.jobs, key = { it.id }) { job ->
                        SummaryCard(job.name, "${job.status} • ${job.conclusion ?: "running"} • ${job.steps.size} steps")
                        TextButton(onClick = { logJob = job; viewModel.loadJobLog(job.id) }) { Text(tr("View logs")) }
                    }
                    items(state.artifacts, key = { it.id }) { artifact ->
                        SummaryCard(artifact.name, "${artifact.sizeBytes / 1_048_576} MB • ${if (artifact.expired) "expired" else "available"}")
                        if (!artifact.expired) {
                            TextButton(onClick = {
                                downloadsViewModel.enqueue(artifact.archiveDownloadUrl, "${artifact.name}-${artifact.id}.zip")
                            }) { Text(tr("Download artifact")) }
                        }
                    }
                }
                RepoSection.Collaborators -> item {
                    RepositoryCollaboratorsSection(
                        state = state,
                        repositoryOwnerLogin = repository?.owner?.login,
                        onRefresh = { viewModel.select(RepoSection.Collaborators) },
                        onAddOrUpdate = viewModel::addOrUpdateCollaborator,
                        onRemove = viewModel::removeCollaborator,
                        onCancelInvitation = viewModel::cancelCollaboratorInvitation
                    )
                }
                RepoSection.Insights -> item {
                    RepositoryInsightsSection(
                        insights = state.insights,
                        loading = state.loading,
                        onRetry = { viewModel.select(RepoSection.Insights) },
                        onOpenUrl = { url ->
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        }
                    )
                }
                RepoSection.Security -> item {
                    RepositorySecuritySection(
                        repository = repository,
                        advisories = state.securityAdvisories,
                        securityPolicy = state.securityPolicy,
                        onOpenUrl = { url ->
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                        },
                        aiScan = state.aiScan,
                        aiScanBusy = state.aiScanBusy,
                        onSetWeeklyAiScan = viewModel::setWeeklyAiScan
                    )
                }
                RepoSection.Releases -> {
                    item { OutlinedButton(onClick = { newReleaseTargetBranch = repository?.defaultBranch.orEmpty(); showCreateRelease = true }, Modifier.fillMaxWidth()) { Text(tr("New release")) } }
                    items(state.releases, key = { it.id }) { release ->
                        SummaryCard(release.name ?: release.tagName, "${release.tagName} • ${release.assets.size} assets • ${release.assets.sumOf { it.downloadCount }} downloads")
                        TextButton(onClick = { expandedRelease = if (expandedRelease == release.id) null else release.id }) {
                            Text(if (expandedRelease == release.id) "Hide release notes" else "View release notes")
                        }
                        if (release.draft) {
                            TextButton(onClick = { publishReleaseTarget = release }, enabled = !state.loading) { Text(tr("Publish release")) }
                        }
                        if (expandedRelease == release.id) {
                            val notes = release.body?.takeIf(String::isNotBlank)
                            if (notes == null) {
                                Text("No release notes were provided.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                            } else {
                                MarkdownPreviewCard(remember(notes) { MarkdownRenderer.render(notes) })
                                ReleaseNotesActions(release.name ?: release.tagName, release.tagName, notes, release.htmlUrl)
                            }
                            Text("${if (release.draft) "Draft" else "Published"} • ${if (release.prerelease) "Prerelease" else "Stable"} • ${ReleaseNotes.formatPublishedIst(release.publishedAt) ?: "Not published"}", style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = { editReleaseTarget = release; editReleaseName = release.name.orEmpty(); editReleaseNotes = release.body.orEmpty(); editReleasePrerelease = release.prerelease }) { Text(tr("Edit release")) }
                            TextButton(onClick = { deleteReleaseTarget = release }) { Text(tr("Delete release")) }
                        }
                        // Source code archives for this release tag, like github.com.
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            SourceArchiveDownload.Format.entries.forEach { format ->
                                TextButton(onClick = {
                                    val repo = repository ?: return@TextButton
                                    val apiUrl = when (format) {
                                        SourceArchiveDownload.Format.ZIP -> release.zipballUrl
                                        SourceArchiveDownload.Format.TAR_GZ -> release.tarballUrl
                                    }?.takeIf(String::isNotBlank) ?: SourceArchiveDownload.archiveUrl(
                                        repo.owner.login, repo.name, release.tagName, format
                                    )
                                    downloadsViewModel.enqueue(
                                        url = apiUrl,
                                        fileName = SourceArchiveDownload.fileName(repo.name, release.tagName, format),
                                        repositoryFullName = repo.fullName,
                                        releaseName = release.name ?: release.tagName,
                                        releaseUrl = release.htmlUrl
                                    )
                                    Toast.makeText(context, "Added to Downloads", Toast.LENGTH_SHORT).show()
                                }) { Text(tr("Source code") + " (" + format.extension + ")") }
                            }
                        }
                        release.assets.forEach { asset ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(asset.name, style = MaterialTheme.typography.bodySmall)
                                    Text("${asset.downloadCount} downloads", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                TextButton(onClick = {
                                    val downloadUrl = if (repository?.private == true) {
                                        asset.downloadUrl
                                    } else {
                                        asset.browserDownloadUrl?.takeIf(String::isNotBlank) ?: asset.downloadUrl
                                    }
                                    downloadsViewModel.enqueue(
                                        url = downloadUrl,
                                        fileName = asset.name,
                                        repositoryFullName = repository?.fullName,
                                        releaseName = release.name ?: release.tagName,
                                        releaseUrl = release.htmlUrl,
                                        assetId = asset.id,
                                        expectedSha256 = ChecksumVerifier.parseGitHubSha256Digest(asset.digest),
                                        fallbackUrl = asset.browserDownloadUrl?.takeIf { it.isNotBlank() && it != downloadUrl }
                                    )
                                }) { Text(tr("Download")) }
                            }
                        }
                    }
                }
            }
        }
    }
    if (showCodeTools && repository != null) {
        CodeHistoryCompareBlameDialog(
            owner = repository.owner.login,
            repo = repository.name,
            branch = state.currentBranch.ifBlank { repository.defaultBranch },
            path = codeToolPath,
            initialTab = codeToolTab,
            onDismiss = { showCodeTools = false }
        )
    }
    mergePull?.let { pull ->
        AlertDialog(
            onDismissRequest = { mergePull = null },
            title = { Text("Merge pull request #${pull.number}?") },
            text = { Text(tr("GitHub will apply the default merge method. This action cannot be silently undone.")) },
            confirmButton = {
                TextButton(onClick = { mergePull = null; viewModel.mergePullRequest(pull.number) }) { Text(tr("Merge")) }
            },
            dismissButton = { TextButton(onClick = { mergePull = null }) { Text(tr("Cancel")) } }
        )
    }
    logJob?.let { job ->
        WorkflowLogViewer(
            title = "Logs • ${job.name}",
            log = state.jobLog,
            style = com.sayanthrock.githubrock.data.settings.LogDisplayStyle.Terminal,
            onDismiss = { logJob = null }
        )
    }
    runAction?.let { run ->
        val cancel = run.status == "in_progress" || run.status == "queued"
        AlertDialog(
            onDismissRequest = { runAction = null },
            title = { Text(if (cancel) "Cancel workflow?" else "Rerun workflow?") },
            text = { Text(if (cancel) "GitHub will stop this workflow run if cancellation is permitted." else "GitHub will start another run using the same workflow revision.") },
            confirmButton = { TextButton(onClick = { runAction = null; if (cancel) viewModel.cancelWorkflow(run.id) else viewModel.rerunWorkflow(run.id) }) { Text(if (cancel) "Cancel workflow" else "Rerun") } },
            dismissButton = { TextButton(onClick = { runAction = null }) { Text(tr("Keep")) } }
        )
    }
    dispatchWorkflow?.let { workflow ->
        AlertDialog(
            onDismissRequest = { dispatchWorkflow = null },
            title = { Text("Run ${workflow.name}?") },
            text = { Text(tr("GitHub will dispatch this workflow on the repository default branch. Any required workflow inputs must be configured in GitHub.")) },
            confirmButton = { TextButton(onClick = { dispatchWorkflow = null; viewModel.dispatchWorkflow(workflow.id, repository?.defaultBranch ?: "main") }) { Text(tr("Run")) } },
            dismissButton = { TextButton(onClick = { dispatchWorkflow = null }) { Text(tr("Cancel")) } }
        )
    }
    selectedIssue?.let { selected ->
        val issue = state.issues.firstOrNull { it.id == selected.id } ?: selected
        AlertDialog(
            onDismissRequest = { selectedIssue = null },
            title = { Text("#${issue.number} ${issue.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    issue.body?.takeIf(String::isNotBlank)?.let { ContentTranslateText(it) }
                        ?: Text("No issue description.")
                    if (issue.labels.isNotEmpty()) Text("Labels: ${issue.labels.joinToString { it.name }}", style = MaterialTheme.typography.bodySmall)
                    if (issue.assignees.isNotEmpty()) Text("Assignees: ${issue.assignees.joinToString { it.login }}", style = MaterialTheme.typography.bodySmall)
                    Text("Milestone: ${issue.milestone?.title ?: "None"}", style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Reactions: +1 ${issue.reactions.plusOne} • heart ${issue.reactions.heart} • rocket ${issue.reactions.rocket} • eyes ${issue.reactions.eyes}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        listOf("+1" to "+1", "heart" to "♥", "rocket" to "🚀", "eyes" to "👀").forEach { (reaction, label) ->
                            AssistChip(onClick = { viewModel.addIssueReaction(issue.number, reaction) }, label = { Text(label) })
                        }
                    }
                    Text(tr("Comments"), fontWeight = FontWeight.SemiBold)
                    if (state.issueComments.isEmpty()) Text(tr("No comments yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.issueComments.takeLast(4).forEach { comment ->
                        Text("${comment.user.login}: ${comment.body}", style = MaterialTheme.typography.bodySmall)
                        if (comment.body.isNotBlank()) {
                            ContentTranslateText(comment.body, showOriginal = false)
                        }
                    }
                    OutlinedTextField(
                        value = issueCommentDraft,
                        onValueChange = { issueCommentDraft = it },
                        label = { Text(tr("Add a comment")) },
                        minLines = 2,
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        issueLabelsDraft = issue.labels.joinToString(", ") { it.name }
                        issueAssigneesDraft = issue.assignees.joinToString(", ") { it.login }
                        issueMilestoneDraft = issue.milestone?.number?.toString().orEmpty()
                        showIssueMetadata = true
                    }) { Text(tr("Edit metadata")) }
                    TextButton(onClick = { viewModel.addIssueComment(issue.number, issueCommentDraft); issueCommentDraft = "" }) { Text(tr("Comment")) }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { issueStateAction = issue }) { Text(if (issue.state == "open") "Close issue" else "Reopen") }
                    TextButton(onClick = { selectedIssue = null }) { Text(tr("Close")) }
                }
            }
        )
    }
    if (showIssueMetadata) {
        AlertDialog(
            onDismissRequest = { showIssueMetadata = false },
            title = { Text(tr("Edit issue metadata")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Leave labels or assignees empty to clear them. Milestone accepts a number; separate multiple values with commas."), style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = issueLabelsDraft, onValueChange = { issueLabelsDraft = it }, label = { Text(tr("Labels")) }, singleLine = true)
                    OutlinedTextField(value = issueAssigneesDraft, onValueChange = { issueAssigneesDraft = it }, label = { Text(tr("Assignees (usernames)")) }, singleLine = true)
                    OutlinedTextField(value = issueMilestoneDraft, onValueChange = { issueMilestoneDraft = it }, label = { Text(tr("Milestone number")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    selectedIssue?.let { issue -> viewModel.updateIssueMetadata(issue.number, issueLabelsDraft, issueAssigneesDraft, issueMilestoneDraft) }
                    showIssueMetadata = false
                }) { Text(tr("Save metadata")) }
            },
            dismissButton = { TextButton(onClick = { showIssueMetadata = false }) { Text(tr("Cancel")) } }
        )
    }
    issueStateAction?.let { issue ->
        val closing = issue.state == "open"
        AlertDialog(
            onDismissRequest = { issueStateAction = null },
            title = { Text(if (closing) "Close issue #${issue.number}?" else "Reopen issue #${issue.number}?") },
            text = { Text(if (closing) "This changes the issue state on GitHub." else "This restores the issue to open state on GitHub.") },
            confirmButton = { TextButton(onClick = { issueStateAction = null; viewModel.updateIssueState(issue.number, if (closing) "closed" else "open"); selectedIssue = null }) { Text(if (closing) "Close issue" else "Reopen") } },
            dismissButton = { TextButton(onClick = { issueStateAction = null }) { Text(tr("Cancel")) } }
        )
    }
    selectedPull?.let { pull ->
        AlertDialog(
            onDismissRequest = { selectedPull = null },
            title = { Text("#${pull.number} ${pull.title}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Reviews"), fontWeight = FontWeight.SemiBold)
                    if (state.pullReviews.isEmpty()) Text(tr("No reviews yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    state.pullReviews.takeLast(4).forEach { review ->
                        Text("${review.user.login}: ${review.state}${review.body?.let { " • $it" }.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedTextField(
                        value = reviewDraft,
                        onValueChange = { reviewDraft = it },
                        label = { Text(tr("Review comment (optional)")) },
                        minLines = 2,
                        maxLines = 4
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { viewModel.submitPullReview(pull.number, "APPROVE", reviewDraft); reviewDraft = "" }) { Text(tr("Approve")) }
                    TextButton(onClick = { viewModel.submitPullReview(pull.number, "REQUEST_CHANGES", reviewDraft); reviewDraft = "" }) { Text(tr("Request changes")) }
                }
            },
            dismissButton = { TextButton(onClick = { selectedPull = null }) { Text(tr("Close")) } }
        )
    }
    if (showCreateIssue) {
        LaunchedEffect(Unit) { viewModel.loadIssueTemplates() }
        val selectedTemplate = state.issueTemplates.firstOrNull { it.path == selectedIssueTemplatePath }
        val titleRequiredText = tr("An issue title is required")
        val fillRequiredText = tr("Please fill in the required fields marked *")
        AlertDialog(
            onDismissRequest = { showCreateIssue = false },
            title = { Text(tr("New issue")) },
            text = {
                Column(
                    Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (state.issueTemplatesLoading) {
                        Text(tr("Loading issue templates..."))
                    }
                    state.issueTemplatesError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (state.issueTemplates.isNotEmpty()) {
                        Text(tr("Choose a template"), fontWeight = FontWeight.SemiBold)
                        if (state.blankIssuesEnabled) {
                            FilterChip(
                                selected = selectedTemplate == null,
                                onClick = {
                                    selectedIssueTemplatePath = null
                                    issueFormError = null
                                },
                                label = { Text(tr("Blank issue")) }
                            )
                        }
                        state.issueTemplates.forEach { template ->
                            FilterChip(
                                selected = selectedTemplate?.path == template.path,
                                onClick = {
                                    selectedIssueTemplatePath = template.path
                                    newIssueTitle = template.title
                                    newIssueBody = template.markdownBody
                                    issueFormValues.clear()
                                    issueFormSelected.clear()
                                    template.fields.forEach { field ->
                                        if (field.value.isNotBlank()) issueFormValues[field.id] = field.value
                                    }
                                    issueFormError = null
                                },
                                label = { Text(template.name) }
                            )
                            if (selectedTemplate?.path == template.path && template.description.isNotBlank()) {
                                Text(template.description, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    OutlinedTextField(value = newIssueTitle, onValueChange = { newIssueTitle = it }, label = { Text(tr("Title")) }, singleLine = true)
                    if (selectedTemplate == null || selectedTemplate.fields.isEmpty()) {
                        OutlinedTextField(value = newIssueBody, onValueChange = { newIssueBody = it }, label = { Text(tr("Description (optional)")) }, minLines = 3, maxLines = 6)
                    } else {
                        selectedTemplate.fields.forEach { field ->
                            when (field.type) {
                                IssueFormFieldType.Markdown -> {
                                    if (field.value.isNotBlank()) Text(field.value)
                                }
                                IssueFormFieldType.Input, IssueFormFieldType.Textarea -> {
                                    if (field.description.isNotBlank()) {
                                        Text(field.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                    OutlinedTextField(
                                        value = issueFormValues[field.id].orEmpty(),
                                        onValueChange = { issueFormValues[field.id] = it },
                                        label = { Text(field.label.ifBlank { field.id } + if (field.required) " *" else "") },
                                        placeholder = { if (field.placeholder.isNotBlank()) Text(field.placeholder) },
                                        singleLine = field.type == IssueFormFieldType.Input,
                                        minLines = if (field.type == IssueFormFieldType.Textarea) 3 else 1,
                                        maxLines = if (field.type == IssueFormFieldType.Textarea) 6 else 1
                                    )
                                }
                                IssueFormFieldType.Dropdown -> {
                                    Text(
                                        field.label.ifBlank { field.id } + if (field.required) " *" else "",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (field.description.isNotBlank()) {
                                        Text(field.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                    field.options.forEach { option ->
                                        val chosen = issueFormSelected[field.id].orEmpty()
                                        FilterChip(
                                            selected = option.label in chosen,
                                            onClick = {
                                                issueFormSelected[field.id] = when {
                                                    option.label in chosen -> chosen - option.label
                                                    field.multiple -> chosen + option.label
                                                    else -> setOf(option.label)
                                                }
                                            },
                                            label = { Text(option.label) }
                                        )
                                    }
                                }
                                IssueFormFieldType.Checkboxes -> {
                                    Text(
                                        field.label.ifBlank { field.id } + if (field.required) " *" else "",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (field.description.isNotBlank()) {
                                        Text(field.description, style = MaterialTheme.typography.bodySmall)
                                    }
                                    field.options.forEach { option ->
                                        val chosen = issueFormSelected[field.id].orEmpty()
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = option.label in chosen,
                                                onCheckedChange = { checked ->
                                                    issueFormSelected[field.id] =
                                                        if (checked) chosen + option.label else chosen - option.label
                                                }
                                            )
                                            Text(option.label + if (option.required) " *" else "")
                                        }
                                    }
                                }
                            }
                        }
                    }
                    issueFormError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val template = selectedTemplate
                    when {
                        newIssueTitle.isBlank() -> issueFormError = titleRequiredText
                        template != null && template.fields.isNotEmpty() &&
                            IssueForms.missingRequired(template, issueFormValues, issueFormSelected).isNotEmpty() ->
                            issueFormError = fillRequiredText
                        else -> {
                            val body = if (template != null && template.fields.isNotEmpty()) {
                                IssueForms.renderBody(template, issueFormValues, issueFormSelected)
                            } else newIssueBody
                            viewModel.createIssue(
                                newIssueTitle,
                                body,
                                template?.labels.orEmpty(),
                                template?.assignees.orEmpty()
                            )
                            newIssueTitle = ""
                            newIssueBody = ""
                            selectedIssueTemplatePath = null
                            issueFormValues.clear()
                            issueFormSelected.clear()
                            issueFormError = null
                            showCreateIssue = false
                        }
                    }
                }) { Text(tr("Create")) }
            },
            dismissButton = { TextButton(onClick = { showCreateIssue = false }) { Text(tr("Cancel")) } }
        )
    }
    if (showNewFile) {
        AlertDialog(
            onDismissRequest = { showNewFile = false },
            title = { Text(tr("New text file")) },
            text = {
                OutlinedTextField(
                    value = newFilePath,
                    onValueChange = { newFilePath = it },
                    label = { Text(tr("Relative path")) },
                    placeholder = { Text(tr("docs/notes.md")) },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.startNewFile(newFilePath.trim()); newFilePath = ""; showNewFile = false }) { Text(tr("Create")) }
            },
            dismissButton = { TextButton(onClick = { showNewFile = false }) { Text(tr("Cancel")) } }
        )
    }
    if (showCreatePull) {
        AlertDialog(
            onDismissRequest = { showCreatePull = false },
            title = { Text(tr("New pull request")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = newPullTitle, onValueChange = { newPullTitle = it }, label = { Text(tr("Title")) }, singleLine = true)
                    OutlinedTextField(value = newPullHead, onValueChange = { newPullHead = it }, label = { Text(tr("Source branch")) }, singleLine = true)
                    Text("Base branch: ${repository?.defaultBranch ?: "main"}", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = newPullBody, onValueChange = { newPullBody = it }, label = { Text(tr("Description (optional)")) }, minLines = 3, maxLines = 6)
                }
            },
            confirmButton = { TextButton(onClick = { viewModel.createPullRequest(newPullTitle, newPullHead, repository?.defaultBranch ?: "main", newPullBody); newPullTitle = ""; newPullHead = ""; newPullBody = ""; showCreatePull = false }) { Text(tr("Create")) } },
            dismissButton = { TextButton(onClick = { showCreatePull = false }) { Text(tr("Cancel")) } }
        )
    }
    if (showForkConfirmation) {
        repository?.let { repo ->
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
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    catch (_: Exception) { Toast.makeText(context, "Unable to open fork", Toast.LENGTH_SHORT).show() }
                },
                onDismiss = { showForkConfirmation = false }
            )
        }
    }
    if (showCreateRelease) {
        AlertDialog(
            onDismissRequest = { if (!state.loading) showCreateRelease = false },
            title = { Text(tr("New release")) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = newReleaseTag, onValueChange = { newReleaseTag = it }, label = { Text(tr("Tag")) }, singleLine = true)
                    Text(tr("Target branch for a new tag"), style = MaterialTheme.typography.bodySmall)
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val targetBranches = (listOf(repository?.defaultBranch.orEmpty()) + state.branches.map { it.name })
                            .filter { it.isNotBlank() }.distinct()
                        if (targetBranches.isEmpty()) {
                            Text(tr("Repository default branch"), style = MaterialTheme.typography.bodySmall)
                        }
                        targetBranches.forEach { branch ->
                            FilterChip(
                                selected = branch == newReleaseTargetBranch.ifBlank { repository?.defaultBranch.orEmpty() },
                                onClick = { newReleaseTargetBranch = branch },
                                label = { Text(branch) }
                            )
                        }
                    }
                    OutlinedTextField(value = newReleaseName, onValueChange = { newReleaseName = it }, label = { Text(tr("Release name (optional)")) }, singleLine = true)
                    OutlinedTextField(value = newReleaseNotes, onValueChange = { newReleaseNotes = it }, label = { Text(tr("Release notes (optional)")) }, minLines = 3, maxLines = 6)
                    TextButton(
                        onClick = {
                            viewModel.generateReleaseNotes(newReleaseTag) { generatedName, generatedBody ->
                                if (newReleaseName.isBlank()) newReleaseName = generatedName
                                newReleaseNotes = generatedBody
                            }
                        },
                        enabled = newReleaseTag.isNotBlank() && !state.loading
                    ) { Text(tr("Generate release notes")) }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = newReleaseGenerateNotes, onCheckedChange = { newReleaseGenerateNotes = it })
                        Text(tr("Auto-generate notes on GitHub when creating"))
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = newReleasePrerelease, onCheckedChange = { newReleasePrerelease = it })
                        Text(tr("Mark as prerelease"))
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = newReleasePublish, onCheckedChange = { newReleasePublish = it })
                        Text(tr("Publish immediately"))
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.createRelease(
                            newReleaseTag, newReleaseName, newReleaseNotes, newReleasePrerelease,
                            publishImmediately = newReleasePublish,
                            targetBranch = newReleaseTargetBranch,
                            generateReleaseNotes = newReleaseGenerateNotes
                        ) { created ->
                            // Only a confirmed create clears the form and closes;
                            // on failure the dialog stays open with the input intact.
                            if (created) {
                                newReleaseTag = ""; newReleaseName = ""; newReleaseNotes = ""
                                newReleasePrerelease = false; newReleasePublish = false
                                newReleaseGenerateNotes = false; showCreateRelease = false
                            }
                        }
                    },
                    enabled = newReleaseTag.isNotBlank() && !state.loading
                ) { Text(tr(if (newReleasePublish) "Publish release" else "Create draft")) }
            },
            dismissButton = { TextButton(onClick = { showCreateRelease = false }, enabled = !state.loading) { Text(tr("Cancel")) } }
        )
    }
    publishReleaseTarget?.let { release ->
        AlertDialog(
            onDismissRequest = { if (!state.loading) publishReleaseTarget = null },
            title = { Text("Publish ${release.tagName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("This publishes the draft release on GitHub. Everyone who can access this repository will be able to see it and download its assets."))
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.publishRelease(release) { published ->
                            if (published) publishReleaseTarget = null
                        }
                    },
                    enabled = !state.loading
                ) { Text(tr("Publish release")) }
            },
            dismissButton = { TextButton(onClick = { publishReleaseTarget = null }, enabled = !state.loading) { Text(tr("Cancel")) } }
        )
    }
    deleteReleaseTarget?.let { release ->
        AlertDialog(
            onDismissRequest = { deleteReleaseTarget = null },
            title = { Text("Delete ${release.tagName}?") },
            text = { Text(tr("This permanently deletes the GitHub release. Release assets may no longer be available to users.")) },
            confirmButton = { TextButton(onClick = { deleteReleaseTarget = null; viewModel.deleteRelease(release.id) }) { Text(tr("Delete release")) } },
            dismissButton = { TextButton(onClick = { deleteReleaseTarget = null }) { Text(tr("Cancel")) } }
        )
    }
    editReleaseTarget?.let { release ->
        AlertDialog(
            onDismissRequest = { if (!state.loading) editReleaseTarget = null },
            title = { Text("Edit ${release.tagName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = editReleaseName, onValueChange = { editReleaseName = it }, label = { Text(tr("Release name")) }, singleLine = true)
                    OutlinedTextField(value = editReleaseNotes, onValueChange = { editReleaseNotes = it }, label = { Text(tr("Release notes")) }, minLines = 3, maxLines = 6)
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = editReleasePrerelease, onCheckedChange = { editReleasePrerelease = it })
                        Text(tr("Mark as prerelease"))
                    }
                    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.updateRelease(release.id, editReleaseName, editReleaseNotes, release.draft, editReleasePrerelease) { saved ->
                            if (saved) editReleaseTarget = null
                        }
                    },
                    enabled = !state.loading
                ) { Text(tr("Save")) }
            },
            dismissButton = { TextButton(onClick = { editReleaseTarget = null }, enabled = !state.loading) { Text(tr("Cancel")) } }
        )
    }
    fileMoveTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { fileMoveTarget = null },
            title = { Text(tr("Rename or move file?")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("The file will be copied to the destination and the original removed on a new review branch."))
                    OutlinedTextField(value = destinationPath, onValueChange = { destinationPath = it }, label = { Text(tr("Destination path")) }, singleLine = true)
                    OutlinedTextField(value = fileOperationBranch, onValueChange = { fileOperationBranch = it }, label = { Text(tr("Review branch")) }, singleLine = true)
                    OutlinedTextField(value = fileOperationMessage, onValueChange = { fileOperationMessage = it }, label = { Text(tr("Commit message")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameOrMoveFile(entry.path, destinationPath, fileOperationBranch, fileOperationMessage)
                    fileMoveTarget = null
                }) { Text(tr("Open pull request")) }
            },
            dismissButton = { TextButton(onClick = { fileMoveTarget = null }) { Text(tr("Cancel")) } }
        )
    }
    fileDeleteTarget?.let { entry ->
        AlertDialog(
            onDismissRequest = { fileDeleteTarget = null },
            title = { Text("Delete ${entry.path}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("GitHub Rock will create a review branch and pull request. The default branch will not be changed automatically."))
                    OutlinedTextField(value = fileOperationBranch, onValueChange = { fileOperationBranch = it }, label = { Text(tr("Review branch")) }, singleLine = true)
                    OutlinedTextField(value = fileOperationMessage, onValueChange = { fileOperationMessage = it }, label = { Text(tr("Commit message")) }, singleLine = true)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteFile(entry.path, fileOperationBranch, fileOperationMessage)
                    fileDeleteTarget = null
                }) { Text(tr("Open pull request")) }
            },
            dismissButton = { TextButton(onClick = { fileDeleteTarget = null }) { Text(tr("Cancel")) } }
        )
    }
}

internal const val REPOSITORY_DETAIL_SELECTABLE_TEST_TAG = "repository-detail-overview-selectable"

@Composable
internal fun RepositoryDetailSelectableText(repository: GitHubRepositoryModel?) {
    SelectionContainer(modifier = Modifier.testTag(REPOSITORY_DETAIL_SELECTABLE_TEST_TAG)) {
        Text(
            text = buildAnnotatedString {
                withStyle(MaterialTheme.typography.titleLarge.toSpanStyle()) {
                    append(repository?.name ?: "Repository")
                }
                append("\n")
                append(repository?.fullName ?: "Repository")
                append("\n")
                withStyle(MaterialTheme.typography.bodyLarge.toSpanStyle().copy(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                    append(repository?.description ?: "No repository description.")
                }
                append("\n")
                append("Language: ${repository?.language ?: "Not specified"}")
                append("\n")
                append("Default branch: ${repository?.defaultBranch ?: "main"}")
                append("\n")
                append("${repository?.stars ?: 0} stars • ${repository?.forks ?: 0} forks • ${repository?.openIssues ?: 0} open issues")
            },
            modifier = Modifier.fillMaxWidth()
        )
    }
}


@Composable
private fun RepositoryInsightsSection(
    insights: RepositoryInsights?,
    loading: Boolean,
    onRetry: () -> Unit,
    onOpenUrl: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(tr("Insights"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(
            tr("Views, clones, popular pages and referrers cover the last 14 days on GitHub. Contributors are public."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        if (insights == null) {
            if (loading) {
                AppLoadingIndicator(Modifier.fillMaxWidth(), compact = true)
            } else {
                Text(tr("Insights have not loaded yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = onRetry) { Text(tr("Try again")) }
            }
        } else {
        insights.trafficError?.let { error ->
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Traffic not available"), fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                    Text(error, style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = onRetry) { Text(tr("Try again")) }
                }
            }
        }
        insights.views?.let { views ->
            TrafficCard(
                title = tr("Views (14 days)"),
                total = views.count,
                uniques = views.uniques,
                days = views.views,
                uniqueLabel = tr("unique visitors")
            )
        }
        insights.clones?.let { clones ->
            TrafficCard(
                title = tr("Clones (14 days)"),
                total = clones.count,
                uniques = clones.uniques,
                days = clones.clones,
                uniqueLabel = tr("unique cloners")
            )
        }
        if (insights.trafficError == null || insights.popularPaths.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Popular pages"), fontWeight = FontWeight.Bold)
                    if (insights.popularPaths.isEmpty()) {
                        Text(tr("No popular pages in the last 14 days."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        insights.popularPaths.forEach { page ->
                            Column {
                                Text(page.title.ifBlank { page.path }, fontWeight = FontWeight.SemiBold, maxLines = 2)
                                Text(
                                    "${page.path} • ${page.count} views • ${page.uniques} unique",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        if (insights.trafficError == null || insights.popularReferrers.isNotEmpty()) {
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tr("Popular referrers"), fontWeight = FontWeight.Bold)
                    if (insights.popularReferrers.isEmpty()) {
                        Text(tr("No referrers in the last 14 days."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        insights.popularReferrers.forEach { referrer ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(referrer.referrer, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                                Text(
                                    "${referrer.count} views • ${referrer.uniques} unique",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Contributors"), fontWeight = FontWeight.Bold)
                when {
                    insights.contributorsError != null && insights.contributors.isEmpty() -> {
                        Text(insights.contributorsError, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = onRetry) { Text(tr("Try again")) }
                    }
                    insights.contributors.isEmpty() ->
                        Text(tr("No contributors yet."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    else -> insights.contributors.forEach { contributor ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (contributor.avatarUrl.isNotBlank()) {
                                AsyncImage(
                                    model = contributor.avatarUrl,
                                    contentDescription = "${contributor.login} avatar",
                                    modifier = Modifier.size(36.dp).clip(RoundedCornerShape(50)),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Column(Modifier.weight(1f)) {
                                Text(contributor.login, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${contributor.contributions} contributions",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                onOpenUrl(contributor.htmlUrl.ifBlank { "https://github.com/${contributor.login}" })
                            }) { Text(tr("Open")) }
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
private fun TrafficCard(
    title: String,
    total: Int,
    uniques: Int,
    days: List<TrafficDay>,
    uniqueLabel: String
) {
    GlassCard(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.Bold)
            Text(
                "$total total • $uniques $uniqueLabel",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (days.isEmpty()) {
                Text(tr("No daily traffic in the last 14 days."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                val maxCount = days.maxOf { it.count }.coerceAtLeast(1)
                days.forEach { day ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(day.timestamp.substringBefore('T'), style = MaterialTheme.typography.bodySmall)
                            Text(
                                "${day.count} • ${day.uniques} unique",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Box(
                            Modifier.fillMaxWidth().height(6.dp)
                                .clip(RoundedCornerShape(50))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        ) {
                            Box(
                                Modifier.fillMaxWidth(day.count.toFloat() / maxCount).height(6.dp)
                                    .clip(RoundedCornerShape(50))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryCard(title: String, subtitle: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.lg), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))) {
        Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(width = 4.dp, height = 36.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, fontWeight = FontWeight.Bold, maxLines = 2)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CodeEditorCard(
    editor: FileEditorState,
    loading: Boolean,
    demo: Boolean,
    onContentChange: (String) -> Unit,
    onClose: () -> Unit,
    onSave: (String, String) -> Unit,
    onSaveDirect: (String) -> Unit
) {
    var featureBranch by remember(editor.path) { mutableStateOf("github-rock/edit-${System.currentTimeMillis() / 1000}") }
    var commitMessage by remember(editor.path) { mutableStateOf("Update ${editor.path}") }
    var showDiff by remember(editor.path) { mutableStateOf(true) }
    var showMarkdownPreview by remember(editor.path) { mutableStateOf(editor.path.endsWith(".md", true) || editor.path.endsWith(".markdown", true) || editor.path.endsWith(".mdx", true)) }
    // Direct commit is opt-in per edit; the pull-request flow stays default.
    // `== false` also keeps this correct if branch protection becomes
    // unknown (null) instead of a plain Boolean.
    var commitDirectly by remember(editor.path, editor.branch) { mutableStateOf(false) }
    var showDirectConfirm by remember(editor.path) { mutableStateOf(false) }
    var showCloseConfirm by remember(editor.path) { mutableStateOf(false) }
    val canCommitDirectly = editor.branchProtected == false && editor.branch.isNotBlank()
    val changed = editor.content != editor.originalContent
    val isMarkdown = editor.path.endsWith(".md", ignoreCase = true) || editor.path.endsWith(".markdown", ignoreCase = true) || editor.path.endsWith(".mdx", ignoreCase = true)
    val markdownBlocks = remember(editor.content) { MarkdownRenderer.render(editor.content) }
    val diff = remember(editor.originalContent, editor.content) {
        TextDiff.unified(editor.originalContent, editor.content)
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(editor.path, style = MaterialTheme.typography.titleLarge)
            Text(
                when {
                    editor.branchProtected == true ->
                        "Protected default branch: changes require review."
                    commitDirectly && canCommitDirectly ->
                        "This will commit directly to ${editor.branch}. No pull request will be opened."
                    editor.branchProtected == null ->
                        "Branch protection could not be checked. Changes are still isolated on a new branch before the pull request."
                    else ->
                        "Changes are still isolated on a new branch before the pull request."
                },
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text("${editor.content.length} characters • ${if (changed) "unsaved changes" else "unchanged"}", style = MaterialTheme.typography.bodySmall)
            if (isMarkdown) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showMarkdownPreview = !showMarkdownPreview }) {
                        Text(if (showMarkdownPreview) "Edit Markdown" else "Preview Markdown")
                    }
                    if (changed) TextButton(onClick = { showDiff = !showDiff }) { Text(if (showDiff) "Hide diff" else "Show diff") }
                }
            }
            if (showMarkdownPreview && isMarkdown) {
                MarkdownPreviewCard(markdownBlocks)
            } else {
                if (changed) {
                    if (!isMarkdown) {
                        TextButton(onClick = { showDiff = !showDiff }) {
                            Text(if (showDiff) "Hide diff" else "Show diff")
                        }
                    }
                    if (showDiff) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)
                        ) {
                            Column(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                                diff.take(MAX_VISIBLE_DIFF_LINES).forEach { line ->
                                    val background = when (line.kind) {
                                        DiffLineKind.Added -> MaterialTheme.colorScheme.tertiary.copy(alpha = .18f)
                                        DiffLineKind.Removed -> MaterialTheme.colorScheme.error.copy(alpha = .18f)
                                        DiffLineKind.Context -> androidx.compose.ui.graphics.Color.Transparent
                                    }
                                    Text(
                                        text = "${line.prefix()}${line.text}",
                                        modifier = Modifier.fillMaxWidth().background(background).padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                                    )
                                }
                                if (diff.size > MAX_VISIBLE_DIFF_LINES) {
                                    Text(tr("Diff truncated for readability."), modifier = Modifier.padding(8.dp), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                CodeEditor(
                    fileName = editor.path,
                    content = editor.content,
                    onContentChange = onContentChange,
                    enabled = !loading
                )
            }
            if (canCommitDirectly) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(tr("Commit directly to") + " ${editor.branch}")
                        Text(
                            tr("Skip the review branch and pull request."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = commitDirectly,
                        onCheckedChange = { commitDirectly = it },
                        enabled = !loading
                    )
                }
            }
            if (!commitDirectly || !canCommitDirectly) {
                OutlinedTextField(
                    value = featureBranch,
                    onValueChange = { featureBranch = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(tr("Review branch")) }
                )
            }
            OutlinedTextField(
                value = commitMessage,
                onValueChange = { commitMessage = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text(tr("Commit message")) }
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { if (changed) showCloseConfirm = true else onClose() },
                    modifier = Modifier.weight(1f)
                ) { Text(tr("Close")) }
                Button(
                    onClick = {
                        if (commitDirectly && canCommitDirectly) showDirectConfirm = true
                        else onSave(featureBranch, commitMessage)
                    },
                    enabled = changed && editor.pullRequestUrl == null && !loading &&
                        commitMessage.isNotBlank() &&
                        ((commitDirectly && canCommitDirectly) || featureBranch.isNotBlank()),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        when {
                            loading -> "Saving…"
                            editor.pullRequestUrl != null -> "Pull request created"
                            commitDirectly && canCommitDirectly -> "Commit directly"
                            else -> "Open pull request"
                        }
                    )
                }
            }
            if (showDirectConfirm) {
                AlertDialog(
                    onDismissRequest = { showDirectConfirm = false },
                    title = { Text(tr("Commit directly to") + " ${editor.branch}?") },
                    text = {
                        Text(
                            tr("This writes") + " ${editor.path} " +
                                tr("straight to") + " ${editor.branch} " +
                                tr("with no review branch or pull request.")
                        )
                    },
                    confirmButton = {
                        TextButton(onClick = {
                            showDirectConfirm = false
                            onSaveDirect(commitMessage)
                        }) { Text(tr("Commit directly")) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDirectConfirm = false }) { Text(tr("Cancel")) }
                    }
                )
            }
            if (showCloseConfirm) {
                AlertDialog(
                    onDismissRequest = { showCloseConfirm = false },
                    title = { Text(tr("Discard unsaved changes?")) },
                    text = { Text(tr("Your edits to") + " ${editor.path} " + tr("have not been saved.")) },
                    confirmButton = {
                        TextButton(onClick = {
                            showCloseConfirm = false
                            onClose()
                        }) { Text(tr("Discard")) }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCloseConfirm = false }) { Text(tr("Keep editing")) }
                    }
                )
            }
            editor.pullRequestUrl?.let { url ->
                val context = LocalContext.current
                TextButton(onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }) { Text(tr("Open created pull request")) }
            }
        }
    }
}

@Composable
private fun MarkdownPreviewCard(blocks: List<com.sayanthrock.githubrock.core.util.MarkdownBlock>) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f)
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val emojiRegex = remember { Regex("^([\\u2700-\\u27BF]|[\\uE000-\\uF8FF]|\\uD83C[\\uDC00-\\uDFFF]|\\uD83D[\\uDC00-\\uDFFF]|[\\u2011-\\u26FF]|\\uD83E[\\uDD10-\\uDDFF])\\s+(.*)") }
            blocks.forEach { block ->
                when (block.kind) {
                    MarkdownBlockKind.Heading -> {
                        val text = block.text
                        val match = emojiRegex.find(text)
                        val style = when (block.level) {
                            1 -> MaterialTheme.typography.headlineSmall
                            2 -> MaterialTheme.typography.titleLarge
                            else -> MaterialTheme.typography.titleMedium
                        }
                        if (match != null) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = androidx.compose.foundation.shape.CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = match.groupValues[1],
                                        modifier = Modifier.padding(10.dp),
                                        style = style
                                    )
                                }
                                Text(
                                    text = match.groupValues[2],
                                    style = style
                                )
                            }
                        } else {
                            Text(
                                text,
                                style = style
                            )
                        }
                    }
                    MarkdownBlockKind.Bullet -> Text("• ${block.text}")
                    MarkdownBlockKind.Quote -> Text("> ${block.text}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    MarkdownBlockKind.Code -> Surface(color = MaterialTheme.colorScheme.background.copy(alpha = .7f)) {
                        Text(block.text, Modifier.fillMaxWidth().padding(10.dp), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace)
                    }
                    MarkdownBlockKind.Divider -> HorizontalDivider()
                    MarkdownBlockKind.Image -> AsyncImage(
                        model = block.url,
                        contentDescription = block.text,
                        modifier = Modifier.fillMaxWidth(),
                        contentScale = ContentScale.FillWidth
                    )
                    MarkdownBlockKind.Paragraph -> Text(block.text)
                }
            }
        }
    }
}

private fun com.sayanthrock.githubrock.core.util.DiffLine.prefix(): String = when (kind) {
    DiffLineKind.Added -> "+ "
    DiffLineKind.Removed -> "- "
    DiffLineKind.Context -> "  "
}

private const val MAX_VISIBLE_DIFF_LINES = 240
