package com.sayanthrock.githubrock.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.ForkOptions

/**
 * Full Fork options: owner (personal/organization), name, description,
 * copy default branch only, create fork, open fork, sync fork with upstream,
 * and copy clone URLs (HTTPS / SSH / GitHub CLI).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForkRepositorySheet(
    repository: GitHubRepositoryModel,
    owners: List<String>,
    ownersLoading: Boolean,
    busy: Boolean,
    error: String?,
    createdFork: GitHubRepositoryModel?,
    onLoadOwners: () -> Unit,
    onCreateFork: (organization: String?, name: String, description: String, defaultBranchOnly: Boolean) -> Unit,
    onSyncFork: () -> Unit,
    onOpenFork: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var selectedOwner by remember(repository.id) { mutableStateOf<String?>(null) }
    var name by remember(repository.id) { mutableStateOf(repository.name) }
    var description by remember(repository.id) { mutableStateOf(repository.description.orEmpty()) }
    var defaultBranchOnly by remember(repository.id) { mutableStateOf(false) }
    LaunchedEffect(repository.id) { onLoadOwners() }
    LaunchedEffect(owners) { if (selectedOwner == null) selectedOwner = owners.firstOrNull() }

    fun copy(label: String, value: String) {
        context.getSystemService(ClipboardManager::class.java)
            ?.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 1f),
        contentColor = MaterialTheme.colorScheme.onSurface,
        scrimColor = Color.Black.copy(alpha = 0.55f)
    ) {
        Column(
            Modifier.fillMaxWidth().navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(tr("Fork") + " ${repository.fullName}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(
                "${repository.forks} forks • " + tr("GitHub will create a separate repository copy. This does not change the original repository."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (repository.private) {
                Text(
                    tr("Private repository: forking needs the owner's permission, and private forks cannot go to an organization on GitHub Free."),
                    color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall
                )
            }
            if (repository.allowForking == false) {
                Text(tr("Forking is disabled for this repository."), color = MaterialTheme.colorScheme.error)
            }
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

            createdFork?.let { fork ->
                Text(tr("Fork created") + ": ${fork.fullName}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                Button(onClick = { onOpenFork(fork.htmlUrl) }, Modifier.fillMaxWidth()) { Text(tr("Open fork")) }
                CloneCopyRows(fork, ::copy)
            }

            Text(tr("Owner"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            when {
                ownersLoading -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularProgressIndicator(); Text(tr("Loading your accounts…"))
                }
                owners.isEmpty() && error != null -> OutlinedButton(onClick = onLoadOwners) { Text(tr("Retry")) }
                owners.isEmpty() -> Text(
                    tr("Sign in with GitHub to fork. Guest mode is read-only."),
                    color = MaterialTheme.colorScheme.error
                )
                else -> owners.forEachIndexed { index, owner ->
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .clickable(role = Role.RadioButton) { selectedOwner = owner },
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = selectedOwner == owner, onClick = { selectedOwner = owner })
                        Text(if (index == 0) "$owner (${tr("personal")})" else owner)
                    }
                }
            }

            OutlinedTextField(
                value = name, onValueChange = { name = it }, singleLine = true,
                label = { Text(tr("Repository name")) },
                isError = name.isNotBlank() && !ForkOptions.isValidRepositoryName(name),
                supportingText = {
                    if (name.isNotBlank() && !ForkOptions.isValidRepositoryName(name)) {
                        Text(tr("Use letters, numbers, dots, hyphens or underscores."))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = description, onValueChange = { description = it },
                label = { Text(tr("Description (optional)")) },
                minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth()
            )
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .clickable(role = Role.Checkbox) { defaultBranchOnly = !defaultBranchOnly },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = defaultBranchOnly, onCheckedChange = { defaultBranchOnly = it })
                Column {
                    Text(tr("Copy the default branch only"))
                    Text(
                        tr("Otherwise all branches are copied into the new fork."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Button(
                onClick = {
                    val owner = selectedOwner
                    onCreateFork(
                        owner?.takeIf { it != owners.firstOrNull() },
                        name.trim(), description.trim(), defaultBranchOnly
                    )
                },
                enabled = !busy && selectedOwner != null && ForkOptions.isValidRepositoryName(name) &&
                    repository.allowForking != false,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (busy) CircularProgressIndicator(Modifier.padding(end = 8.dp))
                Text(tr("Create fork"))
            }

            if (repository.fork) {
                HorizontalDivider()
                Text(tr("Sync fork"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    repository.parent?.fullName?.takeIf(String::isNotBlank)
                        ?.let { tr("Forked from") + " $it • " + tr("Branch") + ": ${repository.defaultBranch}" }
                        ?: tr("Sync this fork's default branch with its upstream parent."),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(onClick = onSyncFork, enabled = !busy, modifier = Modifier.fillMaxWidth()) {
                    Text(tr("Sync fork with upstream"))
                }
            }

            HorizontalDivider()
            Text(tr("Clone"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            CloneCopyRows(repository, ::copy)
            TextButton(onClick = onDismiss, Modifier.fillMaxWidth()) { Text(tr("Close")) }
        }
    }
}

@Composable
private fun CloneCopyRows(repository: GitHubRepositoryModel, copy: (String, String) -> Unit) {
    val https = ForkOptions.httpsCloneUrl(repository.fullName, repository.cloneUrl)
    val ssh = ForkOptions.sshCloneUrl(repository.fullName, repository.sshUrl)
    val cli = ForkOptions.cliCloneCommand(repository.fullName)
    listOf("HTTPS" to https, "SSH" to ssh, "GitHub CLI" to cli).forEach { (label, value) ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(label, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(onClick = { copy(label, value) }) { Text(tr("Copy")) }
        }
    }
}
