package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.notifications.NotificationPermission
import com.sayanthrock.githubrock.core.translation.tr

import android.Manifest
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.ActionsCache
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.formatActionsCacheSize
import com.sayanthrock.githubrock.core.model.WorkflowArtifact
import com.sayanthrock.githubrock.core.model.WorkflowDisplayState
import com.sayanthrock.githubrock.core.model.WorkflowJob
import com.sayanthrock.githubrock.core.model.WorkflowRun
import com.sayanthrock.githubrock.core.model.WorkflowStep
import com.sayanthrock.githubrock.core.model.displayState
import com.sayanthrock.githubrock.core.model.formatRunTime
import com.sayanthrock.githubrock.core.model.runTime
import com.sayanthrock.githubrock.core.util.AndroidArtifactType
import com.sayanthrock.githubrock.core.util.AndroidWorkflowGenerator
import com.sayanthrock.githubrock.core.util.BuildRunTracker
import com.sayanthrock.githubrock.core.util.WorkflowPreviewHealth
import com.sayanthrock.githubrock.core.util.WorkflowPreviewInspector
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.AppLoadingIndicator
import com.sayanthrock.githubrock.ui.components.M3ExpressiveWavyProgress
import com.sayanthrock.githubrock.ui.components.RockExpressiveHeroCard
import com.sayanthrock.githubrock.ui.components.RockFilterPill
import com.sayanthrock.githubrock.ui.components.RockScreenHeroHeader
import com.sayanthrock.githubrock.ui.components.RockStatTile
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.components.StandardSectionHeader
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.motion.RockReveal
import com.sayanthrock.githubrock.ui.motion.LiveIslandPayload
import com.sayanthrock.githubrock.ui.motion.LocalLiveIslandController
import com.sayanthrock.githubrock.ui.motion.ProvideNoPlatformOverscroll
import com.sayanthrock.githubrock.ui.motion.RockFloatingHeaderBar
import com.sayanthrock.githubrock.ui.motion.RockProgressiveBlurHeaderBox
import com.sayanthrock.githubrock.ui.motion.elasticOverscroll
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.coerceAtLeast
import java.util.Locale

