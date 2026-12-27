package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Switch
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.AiScanLinks
import com.sayanthrock.githubrock.core.model.AiScanState
import com.sayanthrock.githubrock.core.model.SecurityAdvisory
import com.sayanthrock.githubrock.ui.components.GlassCard

@Composable
internal fun RepositorySecuritySection(
    repository: GitHubRepositoryModel?,
    advisories: List<SecurityAdvisory>,
    securityPolicy: String?,
    onOpenUrl: (String) -> Unit,
    aiScan: AiScanState? = null,
    aiScanBusy: Boolean = false,
    onSetWeeklyAiScan: (Boolean) -> Unit = {}
) {
    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Security"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(tr("Published security advisories and this repository's SECURITY.md policy."), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (advisories.isEmpty()) {
            GlassCard { Text(tr("No published security advisories."), color = MaterialTheme.colorScheme.onSurfaceVariant) }
        } else {
            advisories.forEach { advisory -> SecurityAdvisoryCard(advisory, onOpenUrl) }
        }
        AiScanCard(repository, aiScan, aiScanBusy, onSetWeeklyAiScan, onOpenUrl)
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(tr("Security policy"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (securityPolicy == null) Text(tr("No SECURITY.md policy was found in the default branch."), color = MaterialTheme.colorScheme.onSurfaceVariant)
                else SecurityPolicyMarkdown(securityPolicy, onOpenUrl)
            }
        }
    }
}

@Composable
private fun SecurityAdvisoryCard(advisory: SecurityAdvisory, onOpenUrl: (String) -> Unit) {
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(advisory.summary.ifBlank { advisory.ghsaId }, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                advisory.severity?.takeIf(String::isNotBlank)?.let { severity -> AssistChip(onClick = {}, enabled = false, label = { Text(severity.uppercase()) }) }
                Text(advisory.ghsaId, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                advisory.cveId?.takeIf(String::isNotBlank)?.let { cve -> Text(cve, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            advisory.description?.takeIf(String::isNotBlank)?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (advisory.htmlUrl.isNotBlank()) TextButton(onClick = { onOpenUrl(advisory.htmlUrl) }) { Text(tr("Open advisory")) }
        }
    }
}

@Composable
private fun SecurityPolicyMarkdown(markdown: String, onOpenUrl: (String) -> Unit) {
    val blocks = androidx.compose.runtime.remember(markdown) { com.sayanthrock.githubrock.core.util.MarkdownRenderer.render(markdown) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        blocks.forEach { block ->
            when (block.kind) {
                com.sayanthrock.githubrock.core.util.MarkdownBlockKind.Heading -> Text(block.text, style = when (block.level) { 1 -> MaterialTheme.typography.headlineSmall; 2 -> MaterialTheme.typography.titleLarge; else -> MaterialTheme.typography.titleMedium }, fontWeight = FontWeight.Bold)
                com.sayanthrock.githubrock.core.util.MarkdownBlockKind.Bullet -> InlineMarkdownText("• ${block.text}", MaterialTheme.typography.bodyLarge, onOpenUrl)
                com.sayanthrock.githubrock.core.util.MarkdownBlockKind.Task -> Text(if (block.checked) "☑ ${block.text}" else "☐ ${block.text}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                com.sayanthrock.githubrock.core.util.MarkdownBlockKind.Quote, com.sayanthrock.githubrock.core.util.MarkdownBlockKind.Alert -> InlineMarkdownText(block.text, MaterialTheme.typography.bodyLarge, onOpenUrl)
                com.sayanthrock.githubrock.core.util.MarkdownBlockKind.Code -> GlassCard { Text(block.text, fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace) }
                com.sayanthrock.githubrock.core.util.MarkdownBlockKind.Divider -> androidx.compose.material3.HorizontalDivider()
                else -> InlineMarkdownText(block.text, MaterialTheme.typography.bodyLarge, onOpenUrl)
            }
        }
    }
}

@Composable
private fun AiScanCard(
    repository: GitHubRepositoryModel?,
    aiScan: AiScanState?,
    busy: Boolean,
    onSetWeeklyAiScan: (Boolean) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var confirmEnable by remember { mutableStateOf(false) }
    if (confirmEnable) {
        AlertDialog(
            onDismissRequest = { confirmEnable = false },
            title = { Text(tr("Enable weekly AI Scan?")) },
            text = {
                Text(
                    tr(
                        "Weekly AI Scan is a public preview for GitHub Team and Enterprise Cloud. " +
                            "Each scan consumes Code Security AI credits and GitHub Actions minutes. " +
                            "The first scan runs within 7 days, then on the same day and time each week. " +
                            "Repository admin or security manager access is required."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = { confirmEnable = false; onSetWeeklyAiScan(true) }) {
                    Text(tr("Enable weekly scan"))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmEnable = false }) { Text(tr("Cancel")) }
            }
        )
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(tr("Weekly AI Scan"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                tr(
                    "Full-repository code scanning AI Scan on a weekly schedule. Public preview " +
                        "for GitHub Team and Enterprise Cloud; each scan consumes Code Security " +
                        "AI credits and GitHub Actions minutes."
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            when (aiScan) {
                null -> Text(tr("Loading AI Scan status…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                is AiScanState.Unavailable -> Text(aiScan.reason, color = MaterialTheme.colorScheme.onSurfaceVariant)
                is AiScanState.Available -> {
                    val enablement = aiScan.enablement
                    Text(
                        tr(
                            "Repository AI Scan: " +
                                (enablement.repositoryScan ?: "unknown") +
                                " · Weekly schedule: " +
                                (enablement.scheduledRepositoryScan ?: "unknown")
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(tr("Weekly scheduled scan"), modifier = Modifier.weight(1f))
                        if (busy) CircularProgressIndicator(Modifier.size(22.dp))
                        Switch(
                            checked = enablement.weeklyEnabled,
                            enabled = !busy,
                            onCheckedChange = { wanted ->
                                if (wanted) confirmEnable = true else onSetWeeklyAiScan(false)
                            }
                        )
                    }
                }
            }
            Text(
                tr(
                    "Last and next scan times, and starting a scan now, are on the GitHub " +
                        "code scanning page; GitHub does not provide them through the API."
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            repository?.let { repo ->
                TextButton(
                    onClick = { onOpenUrl(AiScanLinks.codeScanningUrl(repo.owner.login, repo.name)) }
                ) { Text(tr("Open code scanning on GitHub")) }
            }
        }
    }
}
