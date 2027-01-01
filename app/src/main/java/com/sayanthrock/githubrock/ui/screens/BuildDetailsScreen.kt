package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.WorkflowArtifact
import com.sayanthrock.githubrock.core.model.WorkflowDisplayState
import com.sayanthrock.githubrock.core.model.WorkflowJob
import com.sayanthrock.githubrock.core.model.WorkflowRun
import com.sayanthrock.githubrock.core.model.displayState
import com.sayanthrock.githubrock.core.util.WorkflowJobGraph
import com.sayanthrock.githubrock.core.model.formatRunTime
import com.sayanthrock.githubrock.core.model.runTime
import com.sayanthrock.githubrock.data.settings.AppearancePreferences
import com.sayanthrock.githubrock.ui.AppMode
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import java.time.Instant
import kotlinx.coroutines.delay

@Composable
fun BuildDetailsScreen(mode: AppMode, repository: GitHubRepositoryModel, runId: Long, onBack: () -> Unit, onOpenJob: (Long, Long) -> Unit = { _, _ -> }, onOpenArtifact: (Long, Long) -> Unit = { _, _ -> }, viewModel: BuildsViewModel = hiltViewModel(), appearanceViewModel: AppearanceViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val preferences by appearanceViewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(repository.id, runId, mode) { if (mode == AppMode.Connected) viewModel.loadAndroidBuild(repository, runId) else viewModel.resetBuild() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = StandardScreenPadding, verticalArrangement = Arrangement.spacedBy(if (preferences.compactCards) 8.dp else 14.dp)) {
        item { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { IconButton(onClick = onBack) { Icon(RockIcon.Back.vector(), "Back") }; Column(Modifier.weight(1f)) { Text(tr("Build details"), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold); Text(repository.fullName, color = MaterialTheme.colorScheme.onSurfaceVariant) } } }
        state.error?.let { item { StatusCard(it, true, preferences) } }
        state.message?.let { item { StatusCard(it, false, preferences) } }
        state.run?.let { run ->
            item { BuildRunHeader(run, state.workflow?.name, preferences) }
            item { BuildActionRow(run, !state.loading, preferences, { viewModel.loadAndroidBuild(repository, run.id) }, { viewModel.cancelRun(repository, run.id) }, { viewModel.rerunRun(repository, run.id) }, { viewModel.rerunFailedJobs(repository, run.id) }) }
            item { BuildMetadata(run) }
            item { AndroidCiSummary(run, state.workflow?.name, state.jobs, state.artifacts) }
            item { RunUsageCard(run) }
        } ?: item { GlassCard { Text(if (state.loading) "Loading build details…" else "Build run details are unavailable.") } }
        if (state.tracking) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        item { Text(tr("Jobs"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (!preferences.workflowStepDetails) item { GlassCard { Text(tr("Job & step details are off in Account settings, so jobs and steps are hidden."), color = MaterialTheme.colorScheme.onSurfaceVariant) } } else if (state.jobs.isEmpty()) item { GlassCard { Text(tr("No job details returned yet."), color = MaterialTheme.colorScheme.onSurfaceVariant) } } else {
            item { JobGraphCard(state.jobs, preferences) { jobId -> onOpenJob(runId, jobId) } }
            items(state.jobs, key = { it.id }) { job -> JobDetailsCard(job, preferences) { onOpenJob(runId, job.id) } }
        }
        item { Text(tr("Artifacts"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
        if (state.artifacts.isEmpty()) item { GlassCard { Text(tr("No downloadable artifacts were published for this run."), color = MaterialTheme.colorScheme.onSurfaceVariant) } } else items(state.artifacts, key = { it.id }) { artifact -> ArtifactButton(artifact) { onOpenArtifact(runId, artifact.id) } }
    }
}

@Composable
private fun AndroidCiSummary(run: WorkflowRun, workflowName: String?, jobs: List<WorkflowJob>, artifacts: List<WorkflowArtifact>) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Verify Android summary"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(tr("GitHub Actions API data"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            HorizontalDivider()
            SummaryField("Workflow", workflowName ?: run.name ?: "Android build")
            SummaryField("Build outcome", run.conclusion ?: run.status)
            jobs.firstOrNull()?.let { job ->
                SummaryField("Job", job.name)
                SummaryField("Job outcome", job.conclusion ?: job.status)
            }
            Text(tr("Artifacts"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            if (artifacts.isEmpty()) {
                Text(tr("No artifact data was returned by GitHub for this run."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                artifacts.forEach { artifact ->
                    Surface(
                        Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(RockRadius.md),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SummaryField("Name", artifact.name)
                            SummaryField("Size", formatArtifactSize(artifact.sizeBytes))
                            SummaryField("Digest", artifact.digest ?: "Not provided")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SummaryField(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "—" })
    }
}

@Composable
private fun ArtifactButton(artifact: WorkflowArtifact, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Icon(RockIcon.Archive.vector(), null)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.Start) {
            Text(if (artifact.expired) "${artifact.name} expired" else artifact.name)
            Text("${formatArtifactSize(artifact.sizeBytes)} • ${artifact.digest ?: "digest unavailable"}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }
    }
}

private fun formatArtifactSize(bytes: Long): String = when {
    bytes >= 1_073_741_824L -> "%.2f GB".format(bytes / 1_073_741_824.0)
    bytes >= 1_048_576L -> "%.2f MB".format(bytes / 1_048_576.0)
    bytes >= 1_024L -> "%.1f KB".format(bytes / 1_024.0)
    else -> "$bytes bytes"
}

@Composable
private fun RunUsageCard(run: WorkflowRun) {
    val running = run.displayState() == WorkflowDisplayState.Running || run.displayState() == WorkflowDisplayState.Queued
    var now by remember(run.id) { mutableStateOf(Instant.now()) }
    LaunchedEffect(run.id, running) { if (running) { while (true) { now = Instant.now(); delay(1000) } } }
    val duration = run.runTime(now)
    GlassCard { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { Icon(RockIcon.Timer.vector(), null, tint = MaterialTheme.colorScheme.primary); Column(Modifier.weight(1f)) { Text(tr("Usage"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); Text(tr("Run details"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) } }
        Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.md), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .45f), border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { Icon(RockIcon.Timer.vector(), null, tint = MaterialTheme.colorScheme.primary); Column(Modifier.weight(1f)) { Text(tr("Run time"), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(duration?.formatRunTime() ?: if (run.displayState() == WorkflowDisplayState.Queued) "Not started" else "Unavailable", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) }; if (running && duration != null) Text(tr("Live"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold) }
        }
    } }
}

@Composable private fun BuildActionRow(run: WorkflowRun, enabled: Boolean, preferences: AppearancePreferences, onRefresh: () -> Unit, onCancel: () -> Unit, onRerun: () -> Unit, onRerunFailedJobs: () -> Unit) {
    if (!preferences.actionsControls) {
        Text(tr("Actions controls are off in Account settings, so refresh, cancel and re-run are unavailable."), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onRefresh, enabled = enabled, modifier = Modifier.weight(1f)) { Icon(RockIcon.Refresh.vector(), null); Spacer(Modifier.width(6.dp)); Text(tr("Refresh")) }
            if (run.displayState() == WorkflowDisplayState.Queued || run.displayState() == WorkflowDisplayState.Running) {
                Button(onClick = onCancel, enabled = enabled, modifier = Modifier.weight(1f)) { Icon(RockIcon.Stop.vector(), null); Spacer(Modifier.width(6.dp)); Text(tr("Cancel")) }
            } else {
                Button(onClick = onRerun, enabled = enabled, modifier = Modifier.weight(1f)) { Icon(RockIcon.Refresh.vector(), null); Spacer(Modifier.width(6.dp)); Text(tr("Re-run")) }
            }
        }
        if (canRerunFailedJobs(run)) {
            OutlinedButton(onClick = onRerunFailedJobs, enabled = enabled, modifier = Modifier.fillMaxWidth()) { Icon(RockIcon.Refresh.vector(), null); Spacer(Modifier.width(6.dp)); Text(tr("Re-run failed jobs")) }
        }
    }
}
@Composable private fun BuildRunHeader(run: WorkflowRun, workflowName: String?, preferences: AppearancePreferences) { val state = run.displayState(); val accent = buildRunColor(state, preferences); GlassCard { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) { BuildStatusIcon(state, accent); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) { Text(run.displayTitle.ifBlank { run.name ?: "Workflow run" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold); workflowName?.takeIf(String::isNotBlank)?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) } }; Text("#${run.id}", color = accent, fontWeight = FontWeight.Bold) } } }
@Composable private fun BuildMetadata(run: WorkflowRun) { GlassCard { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Metadata("Status", run.displayState().name); Metadata("Branch", run.headBranch); Metadata("Event", run.event); Metadata("Run", "#${run.id}"); Metadata("Created (IST)", formatBuildTimeIst(run.createdAt)); Metadata("Started (IST)", formatBuildTimeIst(run.runStartedAt)); Metadata("Ended (IST)", if (run.status == "completed") formatBuildTimeIst(run.updatedAt) else null) } } }
@Composable private fun Metadata(label: String, value: String?) { Column(verticalArrangement = Arrangement.spacedBy(2.dp)) { Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(value?.ifBlank { "—" } ?: "—") } }

@Composable
private fun JobGraphCard(jobs: List<WorkflowJob>, preferences: AppearancePreferences, onOpenJob: (Long) -> Unit) {
    val nodes = remember(jobs) { WorkflowJobGraph.nodes(jobs) }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(tr("Job graph"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                tr("Timeline from GitHub start and end times. Jobs running at the same time are shown in separate lanes. GitHub does not provide job dependency links in this API."),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            nodes.forEach { node ->
                val job = node.job
                val failed = job.conclusion in setOf("failure", "timed_out", "action_required", "startup_failure")
                val passed = job.conclusion == "success"
                val accent = if (!preferences.statusColors) MaterialTheme.colorScheme.primary else if (failed) MaterialTheme.colorScheme.error else if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onOpenJob(job.id) },
                    shape = RoundedCornerShape(RockRadius.lg),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f),
                    border = BorderStroke(1.dp, accent.copy(alpha = .35f))
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BuildStatusIcon(if (failed) WorkflowDisplayState.Failed else if (passed) WorkflowDisplayState.Success else null, accent)
                            Column(Modifier.weight(1f)) {
                                Text(job.name, fontWeight = FontWeight.SemiBold)
                                Text(
                                    listOfNotNull(
                                        tr("Lane") + " ${node.lane + 1}",
                                        job.conclusion ?: job.status,
                                        node.durationSeconds?.let { formatGraphDuration(it) },
                                        job.runnerName?.takeIf(String::isNotBlank)
                                    ).joinToString(" • "),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }
                        BoxWithConstraints(Modifier.fillMaxWidth().height(14.dp)) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .align(Alignment.CenterStart)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f), RoundedCornerShape(RockRadius.lg))
                            )
                            Box(
                                Modifier
                                    .offset(x = maxWidth * node.startFraction)
                                    .width((maxWidth * node.widthFraction).coerceAtLeast(14.dp))
                                    .height(14.dp)
                                    .background(accent, RoundedCornerShape(RockRadius.lg))
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatGraphDuration(seconds: Long): String {
    val minutes = seconds / 60
    val remaining = seconds % 60
    return if (minutes > 0) "${minutes}m ${remaining}s" else "${remaining}s"
}

@Composable private fun JobDetailsCard(job: WorkflowJob, preferences: AppearancePreferences, onClick: () -> Unit) { var expanded by remember(job.id) { mutableStateOf(true) }; val failed = job.conclusion in setOf("failure", "timed_out", "action_required", "startup_failure"); val passed = job.conclusion == "success"; val accent = if (!preferences.statusColors) MaterialTheme.colorScheme.primary else if (failed) MaterialTheme.colorScheme.error else if (passed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary; Surface(modifier = Modifier.fillMaxWidth(), onClick = onClick, shape = RoundedCornerShape(RockRadius.lg), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f), border = BorderStroke(1.dp, accent.copy(alpha = .35f))) { Column(Modifier.padding(if (preferences.compactCards) 10.dp else 14.dp), verticalArrangement = Arrangement.spacedBy(if (preferences.compactCards) 6.dp else 8.dp)) { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) { BuildStatusIcon(if (failed) WorkflowDisplayState.Failed else if (passed) WorkflowDisplayState.Success else null, accent); Column(Modifier.weight(1f)) { Text(job.name, fontWeight = FontWeight.SemiBold); Text(job.conclusion ?: job.status, color = accent, style = MaterialTheme.typography.labelMedium) }; if (job.steps.isNotEmpty()) IconButton(onClick = { expanded = !expanded }) { Icon(if (expanded) RockIcon.ExpandLess.vector() else RockIcon.ExpandMore.vector(), "Toggle steps") } }; if (expanded) job.steps.forEachIndexed { index, step -> val stepFailed = step.conclusion in setOf("failure", "timed_out", "action_required", "startup_failure"); val stepPassed = step.conclusion == "success"; val stepAccent = if (!preferences.statusColors) MaterialTheme.colorScheme.primary else if (stepFailed) MaterialTheme.colorScheme.error else if (stepPassed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary; Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text("${index + 1}", Modifier.width(28.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(step.name, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall); Text(step.conclusion ?: step.status, color = stepAccent, style = MaterialTheme.typography.labelSmall) } } } } }
@Composable private fun StatusCard(message: String, error: Boolean, preferences: AppearancePreferences) { val accent = if (error && preferences.statusColors) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary; Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(RockRadius.md), color = accent.copy(alpha = .10f), border = BorderStroke(1.dp, accent.copy(alpha = .35f))) { Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Icon(if (error) RockIcon.Error.vector() else RockIcon.Check.vector(), null, tint = accent); Text(message, color = accent) } } }
@Composable private fun BuildStatusIcon(state: WorkflowDisplayState?, accent: Color) { Icon(when (state) { WorkflowDisplayState.Success -> RockIcon.Check.vector(); WorkflowDisplayState.Failed -> RockIcon.Error.vector(); else -> RockIcon.Sync.vector() }, contentDescription = state?.name ?: "Running", tint = accent) }
@Composable private fun buildRunColor(state: WorkflowDisplayState, preferences: AppearancePreferences): Color = when { !preferences.statusColors -> MaterialTheme.colorScheme.primary; state == WorkflowDisplayState.Success -> MaterialTheme.colorScheme.primary; state == WorkflowDisplayState.Failed -> MaterialTheme.colorScheme.error; state == WorkflowDisplayState.Cancelled -> MaterialTheme.colorScheme.onSurfaceVariant; else -> MaterialTheme.colorScheme.secondary }