@Composable
fun BuildsScreen(
    mode: AppMode,
    repositories: List<GitHubRepositoryModel>,
    runs: List<WorkflowRun>,
    onSelectRepository: (GitHubRepositoryModel) -> Unit,
    onOpenRepository: (GitHubRepositoryModel) -> Unit = {},
    onOpenRun: (GitHubRepositoryModel, WorkflowRun) -> Unit = { _, _ -> },
    initialRepository: GitHubRepositoryModel? = null,
    initialRunId: Long? = null,
    viewModel: BuildsViewModel = hiltViewModel(),
    appearanceViewModel: AppearanceViewModel = hiltViewModel()
) {
    val actionState by viewModel.state.collectAsStateWithLifecycle()
    val preferences by appearanceViewModel.state.collectAsStateWithLifecycle()
    val downloadsViewModel: DownloadsViewModel = hiltViewModel()
    val liveIsland = LocalLiveIslandController.current
    var selectedRepository by remember(repositories, initialRepository?.id) {
        mutableStateOf(initialRepository?.let { initial -> repositories.firstOrNull { it.id == initial.id } ?: initial } ?: repositories.firstOrNull())
    }
    var filter by remember { mutableStateOf(BuildFilter.All) }
    var selectedRunId by remember(initialRunId) { mutableStateOf(initialRunId) }
    val requestedRunId = initialRunId.takeIf { selectedRepository?.id == initialRepository?.id }
    val repositoryRuns = actionState.recentRuns
    val selectedRun = selectedRunId?.let { id -> repositoryRuns.firstOrNull { it.id == id } ?: actionState.run?.takeIf { it.id == id } }
    val selectedRepo = selectedRepository

    LaunchedEffect(mode, selectedRepository?.id, requestedRunId) {
        if (mode == AppMode.Connected && selectedRepository != null) {
            viewModel.loadAndroidBuild(requireNotNull(selectedRepository), requestedRunId)
            viewModel.loadActionsCaches(requireNotNull(selectedRepository))
        } else {
            viewModel.resetBuild()
        }
    }

    val visibleRuns = remember(repositoryRuns, filter) {
        repositoryRuns.filter { run ->
            when (filter) {
                BuildFilter.All -> true
                BuildFilter.Running -> run.displayState() !in setOf(WorkflowDisplayState.Success, WorkflowDisplayState.Failed, WorkflowDisplayState.Cancelled)
                BuildFilter.Failed -> run.displayState() == WorkflowDisplayState.Failed
                BuildFilter.Success -> run.displayState() == WorkflowDisplayState.Success
            }
        }
    }
    val health = remember(repositoryRuns, actionState.artifacts) {
        buildHealthSummary(repositoryRuns, actionState.artifacts.size)
    }

    val listState = rememberLazyListState()
    val density = LocalDensity.current
    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    val topHeaderPadding = with(density) { headerHeightPx.toDp() }.coerceAtLeast(74.dp)
    val scrollOffsetPx = {
        if (listState.firstVisibleItemIndex > 0) 240f
        else listState.firstVisibleItemScrollOffset.toFloat()
    }

    RockProgressiveBlurHeaderBox(
        scrollOffsetPx = scrollOffsetPx,
        headerContent = {
            RockFloatingHeaderBar(
                title = tr("Builds"),
                eyebrow = tr("GITHUB ACTIONS"),
                subtitle = tr("Workflows, runs and artifacts"),
                scrollOffsetPx = scrollOffsetPx,
                modifier = Modifier.onSizeChanged { headerHeightPx = it.height.toFloat() },
            )
        },
        bodyContent = {
            ProvideNoPlatformOverscroll {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .elasticOverscroll(Orientation.Vertical),
                    contentPadding = PaddingValues(
                        start = RockSpacing.screen,
                        top = topHeaderPadding + RockSpacing.xs,
                        end = RockSpacing.screen,
                        bottom = RockSpacing.md + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current,
                    ),
                    verticalArrangement = Arrangement.spacedBy(if (preferences.compactCards) RockSpacing.xs else RockSpacing.md)
                ) {
                    item { RockReveal(1) { BuildsSectionHeader("Overview") } }
            item { RockReveal(1) { BuildSummary(health, preferences) } }
            item { RockReveal(2) { BuildFilterRow(filter) { filter = it } } }
            item {
                RockReveal(3) {
                    RepositoryPicker(repositories, selectedRepository, preferences.repositoryManager) {
                        selectedRepository = it
                        onSelectRepository(it)
                    }
                }
            }
            selectedRepo?.let { repo ->
                item {
                    RockReveal(4) {
                        OutlinedButton(
                            onClick = { onOpenRepository(repo) },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = preferences.repositoryManager
                        ) {
                            Icon(Icons.Default.Code, null)
                            Spacer(Modifier.width(RockSpacing.xs))
                            Text(if (preferences.repositoryManager) "Open repository manager" else "Repository manager disabled")
                        }
                    }
                }
            }
            actionState.message?.let { item { RockReveal(4) { StatusMessageCard(it, false, preferences) } } }
            actionState.error?.let { item { RockReveal(4) { StatusMessageCard(it, true, preferences) } } }
            item { RockReveal(5) { BuildsSectionHeader("Build tools") } }
            item { RockReveal(5) { WorkflowCodePanel(actionState, preferences) } }
            item {
                RockReveal(6) {
                    val refreshingBuildMsg = tr("Refreshing GitHub Actions run")
                    val dispatchingBuildMsg = tr("Dispatching workflow on")
                    BuildExecutionPanel(
                        mode = mode,
                        repository = selectedRepo,
                        actionState = actionState,
                        preferences = preferences,
                        onRefresh = {
                            selectedRepo?.let { repo ->
                                liveIsland?.show(
                                    LiveIslandPayload(
                                        title = repo.name,
                                        subtitle = refreshingBuildMsg,
                                        isSuccess = true,
                                        holdMillis = 2_400L,
                                    )
                                )
                                viewModel.loadAndroidBuild(repo)
                            }
                        },
                        onDispatch = { ref ->
                            selectedRepo?.let { repo ->
                                liveIsland?.show(
                                    LiveIslandPayload(
                                        title = repo.name,
                                        subtitle = "$dispatchingBuildMsg $ref",
                                        isSuccess = true,
                                    )
                                )
                                viewModel.dispatchAndroidBuild(repo, ref)
                            }
                        },
                        onCreateWorkflowPullRequest = { branch, yaml, artifact ->
                            selectedRepo?.let { viewModel.createWorkflowPullRequest(it, branch, yaml, artifact) }
                        }
                    ) { artifact ->
                        selectedRepo?.let { repo ->
                            downloadsViewModel.enqueue(artifact.archiveDownloadUrl, "${repo.name}-${artifact.name}-${artifact.id}.zip")
                        }
                    }
                }
            }
            item { RockReveal(7) { BuildsSectionHeader("Actions caches") } }
            item {
                RockReveal(7) {
                    ActionsCachesPanel(
                        mode = mode,
                        repository = selectedRepo,
                        actionState = actionState,
                        preferences = preferences,
                        onRefresh = { selectedRepo?.let { viewModel.loadActionsCaches(it) } },
                        onDelete = { cache -> selectedRepo?.let { viewModel.deleteActionsCache(it, cache) } }
                    )
                }
            }
            item { RockReveal(7) { BuildsSectionHeader("Activity") } }
            item {
                RockReveal(7) {
                    BuildAuditLog(
                        runs = repositoryRuns,
                        selectedRunId = selectedRunId,
                        artifacts = actionState.artifacts,
                        preferences = preferences,
                        onOpenRun = { selectedRunId = it }
                    )
                }
            }
            item { RockReveal(8) { BuildsSectionHeader("Recent runs") } }
            if (visibleRuns.isEmpty()) {
                item { RockReveal(8) { GlassCard { Text(tr("No runs match this filter."), color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
            } else {
                itemsIndexed(visibleRuns, key = { _, run -> run.id }) { index, run ->
                    RockReveal(index + 8) {
                        RecentRunCard(run, preferences) { selectedRunId = run.id }
                    }
                }
            }
                }
            }
        }
    )

    if (selectedRun != null && selectedRepo != null) {
        RunDetailsDialog(
            run = selectedRun,
            repository = selectedRepo,
            jobs = actionState.jobs,
            artifacts = actionState.artifacts,
            preferences = preferences,
            onDismiss = { selectedRunId = null },
            onOpenFullDetails = {
                selectedRunId = null
                onOpenRun(selectedRepo, selectedRun)
            },
            detailsLoaded = actionState.run?.id == selectedRun.id,
            onRefresh = { viewModel.loadAndroidBuild(selectedRepo, selectedRun.id) },
            onRerun = { viewModel.rerunRun(selectedRepo, selectedRun.id) },
            onRerunFailedJobs = { viewModel.rerunFailedJobs(selectedRepo, selectedRun.id) },
            onCancel = { viewModel.cancelRun(selectedRepo, selectedRun.id) },
            onDownload = { artifact ->
                downloadsViewModel.enqueue(artifact.archiveDownloadUrl, "${selectedRepo.name}-${artifact.name}-${artifact.id}.zip")
            }
        )
    }
}

@Composable
private fun BuildsHeader() {
    RockScreenHeroHeader(
        title = tr("Builds"),
        eyebrow = tr("GITHUB ACTIONS"),
        subtitle = tr("GitHub Actions · Workflows, runs and artifacts")
    )
}

@Composable
private fun BuildsSectionHeader(title: String) {
    StandardSectionHeader(title = title)
}

private enum class BuildFilter(val label: String) { All("All"), Running("Running"), Failed("Failed"), Success("Success") }
private data class BuildHealthSummary(
    val running: Int,
    val failed: Int,
    val successful: Int,
    val cancelled: Int,
    val artifacts: Int,
    val successRate: Int?,
    val status: String,
    val recentBuilds: String,
    val lastBuild: String,
    val ciChecks: String
)

private fun buildHealthSummary(runs: List<WorkflowRun>, artifactCount: Int): BuildHealthSummary {
    val states = runs.map { it.displayState() }
    val running = states.count { it !in setOf(WorkflowDisplayState.Success, WorkflowDisplayState.Failed, WorkflowDisplayState.Cancelled) }
    val failed = states.count { it == WorkflowDisplayState.Failed }
    val successful = states.count { it == WorkflowDisplayState.Success }
    val cancelled = states.count { it == WorkflowDisplayState.Cancelled }
    val completed = successful + failed + cancelled
    val successRate = completed.takeIf { it > 0 }?.let { successful * 100 / it }
    val latest = runs.maxByOrNull { it.id }
    val latestState = latest?.displayState()
    val status = when {
        failed > 0 -> "Needs attention"
        running > 0 -> "In progress"
        successful > 0 -> "Healthy"
        else -> "No data"
    }
    val recentBuilds = when {
        runs.isEmpty() -> "No recent builds"
        failed > 0 -> "Failures detected"
        running > 0 -> "Builds in progress"
        cancelled > 0 -> "Passing with cancellations"
        else -> "All passing"
    }
    val lastBuild = when (latestState) {
        WorkflowDisplayState.Success -> "Passed"
        WorkflowDisplayState.Failed -> "Failed"
        WorkflowDisplayState.Cancelled -> "Cancelled"
        null -> "No recent build"
        else -> latestState.name.replace('_', ' ').lowercase(Locale.ROOT).replaceFirstChar { it.uppercase(Locale.ROOT) }
    }
    val ciChecks = when (latestState) {
        WorkflowDisplayState.Success -> "Passing"
        WorkflowDisplayState.Failed -> "Failing"
        WorkflowDisplayState.Cancelled -> "Cancelled"
        null -> "No data"
        else -> "Running"
    }
    return BuildHealthSummary(running, failed, successful, cancelled, artifactCount, successRate, status, recentBuilds, lastBuild, ciChecks)
}

@Composable
private fun BuildSummary(health: BuildHealthSummary, preferences: AppearancePreferences) {
    val statusAccent = when {
        !preferences.statusColors -> MaterialTheme.colorScheme.primary
        health.failed > 0 -> MaterialTheme.colorScheme.error
        health.running > 0 -> MaterialTheme.colorScheme.primary
        health.successful > 0 -> statusColor(false, true, preferences)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    RockExpressiveHeroCard(
        contentPadding = PaddingValues(if (preferences.compactCards) RockSpacing.sm else RockSpacing.md)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(if (preferences.compactCards) RockSpacing.xs else RockSpacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Surface(Modifier.size(if (preferences.compactCards) 40.dp else 46.dp), shape = RoundedCornerShape(RockRadius.md), color = statusAccent.copy(alpha = .16f), border = BorderStroke(1.dp, statusAccent.copy(alpha = .35f))) {
                    Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Build, null, tint = statusAccent) }
                }
                Column(Modifier.weight(1f)) {
                    Text(tr("Build health"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(health.status, style = MaterialTheme.typography.labelLarge, color = statusAccent, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
                Surface(Modifier.size(10.dp), shape = CircleShape, color = statusAccent) {}
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                RockStatTile("Success", health.successRate?.let { "$it%" } ?: "—", Modifier.weight(1f), accent = statusAccent)
                RockStatTile("Failed", health.failed.toString(), Modifier.weight(1f), accent = if (health.failed > 0 && preferences.statusColors) MaterialTheme.colorScheme.error else if (health.failed > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                RockStatTile("CI", health.ciChecks, Modifier.weight(1f), accent = statusAccent)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                RockStatTile("Recent", health.recentBuilds, Modifier.weight(1.4f), accent = statusAccent)
                RockStatTile("Artifacts", if (health.artifacts > 0) "Available" else "None", Modifier.weight(1f), accent = if (health.artifacts > 0) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun BuildFilterRow(selected: BuildFilter, onFilter: (BuildFilter) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
    ) {
        BuildFilter.values().forEach { filter ->
            RockFilterPill(
                selected = selected == filter,
                label = filter.label,
                onClick = { onFilter(filter) }
            )
        }
    }
}

@Composable
private fun RepositoryPicker(repositories: List<GitHubRepositoryModel>, selected: GitHubRepositoryModel?, enabled: Boolean, onSelect: (GitHubRepositoryModel) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        BuildsSectionHeader("Repository")
        if (repositories.isEmpty()) {
            GlassCard(contentPadding = PaddingValues(RockSpacing.md)) {
                Text(tr("No repositories are available in this workspace."), style = MaterialTheme.typography.bodySmall)
            }
        } else {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)
            ) {
                repositories.forEach { repo ->
                    FilterChip(
                        selected = selected?.id == repo.id,
                        enabled = enabled,
                        onClick = { onSelect(repo) },
                        shape = CircleShape,
                        label = { Text(repo.name, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        leadingIcon = if (selected?.id == repo.id) {
                            { Icon(Icons.Default.Build, null, Modifier.size(16.dp)) }
                        } else null,
                        modifier = Modifier.heightIn(min = 40.dp)
                    )
                }
            }
            if (!enabled) {
                Text(tr("Repository manager is off in Account settings, so the active Builds repository cannot be changed."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun StatusMessageCard(message: String, problem: Boolean, preferences: AppearancePreferences) {
    val accent = statusColor(problem, !problem, preferences)
    GlassCard {
        Row(horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (problem) Icons.Default.ErrorOutline else Icons.Default.CheckCircle, null, tint = accent)
            Text(message, color = accent)
        }
    }
}

@Composable
private fun WorkflowCodePanel(actionState: BuildsActionState, preferences: AppearancePreferences) {
    if (!preferences.workflowPreview) {
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                Text(tr("Workflow code"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(tr("Workflow preview is off in Account settings, so workflow source and health information are hidden."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
        return
    }
    val clipboard = LocalClipboardManager.current
    val source = actionState.workflowSource.orEmpty()
    val report = remember(source, actionState.run, actionState.jobs, actionState.workflowSourceError) {
        WorkflowPreviewInspector.inspect(source, actionState.run, actionState.jobs, actionState.workflowSourceError)
    }
    GlassCard(contentPadding = PaddingValues(0.dp)) {
        Column {
            Column(Modifier.padding(RockSpacing.md), verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    Surface(Modifier.size(48.dp), shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.primary.copy(alpha = .14f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = .35f))) {
                        Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.Code, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                        Text(tr("WORKFLOW"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        Text(tr("Workflow code"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(actionState.workflowSourcePath ?: "No active workflow path", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                WorkflowHealthFrame(report.health, report.title, report.detail, preferences)
            }
            HorizontalDivider()
            when {
                actionState.workflowSourceLoading -> LoadingRow("Loading real workflow code…")
                source.isBlank() -> Text(actionState.workflowSourceError ?: "No active workflow code is available.", Modifier.padding(RockSpacing.md))
                else -> WorkflowCodeViewer(source, preferences.compactCards)
            }
            OutlinedButton({ clipboard.setText(AnnotatedString(source)) }, Modifier.fillMaxWidth().padding(RockSpacing.md).heightIn(min = 52.dp), enabled = source.isNotBlank() && preferences.fileTools, shape = RoundedCornerShape(50)) {
                Icon(Icons.Default.ContentCopy, null)
                Spacer(Modifier.width(RockSpacing.xs))
                Text(if (preferences.fileTools) tr("Copy workflow code") else tr("File tools disabled"))
            }
        }
    }
}

@Composable
private fun WorkflowHealthFrame(health: WorkflowPreviewHealth, title: String, detail: String, preferences: AppearancePreferences) {
    val accent = when (health) {
        WorkflowPreviewHealth.Healthy -> statusColor(false, true, preferences)
        WorkflowPreviewHealth.Problem -> statusColor(true, false, preferences)
        WorkflowPreviewHealth.Running -> MaterialTheme.colorScheme.primary
        WorkflowPreviewHealth.Unknown -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.lg), color = accent.copy(alpha = .14f), border = BorderStroke(1.dp, accent.copy(alpha = .5f))) {
        Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Info, title, tint = accent)
            Column(Modifier.weight(1f)) {
                Text(title, color = accent, fontWeight = FontWeight.Bold)
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun WorkflowCodeViewer(source: String, compact: Boolean) {
    val numbered = remember(source) { source.lineSequence().mapIndexed { index, line -> "${(index + 1).toString().padStart(3, ' ')}  $line" }.joinToString("\n") }
    Box(Modifier.fillMaxWidth().heightIn(max = if (compact) 220.dp else 300.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
        SelectionContainer { Text(numbered, Modifier.padding(RockSpacing.sm), fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall, softWrap = false) }
    }
}

@Composable
private fun BuildExecutionPanel(
    mode: AppMode,
    repository: GitHubRepositoryModel?,
    actionState: BuildsActionState,
    preferences: AppearancePreferences,
    onRefresh: () -> Unit,
    onDispatch: (String) -> Unit,
    onCreateWorkflowPullRequest: (String, String, AndroidArtifactType) -> Unit = { _, _, _ -> },
    onDownload: (WorkflowArtifact) -> Unit
) {
    var ref by remember(repository?.id) { mutableStateOf(repository?.defaultBranch ?: "main") }
    val context = LocalContext.current
    var notificationsAllowed by remember(context) {
        mutableStateOf(NotificationPermission.canPost(context))
    }
    var notificationDeniedInSession by rememberSaveable { mutableStateOf(false) }
    var pendingRef by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) notificationDeniedInSession = true
        notificationsAllowed = NotificationPermission.canPost(context)
        pendingRef?.let(onDispatch)
        pendingRef = null
    }
    // Returning from system notification settings must refresh the banner.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = NotificationPermission.canPost(context)
    }
    val notificationAction = NotificationPermission.decideAction(
        state = NotificationPermission.state(context),
        deniedInSession = notificationDeniedInSession,
        showRationale = NotificationPermission.showRationale(context)
    )
    val dispatch: (String) -> Unit = { selectedRef ->
        if (notificationAction == NotificationPermission.Action.REQUEST_PERMISSION) {
            // Ask once before dispatching so the completion notification can
            // be shown; the build runs either way after the answer. A
            // permanent denial is not re-launched (Android shows nothing);
            // the banner below offers the real settings path instead.
            pendingRef = selectedRef
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            notificationsAllowed = NotificationPermission.canPost(context)
            onDispatch(selectedRef)
        }
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            val currentRun = actionState.run
            val currentState = currentRun?.displayState()
            val buildAccent = currentState?.let { runColor(it, preferences) } ?: MaterialTheme.colorScheme.primary
            val buildSteps = actionState.jobs.flatMap { it.steps }
            val completedBuildSteps = buildSteps.count { it.conclusion != null }
            val buildProgress = when {
                currentRun == null -> 0
                currentState == WorkflowDisplayState.Success -> 100
                buildSteps.isNotEmpty() -> (completedBuildSteps * 100 / buildSteps.size).coerceIn(0, 99)
                else -> 0
            }
            val currentStep = buildSteps.firstOrNull { it.status == "in_progress" }?.name
            var liveNow by remember(currentRun?.id) { mutableStateOf(java.time.Instant.now()) }
            val buildActive = currentRun != null && BuildRunTracker.isActive(currentRun)
            LaunchedEffect(currentRun?.id, buildActive) {
                if (buildActive) {
                    while (true) {
                        liveNow = java.time.Instant.now()
                        delay(1_000)
                    }
                }
            }
            val animatedProgress by animateFloatAsState(
                targetValue = buildProgress / 100f,
                label = "build-progress"
            )
            val shownProgress = if (preferences.reduceMotion) buildProgress / 100f else animatedProgress
            val buildStatus = when (currentState) {
                WorkflowDisplayState.Success -> "Build complete"
                WorkflowDisplayState.Failed -> "Build failed"
                WorkflowDisplayState.Cancelled -> "Build cancelled"
                WorkflowDisplayState.Queued -> "Waiting for runner"
                WorkflowDisplayState.Running -> "Building"
                else -> if (currentRun == null) "Ready to build" else "Build"
            }

            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RockRadius.xl),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, buildAccent.copy(alpha = .4f))
            ) {
                Box(Modifier.background(Brush.linearGradient(listOf(buildAccent.copy(alpha = .18f), MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .4f))))) {
                Column(Modifier.padding(RockSpacing.md), verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                            Text(tr("CURRENT BUILD"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.SemiBold)
                            Text(tr("Android APK"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                            Text(repository?.fullName ?: "GitHub Rock", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = buildAccent.copy(alpha = .16f)
                        ) {
                            Row(Modifier.padding(horizontal = RockSpacing.sm, vertical = RockSpacing.xxs), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                                Surface(Modifier.size(7.dp), shape = RoundedCornerShape(50), color = buildAccent) {}
                                Text(buildStatus, color = buildAccent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }

                    if (currentRun != null) {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                            Column(Modifier.weight(1f)) {
                                Text(currentStep ?: currentRun.displayTitle.ifBlank { currentRun.name ?: "Android build" }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tr("Run #").plus(currentRun.id).plus(" · ").plus(currentRun.headBranch.orEmpty()), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                                Text(buildRunTimeLine(currentRun), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            Text("$buildProgress% complete", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = buildAccent)
                        }
                        M3ExpressiveWavyProgress(
                            progress = shownProgress,
                            modifier = Modifier.fillMaxWidth(),
                            activeColor = buildAccent,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(
                                if (buildSteps.isNotEmpty()) completedBuildSteps.toString().plus("/").plus(buildSteps.size).plus(" workflow steps complete")
                                else "Waiting for real GitHub Actions step data",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                style = MaterialTheme.typography.labelSmall
                            )
                            currentRun.runTime(liveNow)?.let {
                                Text(
                                    if (buildActive) "Elapsed ".plus(it.formatRunTime()) else "Took ".plus(it.formatRunTime()),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    } else {
                        Text(tr("Build from the real GitHub Actions workflow. No simulated progress is used."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
                }
            }
            Spacer(Modifier.height(RockSpacing.xxs))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Box(Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                Text(tr("Build workflow"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
            when {
                mode != AppMode.Connected -> Text(tr("Connect GitHub to start and track a build."))
                repository == null -> Text(tr("Select a repository first."))
                actionState.loading && actionState.workflow == null -> LoadingRow("Detecting Android build workflow…")
                actionState.workflow == null -> {
                    Text(tr("No merged Android build workflow is active."))
                    if (preferences.actionsControls) {
                        OutlinedButton(onClick = onRefresh, Modifier.fillMaxWidth()) { Text(tr("Refresh detection")) }
                        CreateWorkflowPanel(actionState, preferences, onCreateWorkflowPullRequest)
                    }
                }
                else -> {
                    val workflow = actionState.workflow
                    if (workflow == null) {
                        Text(tr("Workflow details are unavailable."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Text(workflow.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(workflow.path, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                    if (preferences.actionsControls && workflow != null) {
                        OutlinedTextField(ref, { ref = it }, Modifier.fillMaxWidth(), label = { Text(tr("Branch or tag")) }, singleLine = true, textStyle = MaterialTheme.typography.bodyMedium, shape = RoundedCornerShape(RockRadius.lg))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            Button({ dispatch(ref) }, Modifier.weight(1f).heightIn(min = 52.dp), enabled = BuildRunTracker.isSafeRef(ref) && !actionState.loading && !actionState.tracking, shape = RoundedCornerShape(50)) { Text(tr("Run workflow")) }
                            OutlinedButton(onRefresh, Modifier.weight(1f).heightIn(min = 52.dp), enabled = !actionState.loading && !actionState.tracking, shape = RoundedCornerShape(50)) { Text(tr("Refresh")) }
                        }
                        if (!notificationsAllowed) {
                            Text(tr("Notifications are disabled. Build status remains available in-app."), style = MaterialTheme.typography.bodySmall)
                            OutlinedButton(
                                onClick = {
                                    when (notificationAction) {
                                        NotificationPermission.Action.REQUEST_PERMISSION ->
                                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        NotificationPermission.Action.OPEN_SETTINGS ->
                                            NotificationPermission.openSettings(context)
                                        NotificationPermission.Action.NONE ->
                                            notificationsAllowed = NotificationPermission.canPost(context)
                                    }
                                },
                                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(Icons.Default.Notifications, null)
                                Spacer(Modifier.width(RockSpacing.xs))
                                Text(
                                    tr(
                                        if (notificationAction == NotificationPermission.Action.OPEN_SETTINGS) {
                                            "Open notification settings"
                                        } else {
                                            "Enable build notifications"
                                        }
                                    )
                                )
                            }
                        }
                    }
                }
            }
            if (actionState.tracking && !preferences.reduceMotion) LinearProgressIndicator(Modifier.fillMaxWidth())
            else if (actionState.tracking) Text(tr("Workflow is running"), color = MaterialTheme.colorScheme.primary)
            if (actionState.artifacts.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    Box(Modifier.size(width = 4.dp, height = 22.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                    Text(tr("Artifacts"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                actionState.artifacts.forEach { artifact ->
                    OutlinedButton(onClick = { onDownload(artifact) }, Modifier.fillMaxWidth().heightIn(min = 52.dp), enabled = !artifact.expired, shape = RoundedCornerShape(50)) {
                        Icon(Icons.Default.Download, null)
                        Spacer(Modifier.width(RockSpacing.xs))
                        Column(Modifier.weight(1f)) {
                            Text(artifact.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(artifactDetailLine(artifact), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Text(if (artifact.expired) "Expired" else "ZIP", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionsCachesPanel(
    mode: AppMode,
    repository: GitHubRepositoryModel?,
    actionState: BuildsActionState,
    preferences: AppearancePreferences,
    onRefresh: () -> Unit,
    onDelete: (ActionsCache) -> Unit
) {
    var cacheToDelete by remember { mutableStateOf<ActionsCache?>(null) }
    val usage = actionState.cacheUsage
    val listedSize = actionState.caches.sumOf { it.sizeBytes }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                Icon(Icons.Default.Storage, null, tint = MaterialTheme.colorScheme.primary)
                Column(Modifier.weight(1f)) {
                    Text(tr("Repository caches"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        when {
                            mode != AppMode.Connected -> tr("Connect GitHub to see Actions caches.")
                            repository == null -> tr("Select a repository first.")
                            usage != null -> "${usage.activeCachesCount} active · ${formatActionsCacheSize(usage.activeCachesSizeBytes)} used"
                            actionState.caches.isNotEmpty() -> "${actionState.cachesTotalCount} caches · ${formatActionsCacheSize(listedSize)} listed"
                            else -> tr("Real GitHub Actions cache usage for this repository.")
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                IconButton(onClick = onRefresh, enabled = mode == AppMode.Connected && repository != null && !actionState.cachesLoading) {
                    Icon(Icons.Default.Refresh, tr("Refresh caches"))
                }
            }
            when {
                mode != AppMode.Connected || repository == null -> Unit
                actionState.cachesLoading && actionState.caches.isEmpty() -> LoadingRow("Loading Actions caches…")
                actionState.cachesError != null -> Text(
                    actionState.cachesError,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
                actionState.caches.isEmpty() -> Text(
                    tr("No Actions caches for this repository."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
                else -> {
                    if (actionState.cachesTotalCount > actionState.caches.size) {
                        Text(
                            "Showing first ${actionState.caches.size} of ${actionState.cachesTotalCount} caches.",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    actionState.caches.forEach { cache ->
                        Surface(
                            Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RockRadius.md),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
                        ) {
                            Column(
                                Modifier.padding(RockSpacing.sm),
                                verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)
                            ) {
                                Text(cache.key.ifBlank { "Cache #${cache.id}" }, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(
                                    listOf(
                                        formatActionsCacheSize(cache.sizeBytes),
                                        cache.ref.takeIf(String::isNotBlank),
                                        cache.version.takeIf(String::isNotBlank)?.let { "Version $it" }
                                    ).filterNotNull().joinToString(" · "),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                Text(
                                    listOf(
                                        cache.createdAt?.let { "Created ${it.take(10)}" },
                                        cache.lastAccessedAt?.let { "Last used ${it.take(10)}" }
                                    ).filterNotNull().joinToString(" · "),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                OutlinedButton(
                                    onClick = { cacheToDelete = cache },
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                                    enabled = preferences.actionsControls && actionState.deletingCacheId == null,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Icon(Icons.Default.Delete, null)
                                    Spacer(Modifier.width(RockSpacing.xs))
                                    Text(
                                        when {
                                            actionState.deletingCacheId == cache.id -> tr("Deleting…")
                                            !preferences.actionsControls -> tr("Actions controls are off")
                                            else -> tr("Delete cache")
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    cacheToDelete?.let { cache ->
        AlertDialog(
            onDismissRequest = { cacheToDelete = null },
            title = { Text(tr("Delete this cache?")) },
            text = {
                Text(
                    "GitHub will delete \"${cache.key.ifBlank { "Cache #${cache.id}" }}\" (${formatActionsCacheSize(cache.sizeBytes)}). " +
                        "The next workflow run may need to download or rebuild it."
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    cacheToDelete = null
                    onDelete(cache)
                }) { Text(tr("Delete")) }
            },
            dismissButton = {
                TextButton(onClick = { cacheToDelete = null }) { Text(tr("Cancel")) }
            }
        )
    }
}

@Composable
private fun RunFrame(run: WorkflowRun, preferences: AppearancePreferences) {
    val state = run.displayState()
    val accent = runColor(state, preferences)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.md), color = accent.copy(alpha = .10f), border = BorderStroke(1.dp, accent.copy(alpha = .38f))) {
        Row(Modifier.padding(RockSpacing.sm), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            StatusIcon(state, accent)
            Column(Modifier.weight(1f)) {
                Text(run.displayTitle.ifBlank { run.name ?: "Android build" }, fontWeight = FontWeight.SemiBold)
                Text("${state.name} • ${run.headBranch.orEmpty()}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                run.runTime()?.let { duration ->
                    Text("Duration ${duration.formatRunTime()}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                } ?: Text(
                    if (state == WorkflowDisplayState.Queued) "Waiting for a runner" else "Duration unavailable",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Text("Run ID ${run.id}", color = accent, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun StatusIcon(state: WorkflowDisplayState, accent: Color) {
    Icon(
        when (state) {
            WorkflowDisplayState.Success -> Icons.Default.CheckCircle
            WorkflowDisplayState.Failed -> Icons.Default.ErrorOutline
            WorkflowDisplayState.Cancelled -> Icons.Default.Cancel
            else -> Icons.Default.Sync
        },
        state.name,
        tint = accent
    )
}

@Composable
private fun LoadingRow(text: String) {
    Column(Modifier.fillMaxWidth().padding(RockSpacing.md), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
        AppLoadingIndicator(compact = true)
        Text(text)
    }
}

@Composable
private fun RecentRunCard(run: WorkflowRun, preferences: AppearancePreferences, onClick: () -> Unit) {
    val state = run.displayState()
    val accent = runColor(state, preferences)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = if (preferences.compactCards) 60.dp else 72.dp),
        shape = RoundedCornerShape(RockRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .6f))
    ) {
        Row(Modifier.padding(if (preferences.compactCards) RockSpacing.xs else RockSpacing.sm).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            Surface(Modifier.size(if (preferences.compactCards) 36.dp else 44.dp), shape = RoundedCornerShape(RockRadius.md), color = accent.copy(alpha = .14f), border = BorderStroke(1.dp, accent.copy(alpha = .35f))) {
                Box(contentAlignment = Alignment.Center) { StatusIcon(state, accent) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(run.displayTitle.ifBlank { run.name ?: "Workflow run" }, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${run.event} • ${run.headBranch.orEmpty()} • Run ID ${run.id}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(state.name, color = accent, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                Text(buildRunTimeLine(run), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                run.runTime()?.let { duration ->
                    Text(
                        if (BuildRunTracker.isActive(run)) "Elapsed ${duration.formatRunTime()}" else "Took ${duration.formatRunTime()}",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (BuildRunTracker.isActive(run) && !preferences.reduceMotion) {
                    LinearProgressIndicator(Modifier.fillMaxWidth(), color = accent, trackColor = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
            Surface(Modifier.size(32.dp), shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f)) {
                Box(contentAlignment = Alignment.Center) { Icon(Icons.Default.ChevronRight, "Open run details", Modifier.size(18.dp)) }
            }
        }
    }
}

private data class BuildAuditEvent(
    val run: WorkflowRun,
    val title: String,
    val detail: String,
    val timestamp: String
)

private fun WorkflowRun.auditEvents(): List<BuildAuditEvent> {
    val title = displayTitle.ifBlank { name ?: "Workflow run" }
    val detail = buildString {
        append(headBranch.orEmpty().ifBlank { "default branch" })
        if (event.isNotBlank()) append(" · ").append(event)
        append(" · Run ID ").append(id)
        actor?.login?.takeIf(String::isNotBlank)?.let { append(" · ").append(it) }
    }
    val primary = when {
        runAttempt > 1 -> BuildAuditEvent(this, "Build re-run", detail, updatedAt ?: createdAt)
        conclusion == "cancelled" -> BuildAuditEvent(this, "Build cancelled", detail, updatedAt ?: createdAt)
        conclusion != null -> BuildAuditEvent(this, "Build completed", detail, updatedAt ?: createdAt)
        status == "in_progress" -> BuildAuditEvent(this, "Build started", detail, runStartedAt ?: createdAt)
        event == "workflow_dispatch" -> BuildAuditEvent(this, "Workflow dispatched", detail, createdAt)
        else -> BuildAuditEvent(this, "Workflow run created", detail, createdAt)
    }
    return listOf(primary)
}

@Composable
private fun BuildAuditLog(
    runs: List<WorkflowRun>,
    selectedRunId: Long?,
    artifacts: List<WorkflowArtifact>,
    preferences: AppearancePreferences,
    onOpenRun: (Long) -> Unit
) {
    val events = remember(runs, artifacts, selectedRunId) {
        val runEvents = runs.flatMap { it.auditEvents() }.toMutableList()
        if (artifacts.isNotEmpty()) {
            runs.firstOrNull { it.id == selectedRunId }?.let { selected ->
                runEvents += BuildAuditEvent(
                    run = selected,
                    title = "Artifacts available",
                    detail = artifacts.joinToString(" · ") { it.name } + " · Run ID " + selected.id,
                    timestamp = selected.updatedAt ?: selected.createdAt
                )
            }
        }
        runEvents.sortedByDescending { it.timestamp }.take(12)
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(tr("Audit log"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        tr("Real GitHub Actions run activity"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Icon(Icons.Default.History, contentDescription = tr("Audit log"))
            }
            if (events.isEmpty()) {
                Text(
                    tr("No GitHub Actions activity is available for this repository."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall
                )
            } else {
                events.forEach { event ->
                    val state = event.run.displayState()
                    val accent = runColor(state, preferences)
                    OutlinedCard(
                        onClick = { onOpenRun(event.run.id) },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(
                            1.dp,
                            if (selectedRunId == event.run.id) accent else MaterialTheme.colorScheme.outlineVariant
                        )
                    ) {
                        Row(
                            Modifier.padding(RockSpacing.sm),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
                        ) {
                            StatusIcon(state, accent)
                            Column(Modifier.weight(1f)) {
                                Text(event.title, fontWeight = FontWeight.SemiBold)
                                Text(event.detail, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Text(event.timestamp.takeIf(String::isNotBlank)?.let(::formatBuildTimeIst) ?: "Time unavailable", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = tr("Open run"))
                        }
                    }
                }
            }
        }
    }
}

private enum class DetailHeight(val fraction: Float) { Compact(.56f), Expanded(.78f), Full(1f) }

@Composable
private fun RunDetailsDialog(
    run: WorkflowRun,
    repository: GitHubRepositoryModel,
    jobs: List<WorkflowJob>,
    artifacts: List<WorkflowArtifact>,
    preferences: AppearancePreferences,
    onDismiss: () -> Unit,
    onOpenFullDetails: () -> Unit = {},
    detailsLoaded: Boolean = true,
    onRefresh: () -> Unit,
    onRerun: () -> Unit,
    onRerunFailedJobs: () -> Unit = {},
    onCancel: () -> Unit,
    onDownload: (WorkflowArtifact) -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val state = run.displayState()
    val accent = runColor(state, preferences)
    var height by remember { mutableStateOf(DetailHeight.Expanded) }
    var selectedJobId by remember(run.id) { mutableStateOf<Long?>(null) }
    val jobViewModel: BuildJobDetailsViewModel = hiltViewModel()
    val jobState by jobViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(repository.id, run.id, selectedJobId, preferences.workflowStepDetails) {
        if (preferences.workflowStepDetails) selectedJobId?.let { jobViewModel.load(repository, run.id, it) }
    }
    var liveNow by remember(run.id) { mutableStateOf(java.time.Instant.now()) }
    LaunchedEffect(run.id, run.status) {
        if (BuildRunTracker.isActive(run)) {
            while (true) {
                liveNow = java.time.Instant.now()
                delay(1_000)
            }
        }
    }
    val animatedHeight by animateFloatAsState(height.fraction, label = "build-detail-height")
    val detailHeight = if (preferences.reduceMotion) height.fraction else animatedHeight

    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(
                Modifier.fillMaxWidth().fillMaxHeight(detailHeight),
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                tonalElevation = 10.dp
            ) {
                LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(RockSpacing.lg), verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                    item {
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                    Box(Modifier.size(width = 28.dp, height = 6.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
                                    Text(tr("ACTIONS RUN"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                                }
                                Text(tr("Run details"), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                                Text(repository.fullName, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = onRefresh, enabled = preferences.actionsControls) { Icon(Icons.Default.Refresh, "Refresh") }
                            IconButton(onClick = { height = when (height) { DetailHeight.Compact -> DetailHeight.Expanded; DetailHeight.Expanded -> DetailHeight.Full; DetailHeight.Full -> DetailHeight.Compact } }) {
                                Icon(if (height == DetailHeight.Full) Icons.Default.ExpandLess else Icons.Default.ExpandMore, "Resize")
                            }
                            IconButton(onClick = onDismiss) { Icon(Icons.Default.Close, "Close") }
                        }
                    }
                    item {
                        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.xl), color = MaterialTheme.colorScheme.surfaceContainerLow, border = BorderStroke(1.dp, accent.copy(alpha = .4f))) {
                            Box(Modifier.background(Brush.linearGradient(listOf(accent.copy(alpha = .2f), MaterialTheme.colorScheme.surfaceContainerLow, MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .42f))))) {
                            Column(Modifier.padding(RockSpacing.md), verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                                    StatusIcon(state, accent)
                                    Column(Modifier.weight(1f)) {
                                        Text(run.displayTitle.ifBlank { run.name ?: "Workflow run" }, fontWeight = FontWeight.Bold)
                                        Text(state.name, color = accent, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                    DetailRow("Branch", run.headBranch.orEmpty(), Modifier.weight(1f))
                                    DetailRow("Event", run.event, Modifier.weight(1f))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                    DetailRow("Started (IST)", formatBuildTimeIst(run.runStartedAt), Modifier.weight(1.4f))
                                    DetailRow("Duration", run.runTime(liveNow)?.formatRunTime() ?: if (state == WorkflowDisplayState.Queued) "Waiting for a runner" else "Unavailable", Modifier.weight(1f))
                                }
                                DetailRow("Run ID", run.id.toString(), Modifier.fillMaxWidth())
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                    DetailRow("Attempt", run.runAttempt.toString(), Modifier.weight(1f))
                                    DetailRow("Actor", run.actor?.login.orEmpty(), Modifier.weight(1f))
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                    DetailRow("Created (IST)", formatBuildTimeIst(run.createdAt), Modifier.weight(1f))
                                    DetailRow("Ended (IST)", if (run.status == "completed") formatBuildTimeIst(run.updatedAt) else "", Modifier.weight(1f))
                                }
                            }
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                            OutlinedButton({ clipboard.setText(AnnotatedString(run.htmlUrl)) }, Modifier.weight(1f).heightIn(min = 48.dp), enabled = run.htmlUrl.isNotBlank()) {
                                Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(RockSpacing.xxs)); Text(tr("Copy URL"))
                            }
                            OutlinedButton({ runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(run.htmlUrl))) } }, Modifier.weight(1f).heightIn(min = 48.dp), enabled = run.htmlUrl.isNotBlank()) {
                                Icon(Icons.Default.OpenInNew, null); Spacer(Modifier.width(RockSpacing.xxs)); Text(tr("Open GitHub"))
                            }
                        }
                    }
                    item {
                        Button(onClick = onOpenFullDetails, Modifier.fillMaxWidth().heightIn(min = 52.dp), shape = RoundedCornerShape(50)) {
                            Icon(Icons.Default.OpenInNew, null)
                            Spacer(Modifier.width(RockSpacing.xs))
                            Text(tr("Open full build details"))
                        }
                        Text(
                            tr("Full details include job logs, artifact size and expiry, and usage."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    if (!preferences.actionsControls) {
                        item { Text(tr("Actions controls are off in Account settings, so refresh, cancel and re-run are unavailable."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                    } else {
                        item {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                when {
                                    BuildRunTracker.isActive(run) -> {
                                        OutlinedButton(onCancel, Modifier.weight(1f).heightIn(min = 48.dp)) { Icon(Icons.Default.Cancel, null); Spacer(Modifier.width(RockSpacing.xxs)); Text(tr("Cancel")) }
                                    }
                                    run.status == "completed" -> {
                                        OutlinedButton(onRerun, Modifier.weight(1f).heightIn(min = 48.dp)) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(RockSpacing.xxs)); Text(tr("Re-run")) }
                                    }
                                }
                                OutlinedButton(onRefresh, Modifier.weight(1f).heightIn(min = 48.dp)) { Icon(Icons.Default.Sync, null); Spacer(Modifier.width(RockSpacing.xxs)); Text(tr("Refresh")) }
                            }
                        }
                        if (canRerunFailedJobs(run)) {
                            item {
                                OutlinedButton(onRerunFailedJobs, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = RoundedCornerShape(50)) {
                                    Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(RockSpacing.xxs)); Text(tr("Re-run failed jobs"))
                                }
                            }
                        }
                    }
                    item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) { Box(Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary)); Text(tr("Jobs"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) } }
                    if (!preferences.workflowStepDetails) {
                        item { Text(tr("Job & step details are off in Account settings, so jobs and steps are hidden."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else if (detailsLoaded && jobs.isNotEmpty()) {
                        item {
                            val completedJobs = jobs.count { it.conclusion != null }
                            val jobPercent = completedJobs * 100 / jobs.size
                            val animatedJobProgress by animateFloatAsState(jobPercent / 100f, label = "job-progress")
                            Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                Text(
                                    "Jobs $completedJobs/${jobs.size} complete · $jobPercent%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                M3ExpressiveWavyProgress(
                                    progress = if (preferences.reduceMotion) jobPercent / 100f else animatedJobProgress,
                                    modifier = Modifier.fillMaxWidth(),
                                    activeColor = accent,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                            }
                        }
                    }
                    if (!preferences.workflowStepDetails) {
                        // Jobs hidden by the Job & step details setting.
                    } else if (!detailsLoaded) {
                        item { Text(tr("Open full build details to load this run's jobs, logs and artifacts."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else if (jobs.isEmpty()) {
                        item { Text(tr("No jobs are available for this run."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    } else {
                        items(jobs, key = { it.id }) { job ->
                            val selected = selectedJobId == job.id
                            Card(
                                onClick = { selectedJobId = if (selected) null else job.id },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
                                shape = RoundedCornerShape(RockRadius.lg),
                                colors = CardDefaults.cardColors(
                                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.52f)
                                    else MaterialTheme.colorScheme.surfaceContainerLow
                                )
                            ) {
                                Row(Modifier.padding(if (preferences.compactCards) RockSpacing.sm else RockSpacing.md), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
                                    val failed = job.conclusion in failureConclusions
                                    val passed = job.conclusion == "success"
                                    Icon(if (failed) Icons.Default.ErrorOutline else if (passed) Icons.Default.CheckCircle else Icons.Default.Sync, null, tint = if (!preferences.statusColors) MaterialTheme.colorScheme.primary else if (failed) MaterialTheme.colorScheme.error else if (passed) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.primary)
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
                                        Text(job.name, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f)) {
                                            Text("${job.status} · ${job.conclusion ?: "in progress"}", Modifier.padding(horizontal = RockSpacing.xs, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                    Icon(if (selected) Icons.Default.ExpandLess else Icons.Default.ExpandMore, "Toggle job")
                                }
                            }
                        }
                    }
                    if (preferences.workflowStepDetails && detailsLoaded && selectedJobId != null) {
                        if (jobState.loading) item { LoadingRow("Loading job and real logs…") }
                        jobState.error?.let { error -> item { Text(error, color = MaterialTheme.colorScheme.error) } }
                        jobState.job?.let { job ->
                            item {
                                GlassCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                        Text(job.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(tr("Steps"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        job.steps.forEachIndexed { index, step ->
                                            Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                                                Surface(Modifier.size(30.dp), shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = .13f)) {
                                                    Box(contentAlignment = Alignment.Center) { Text("${index + 1}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
                                                }
                                                Text(step.name, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    WorkflowStepTimer(step)
                                                    Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .65f)) {
                                                        Text(step.conclusion ?: step.status, Modifier.padding(horizontal = RockSpacing.xs, vertical = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                        jobState.logs?.let { logs ->
                                            Text(tr("Logs"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            SelectionContainer { Text(logs, fontFamily = FontFamily.Monospace, style = MaterialTheme.typography.bodySmall) }
                                            OutlinedButton({ clipboard.setText(AnnotatedString(logs)) }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Icon(Icons.Default.ContentCopy, null); Spacer(Modifier.width(RockSpacing.xxs)); Text(tr("Copy logs")) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (detailsLoaded && artifacts.isNotEmpty()) {
                        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) { Box(Modifier.size(width = 4.dp, height = 24.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary)); Text(tr("Artifacts"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) } }
                        items(artifacts, key = { it.id }) { artifact ->
                            OutlinedButton(onClick = { onDownload(artifact) }, Modifier.fillMaxWidth().heightIn(min = 48.dp), enabled = !artifact.expired) {
                                Icon(Icons.Default.Download, null)
                                Spacer(Modifier.width(RockSpacing.xs))
                                Column(Modifier.weight(1f)) {
                                    Text(artifact.name, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(artifactDetailLine(artifact), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(if (artifact.expired) "Expired" else "ZIP", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    item {
                        Text(tr("Live GitHub Actions data. Refresh keeps this native detail layer open and preserves the current run."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun WorkflowStepTimer(step: WorkflowStep) {
    var now by remember { mutableStateOf(java.time.Instant.now()) }
    val running = step.status == "in_progress" && step.completedAt == null

    LaunchedEffect(running, step.startedAt, step.completedAt) {
        if (running) {
            while (true) {
                now = java.time.Instant.now()
                delay(1_000)
            }
        }
    }

    val duration = step.runTime(now)
    if (duration != null) {
        Text(
            if (running) "Live " + duration.formatRunTime() else duration.formatRunTime(),
            color = if (running) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (running) FontWeight.SemiBold else FontWeight.Normal,
            style = MaterialTheme.typography.labelSmall
        )
    }
}

@Composable private fun DetailRow(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(modifier, shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.surface.copy(alpha = .66f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .5f))) {
        Column(Modifier.padding(RockSpacing.sm), verticalArrangement = Arrangement.spacedBy(RockSpacing.xxs)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value.ifBlank { "—" }, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun statusColor(problem: Boolean, healthy: Boolean, preferences: AppearancePreferences): Color = when {
    !preferences.statusColors -> MaterialTheme.colorScheme.primary
    problem -> MaterialTheme.colorScheme.error
    healthy -> MaterialTheme.colorScheme.tertiary
    else -> MaterialTheme.colorScheme.primary
}

@Composable
private fun runColor(state: WorkflowDisplayState, preferences: AppearancePreferences): Color = when (state) {
    WorkflowDisplayState.Success -> statusColor(false, true, preferences)
    WorkflowDisplayState.Failed -> statusColor(true, false, preferences)
    WorkflowDisplayState.Cancelled -> MaterialTheme.colorScheme.onSurfaceVariant
    else -> MaterialTheme.colorScheme.primary
}

private val failureConclusions = setOf("failure", "timed_out", "action_required", "startup_failure")

/** True only for a completed run whose conclusion GitHub allows re-running failed jobs for. */
internal fun canRerunFailedJobs(run: WorkflowRun): Boolean =
    run.status == "completed" && run.conclusion in failureConclusions
/**
 * Surfaces the previously hidden Android workflow creation flow: the generator and
 * [BuildsViewModel.createWorkflowPullRequest] existed with no UI entry point, so a
 * repository without a merged Android workflow could never create one from Builds.
 */
@Composable
private fun CreateWorkflowPanel(
    actionState: BuildsActionState,
    preferences: AppearancePreferences,
    onCreateWorkflowPullRequest: (String, String, AndroidArtifactType) -> Unit
) {
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var module by remember { mutableStateOf("app") }
    var artifactType by remember { mutableStateOf(AndroidArtifactType.DebugApk) }
    var reviewBranch by remember { mutableStateOf("github-rock/android-build-workflow") }
    var showPreview by remember { mutableStateOf(false) }
    val generated = remember(module, artifactType) {
        runCatching { AndroidWorkflowGenerator.generate(module, artifactType) }
    }
    val yaml = generated.getOrNull().orEmpty()
    val canCreate = preferences.fileTools && yaml.isNotBlank() &&
        BuildRunTracker.isSafeRef(reviewBranch) &&
        !actionState.creatingPullRequest &&
        !actionState.loading

    Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            Box(Modifier.size(width = 4.dp, height = 22.dp).clip(RoundedCornerShape(50)).background(MaterialTheme.colorScheme.primary))
            Text(tr("Create Android build workflow"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        Text(
            tr("Generate the workflow and open a review pull request. Merge it, then refresh detection to run builds here."),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            module, { module = it }, Modifier.fillMaxWidth(),
            label = { Text(tr("Android module")) }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium, shape = RoundedCornerShape(RockRadius.lg)
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            FilterChip(
                selected = artifactType == AndroidArtifactType.DebugApk,
                onClick = { artifactType = AndroidArtifactType.DebugApk },
                label = { Text(tr("Debug APK")) },
                modifier = Modifier.heightIn(min = 40.dp)
            )
            FilterChip(
                selected = artifactType == AndroidArtifactType.ReleaseApk,
                onClick = { artifactType = AndroidArtifactType.ReleaseApk },
                label = { Text(tr("Release APK")) },
                modifier = Modifier.heightIn(min = 40.dp)
            )
        }
        OutlinedTextField(
            reviewBranch, { reviewBranch = it }, Modifier.fillMaxWidth(),
            label = { Text(tr("Review branch")) }, singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium, shape = RoundedCornerShape(RockRadius.lg)
        )
        generated.exceptionOrNull()?.let { error ->
            Text(
                error.message ?: "Check the Android module name.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        if (!BuildRunTracker.isSafeRef(reviewBranch)) {
            Text(
                tr("Use a valid review branch name."),
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall
            )
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
            OutlinedButton(
                onClick = { showPreview = !showPreview },
                Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = yaml.isNotBlank() && preferences.workflowPreview,
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.Code, null)
                Spacer(Modifier.width(RockSpacing.xxs))
                Text(if (showPreview) "Hide preview" else "Preview workflow")
            }
            OutlinedButton(
                onClick = { clipboard.setText(AnnotatedString(yaml)) },
                Modifier.weight(1f).heightIn(min = 48.dp),
                enabled = yaml.isNotBlank() && preferences.fileTools,
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.ContentCopy, null)
                Spacer(Modifier.width(RockSpacing.xxs))
                Text(tr("Copy generated workflow"))
            }
        }
        if (showPreview && preferences.workflowPreview && yaml.isNotBlank()) WorkflowCodeViewer(yaml, compact = true)
        Button(
            onClick = { onCreateWorkflowPullRequest(reviewBranch, yaml, artifactType) },
            Modifier.fillMaxWidth().heightIn(min = 52.dp),
            enabled = canCreate,
            shape = RoundedCornerShape(50)
        ) {
            Icon(Icons.Default.Add, null)
            Spacer(Modifier.width(RockSpacing.xs))
            Text(if (!preferences.fileTools) "File tools disabled" else if (actionState.creatingPullRequest) "Creating pull request…" else "Create workflow pull request")
        }
        actionState.pullRequestUrl?.let { url ->
            OutlinedButton(
                onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } },
                Modifier.fillMaxWidth().heightIn(min = 48.dp),
                shape = RoundedCornerShape(50)
            ) {
                Icon(Icons.Default.OpenInNew, null)
                Spacer(Modifier.width(RockSpacing.xs))
                Text(tr("Open workflow pull request"))
            }
        }
    }
}

internal fun artifactDetailLine(artifact: WorkflowArtifact): String {
    val size = formatBuildArtifactSize(artifact.sizeBytes)
    val expiry = when {
        artifact.expired -> "Expired"
        !artifact.expiredAt.isNullOrBlank() -> "Expires ${formatBuildTimeIst(artifact.expiredAt)}"
        else -> "Expiry unavailable"
    }
    return "$size · $expiry"
}

private fun formatBuildArtifactSize(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> "%.2f MB".format(bytes / 1_048_576.0)
    bytes >= 1_024L -> "%.1f KB".format(bytes / 1_024.0)
    else -> "$bytes bytes"
}

/** Formats a GitHub UTC timestamp in Indian time (Asia/Kolkata). */
internal fun formatBuildTimeIst(timestamp: String?): String {
    val value = timestamp?.takeIf(String::isNotBlank) ?: return ""
    val instant = runCatching { java.time.Instant.parse(value) }.getOrNull() ?: return value
    val formatter = java.time.format.DateTimeFormatter
        .ofPattern("dd MMM yyyy, hh:mm a 'IST'", Locale.ENGLISH)
        .withZone(java.time.ZoneId.of("Asia/Kolkata"))
    return formatter.format(instant)
}

internal fun buildRunTimeLine(run: WorkflowRun): String {
    val started = formatBuildTimeIst(run.runStartedAt ?: run.createdAt)
    val ended = if (run.status == "completed") formatBuildTimeIst(run.updatedAt) else ""
    return when {
        started.isNotBlank() && ended.isNotBlank() -> "Started $started · Ended $ended"
        started.isNotBlank() -> "Started $started"
        else -> "Start time unavailable"
    }
}
