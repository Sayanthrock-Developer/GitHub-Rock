package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.model.CopilotCodeReviewOptions
import com.sayanthrock.githubrock.core.model.CopilotCodeReviewState
import com.sayanthrock.githubrock.core.model.CopilotCodeReviewUpdateRequest
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.ui.components.GlassCard

/**
 * Repository Copilot code review settings (review effort, severity
 * filter, custom instructions, MCP tools, public repository search).
 * Real GitHub API data only; changes need an explicit tap and a
 * confirmation that names the paid-plan and Administration-write gates.
 * These settings tune reviews; they do not enable Copilot code review.
 */
@Composable
internal fun CopilotCodeReviewCard(
    repository: GitHubRepositoryModel?,
    state: CopilotCodeReviewState?,
    busy: Boolean,
    onUpdate: (CopilotCodeReviewUpdateRequest) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var pending by remember { mutableStateOf<Pair<String, CopilotCodeReviewUpdateRequest>?>(null) }
    pending?.let { (label, request) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text(tr("Change Copilot code review settings?")) },
            text = {
                Text(
                    tr(
                        "$label\n\nCopilot is a paid, eligible-plan feature (Pro, Pro+, Max, " +
                            "Business or Enterprise) and changing these settings needs " +
                            "repository administrator access (Administration: write). " +
                            "This tunes how Copilot reviews pull requests; it does not " +
                            "enable Copilot code review or buy a plan."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { pending = null; onUpdate(request) }) {
                    Text(tr("Save change"))
                }
            },
            dismissButton = {
                TextButton(onClick = { pending = null }) { Text(tr("Cancel")) }
            }
        )
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    tr("Copilot code review"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                if (busy) CircularProgressIndicator(Modifier.size(22.dp))
            }
            Text(
                tr(
                    "Repository review settings from GitHub. Copilot needs an eligible " +
                        "paid plan; reading needs Administration: read and changing " +
                        "needs Administration: write."
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (state) {
                null -> Text(
                    tr("Loading Copilot code review settings…"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                is CopilotCodeReviewState.Unavailable -> Text(
                    state.reason,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                is CopilotCodeReviewState.Available -> {
                    val settings = state.settings
                    Text(
                        tr(
                            "Review effort: " +
                                (settings.reviewEffort.configured?.let {
                                    CopilotCodeReviewOptions.effortLabel(it)
                                } ?: "Inherit") +
                                " · Effective: " +
                                (settings.reviewEffort.effective?.let {
                                    CopilotCodeReviewOptions.effortLabel(it)
                                } ?: "unknown")
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        (settings.availableReviewEfforts + CopilotCodeReviewOptions.INHERIT)
                            .distinct()
                            .forEach { effort ->
                                val selected =
                                    (settings.reviewEffort.configured ?: CopilotCodeReviewOptions.INHERIT) == effort
                                AssistChip(
                                    onClick = {
                                        if (!selected) {
                                            pending =
                                                "Set review effort to " +
                                                    CopilotCodeReviewOptions.effortLabel(effort) + "?" to
                                                    CopilotCodeReviewUpdateRequest(reviewEffort = effort)
                                        }
                                    },
                                    enabled = !busy && !selected,
                                    label = { Text(CopilotCodeReviewOptions.effortLabel(effort)) }
                                )
                            }
                    }
                    settings.severityFilter?.let { current ->
                        Text(
                            tr("Comment severity filter"),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            CopilotCodeReviewOptions.severityFilters.forEach { (value, label) ->
                                AssistChip(
                                    onClick = {
                                        if (value != current) {
                                            pending = "Set severity filter to \"$label\"?" to
                                                CopilotCodeReviewUpdateRequest(severityFilter = value)
                                        }
                                    },
                                    enabled = !busy && value != current,
                                    label = { Text(label) }
                                )
                            }
                        }
                    }
                    settings.customInstructionsEnabled?.let { enabled ->
                        CopilotToggleRow(
                            label = "Use repository custom instructions",
                            checked = enabled,
                            busy = busy
                        ) { wanted ->
                            pending =
                                (if (wanted) "Allow reviews to use repository custom instructions?"
                                else "Stop reviews using repository custom instructions?") to
                                    CopilotCodeReviewUpdateRequest(customInstructionsEnabled = wanted)
                        }
                    }
                    settings.mcpEnabled?.let { enabled ->
                        CopilotToggleRow(
                            label = "Allow MCP tools in reviews",
                            checked = enabled,
                            busy = busy
                        ) { wanted ->
                            pending =
                                (if (wanted) "Allow reviews to use MCP servers?"
                                else "Stop reviews using MCP servers?") to
                                    CopilotCodeReviewUpdateRequest(mcpEnabled = wanted)
                        }
                    }
                    settings.crossRepoContextEnabled?.let { enabled ->
                        CopilotToggleRow(
                            label = "Allow public repository search",
                            checked = enabled,
                            busy = busy
                        ) { wanted ->
                            pending =
                                (if (wanted) "Allow reviews to use public repository search?"
                                else "Stop reviews using public repository search?") to
                                    CopilotCodeReviewUpdateRequest(crossRepoContextEnabled = wanted)
                        }
                    }
                }
            }
            repository?.let { repo ->
                TextButton(
                    onClick = {
                        onOpenUrl(CopilotCodeReviewOptions.settingsUrl(repo.owner.login, repo.name))
                    }
                ) { Text(tr("Open Copilot code review settings on GitHub")) }
            }
        }
    }
}

@Composable
private fun CopilotToggleRow(
    label: String,
    checked: Boolean,
    busy: Boolean,
    onWanted: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(tr(label), modifier = Modifier.weight(1f))
        Switch(checked = checked, enabled = !busy, onCheckedChange = onWanted)
    }
}
