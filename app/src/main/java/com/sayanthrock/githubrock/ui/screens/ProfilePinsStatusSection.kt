package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.core.model.GitHubPinnedRepository
import com.sayanthrock.githubrock.core.model.GitHubProfileDetails
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.data.repository.ProfilePinsStatusRepository
import com.sayanthrock.githubrock.ui.components.GlassCard

/**
 * Profile status + pinned repositories, straight from GitHub GraphQL.
 * Editing is only offered on your own profile while signed in; every save
 * goes to GitHub and any refusal is shown honestly (nothing is faked).
 */
@Composable
internal fun ProfilePinsStatusSection(
    details: GitHubProfileDetails?,
    isOwnProfile: Boolean,
    connected: Boolean,
    pinnable: List<GitHubPinnedRepository>,
    pinnableLoading: Boolean,
    pinsSaving: Boolean,
    statusSaving: Boolean,
    actionError: String?,
    actionMessage: String?,
    onLoadPinnable: () -> Unit,
    onSavePins: (List<String>) -> Unit,
    onSaveStatus: (emoji: String?, message: String?, limitedAvailability: Boolean) -> Unit,
    onClearStatus: () -> Unit,
    onOpenPinned: (GitHubPinnedRepository) -> Unit,
    onOpenGitHubProfile: () -> Unit,
    onClearAction: () -> Unit = {}
) {
    val canEdit = isOwnProfile && connected
    val status = details?.status
    val pinned = details?.pinnedRepositories.orEmpty()
    var showStatusDialog by remember { mutableStateOf(false) }
    var showPinsDialog by remember { mutableStateOf(false) }
    // A successful save reports a message; close the editor then. Errors
    // keep the dialog open so the honest GitHub message stays visible.
    LaunchedEffect(actionMessage) {
        if (actionMessage != null) {
            showStatusDialog = false
            showPinsDialog = false
        }
    }

    GlassCard {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    tr("Status"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (canEdit) {
                    OutlinedButton(onClick = { onClearAction(); showStatusDialog = true }, enabled = !statusSaving) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr(if (status?.isSet == true) "Edit status" else "Set status"))
                    }
                }
            }
            if (status?.isSet == true) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    status.emoji?.let { Text(it, style = MaterialTheme.typography.titleMedium) }
                    Text(
                        status.message ?: tr("Busy"),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (status.limitedAvailability) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                tr("Busy"),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            } else {
                Text(
                    tr("No status set."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    Icons.Default.Star,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    tr("Pinned repositories"),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                if (canEdit) {
                    OutlinedButton(
                        onClick = {
                            onClearAction()
                            showPinsDialog = true
                            onLoadPinnable()
                        },
                        enabled = !pinsSaving
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Edit pins"))
                    }
                }
            }
            if (pinned.isEmpty()) {
                Text(
                    tr("No pinned repositories on this profile."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                pinned.forEach { repository ->
                    Surface(
                        onClick = { onOpenPinned(repository) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    repository.nameWithOwner,
                                    modifier = Modifier.weight(1f),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (repository.isPrivate) {
                                    Text(
                                        tr("Private"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    Icons.Default.Star,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    repository.stars.toString(),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            repository.description?.let { description ->
                                Text(
                                    description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            repository.language?.let { language ->
                                Text(
                                    language,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }
            }
            if (canEdit) {
                TextButton(onClick = onOpenGitHubProfile) {
                    Text(tr("Edit pins on GitHub profile page"))
                }
            }
            actionMessage?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            }
            actionError?.let { message ->
                Text(message, color = MaterialTheme.colorScheme.error)
            }
        }
    }

    if (showStatusDialog) {
        var emoji by remember(status) { mutableStateOf(status?.emoji.orEmpty()) }
        var message by remember(status) { mutableStateOf(status?.message.orEmpty()) }
        var busy by remember(status) { mutableStateOf(status?.limitedAvailability == true) }
        AlertDialog(
            onDismissRequest = { if (!statusSaving) showStatusDialog = false },
            title = { Text(tr("Set status")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = emoji,
                        onValueChange = { emoji = it.take(ProfilePinsStatusRepository.MAX_EMOJI_LENGTH) },
                        label = { Text(tr("Emoji")) },
                        placeholder = { Text(":wave:") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = message,
                        onValueChange = { message = it.take(ProfilePinsStatusRepository.MAX_MESSAGE_LENGTH) },
                        label = { Text(tr("Status message")) },
                        placeholder = { Text(tr("What are you doing?")) },
                        supportingText = {
                            Text("${message.length}/${ProfilePinsStatusRepository.MAX_MESSAGE_LENGTH}")
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tr("Busy"), fontWeight = FontWeight.SemiBold)
                            Text(
                                tr("Show that you are not fully available."),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = busy, onCheckedChange = { busy = it })
                    }
                    if (statusSaving) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text(tr("Saving to GitHub…"))
                        }
                    }
                    actionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSaveStatus(emoji, message, busy) },
                    enabled = !statusSaving
                ) { Text(tr("Save status")) }
            },
            dismissButton = {
                Row {
                    if (status?.isSet == true) {
                        TextButton(
                            onClick = { onClearStatus() },
                            enabled = !statusSaving
                        ) { Text(tr("Clear status")) }
                    }
                    TextButton(
                        onClick = { showStatusDialog = false },
                        enabled = !statusSaving
                    ) { Text(tr("Cancel")) }
                }
            }
        )
    }

    if (showPinsDialog) {
        val candidates = remember(pinnable, pinned) {
            (pinnable + pinned).distinctBy { it.nodeId }
        }
        var selectedIds by remember(pinned) { mutableStateOf(pinned.map { it.nodeId }) }
        var query by remember { mutableStateOf("") }
        var localNote by remember { mutableStateOf<String?>(null) }
        val byId = remember(candidates) { candidates.associateBy { it.nodeId } }
        val visibleCandidates = candidates.filter {
            query.isBlank() || it.nameWithOwner.contains(query.trim(), ignoreCase = true)
        }
        AlertDialog(
            onDismissRequest = { if (!pinsSaving) showPinsDialog = false },
            title = { Text(tr("Edit pinned repositories")) },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 540.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        tr("Choose up to 6 repositories. Use the arrows to change their order, then save."),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (selectedIds.isNotEmpty()) {
                        Text(tr("Pinned order"), fontWeight = FontWeight.Bold)
                        selectedIds.forEachIndexed { index, nodeId ->
                            val repository = byId[nodeId]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "${index + 1}. ${repository?.nameWithOwner ?: nodeId}",
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    fontWeight = FontWeight.SemiBold
                                )
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            selectedIds = selectedIds.toMutableList().apply {
                                                val item = removeAt(index)
                                                add(index - 1, item)
                                            }
                                        }
                                    },
                                    enabled = index > 0 && !pinsSaving
                                ) {
                                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = tr("Move up"))
                                }
                                IconButton(
                                    onClick = {
                                        if (index < selectedIds.lastIndex) {
                                            selectedIds = selectedIds.toMutableList().apply {
                                                val item = removeAt(index)
                                                add(index + 1, item)
                                            }
                                        }
                                    },
                                    enabled = index < selectedIds.lastIndex && !pinsSaving
                                ) {
                                    Icon(Icons.Default.KeyboardArrowDown, contentDescription = tr("Move down"))
                                }
                                IconButton(
                                    onClick = { selectedIds = selectedIds - nodeId },
                                    enabled = !pinsSaving
                                ) {
                                    Icon(Icons.Default.Close, contentDescription = tr("Unpin"))
                                }
                            }
                        }
                    }
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        label = { Text(tr("Search your repositories")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    when {
                        pinnableLoading -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text(tr("Loading repositories from GitHub…"))
                        }
                        candidates.isEmpty() -> Text(
                            tr("GitHub returned no repositories you can pin."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        else -> visibleCandidates.forEach { repository ->
                            val checked = repository.nodeId in selectedIds
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    enabled = !pinsSaving,
                                    onCheckedChange = { want ->
                                        localNote = null
                                        selectedIds = when {
                                            want && selectedIds.size >= ProfilePinsStatusRepository.MAX_PINNED -> {
                                                localNote = "GitHub allows at most " +
                                                    "${ProfilePinsStatusRepository.MAX_PINNED} pinned repositories. " +
                                                    "Unpin one first."
                                                selectedIds
                                            }
                                            want -> selectedIds + repository.nodeId
                                            else -> selectedIds - repository.nodeId
                                        }
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        repository.nameWithOwner,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    repository.description?.let { description ->
                                        Text(
                                            description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                if (repository.isPrivate) {
                                    Text(
                                        tr("Private"),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    localNote?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    if (pinsSaving) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp))
                            Text(tr("Saving pins to GitHub…"))
                        }
                    }
                    actionError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                    Spacer(Modifier.height(2.dp))
                    TextButton(onClick = onOpenGitHubProfile) {
                        Text(tr("Edit pins on GitHub profile page"))
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { onSavePins(selectedIds) },
                    enabled = !pinsSaving && !pinnableLoading
                ) { Text(tr("Save pins")) }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPinsDialog = false },
                    enabled = !pinsSaving
                ) { Text(tr("Cancel")) }
            }
        )
    }
}
