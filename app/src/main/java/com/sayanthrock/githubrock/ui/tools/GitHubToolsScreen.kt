package com.sayanthrock.githubrock.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.ui.components.GlassCard
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.theme.RockSpacing

/** Native capability hub. It deliberately reports unsupported/permission-gated work instead of exposing fake actions. */
@Composable
fun GitHubToolsScreen(
    onBack: () -> Unit,
    onOpenRepositories: () -> Unit,
    onOpenBuilds: () -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenProfile: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = StandardScreenPadding,
        verticalArrangement = Arrangement.spacedBy(RockSpacing.sm)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                androidx.compose.material3.IconButton(onClick = onBack, modifier = Modifier.heightIn(min = 48.dp)) {
                    androidx.compose.material3.Icon(RockIcon.Back.vector(), contentDescription = "Back")
                }
                Column(Modifier.weight(1f)) {
                    Text("GitHub Tools", style = MaterialTheme.typography.headlineMedium)
                    Text("Real capabilities available in GitHub Rock", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(RockSpacing.xs)) {
                    Text("Capability status", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Available means a native user path exists. Permission required, Partial, and Unsupported states are shown explicitly instead of behaving like fake buttons.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        GitHubCapability.Group.entries.forEach { group ->
            item {
                Text(group.title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = RockSpacing.xs))
            }
            items(GitHubCapabilityRegistry.all.filter { it.group == group }, key = { it.name }) { capability ->
                CapabilityRow(capability)
            }
        }

        item {
            Spacer(Modifier.height(RockSpacing.xs))
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Open existing native workspaces", style = MaterialTheme.typography.titleMedium)
                    TextButton(onClick = onOpenRepositories, modifier = Modifier.heightIn(min = 48.dp)) { Text("Repositories") }
                    TextButton(onClick = onOpenBuilds, modifier = Modifier.heightIn(min = 48.dp)) { Text("Builds / Actions") }
                    TextButton(onClick = onOpenAccounts, modifier = Modifier.heightIn(min = 48.dp)) { Text("Accounts & organizations") }
                    TextButton(onClick = onOpenProfile, modifier = Modifier.heightIn(min = 48.dp)) { Text("Profile") }
                }
            }
        }
    }
}

@Composable
private fun CapabilityRow(capability: GitHubCapability) {
    val stateLabel = when (capability.state) {
        GitHubCapabilityState.Available -> "Available"
        GitHubCapabilityState.PermissionRequired -> "Permission required"
        GitHubCapabilityState.Partial -> "Partial"
        GitHubCapabilityState.Unsupported -> "Not supported"
        GitHubCapabilityState.Unauthenticated -> "Sign in required"
        GitHubCapabilityState.Error -> "Unavailable"
    }
    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(capability.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                Text(stateLabel, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
            capability.reason?.let { Text(it, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        }
    }
}
