package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.local.UpdateHistoryAction
import com.sayanthrock.githubrock.data.local.UpdateHistoryEntity
import com.sayanthrock.githubrock.ui.components.RockEmptyStateCard
import com.sayanthrock.githubrock.ui.components.RockScreenHeroHeader
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun UpdateHistoryScreen(
    onBack: () -> Unit,
    viewModel: UpdateHistoryViewModel = hiltViewModel()
) {
    val allEntries by viewModel.entries.collectAsStateWithLifecycle()
    var actionFilter by rememberSaveable { mutableStateOf<String?>(null) }
    val entries = remember(allEntries, actionFilter) {
        filterUpdateHistory(allEntries, actionFilter)
    }
    val groups = remember(entries) { groupUpdateHistoryByDate(entries) }
    var showClearDialog by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = RockSpacing.screen, vertical = RockSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        RockScreenHeroHeader(
            title = tr("Update history"),
            eyebrow = tr("LOG"),
            subtitle = tr("Installs, updates and downgrades completed through GitHub Rock"),
            onBack = onBack,
            trailing = if (allEntries.isNotEmpty()) {
                {
                    IconButton(onClick = { showClearDialog = true }) {
                        Icon(Icons.Default.Delete, contentDescription = tr("Clear history"))
                    }
                }
            } else null
        )

        if (allEntries.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    null to tr("All"),
                    UpdateHistoryAction.INSTALL to tr("Installed"),
                    UpdateHistoryAction.UPDATE to tr("Updated"),
                    UpdateHistoryAction.DOWNGRADE to tr("Downgraded"),
                    UpdateHistoryAction.REINSTALL to tr("Reinstalled")
                ).forEach { (value, label) ->
                    FilterChip(
                        selected = actionFilter == value,
                        onClick = { actionFilter = value },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (entries.isEmpty()) {
            RockEmptyStateCard(
                icon = Icons.Default.History,
                title = tr("No update history yet"),
                subtitle = tr("Completed APK installs, updates and downgrades will be logged here automatically, with release notes saved for offline viewing.")
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp + com.sayanthrock.githubrock.ui.navigation.LocalNavigationBottomInset.current),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                groups.forEach { group ->
                    item(key = "header-${group.date}") {
                        Text(
                            group.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(group.entries, key = { it.id }) { entry ->
                        UpdateHistoryCard(entry)
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text(tr("Clear update history?")) },
            text = { Text(tr("This clears the recorded install and update history list. Installed apps are not affected.")) },
            confirmButton = {
                TextButton(onClick = { viewModel.clear(); showClearDialog = false }) { Text(tr("Clear")) }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text(tr("Cancel")) }
            }
        )
    }
}

@Composable
private fun UpdateHistoryCard(entry: UpdateHistoryEntity) {
    var expanded by rememberSaveable(entry.id) { mutableStateOf(false) }
    val timeLabel = remember(entry.installedAt) {
        runCatching {
            DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
                .withZone(ZoneId.systemDefault())
                .format(Instant.ofEpochMilli(entry.installedAt))
        }.getOrDefault("")
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RockRadius.lg),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .55f))
    ) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(entry.appName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        listOfNotNull(entry.repositoryFullName, entry.packageName).joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (timeLabel.isNotBlank()) {
                    Text(timeLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.secondaryContainer
                ) {
                    Text(
                        tr(updateHistoryActionLabel(entry)),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = .12f)
                ) {
                    Text(
                        formatUpdateVersionTransition(entry.previousVersionName, entry.newVersionName),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            entry.releaseTag?.takeIf(String::isNotBlank)?.let { tag ->
                Text(
                    tag,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            entry.releaseNotes?.takeIf(String::isNotBlank)?.let { notes ->
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) tr("Hide release notes") else tr("Release notes"))
                }
                if (expanded) {
                    // Saved with the download: full text, viewable offline.
                    Text(
                        notes,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
