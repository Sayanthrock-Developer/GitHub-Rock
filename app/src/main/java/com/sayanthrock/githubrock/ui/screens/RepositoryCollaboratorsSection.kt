package com.sayanthrock.githubrock.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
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
import com.sayanthrock.githubrock.core.model.CollaboratorPermission
import com.sayanthrock.githubrock.core.model.CollaboratorPolicy
import com.sayanthrock.githubrock.core.model.RepositoryCollaborator
import com.sayanthrock.githubrock.core.model.RepositoryInvitation
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.components.GitHubAvatar
import com.sayanthrock.githubrock.ui.components.GlassCard

/**
 * Real repository collaborators: list, pending invitations, invite/add with
 * a permission, change permission, and remove/cancel with confirmation.
 * Every action goes to GitHub; a refusal is shown by the ViewModel, never
 * hidden behind a fake success.
 */
@Composable
fun RepositoryCollaboratorsSection(
    state: RepositoryDetailState,
    repositoryOwnerLogin: String?,
    onRefresh: () -> Unit,
    onAddOrUpdate: (String, CollaboratorPermission, (Boolean) -> Unit) -> Unit,
    onRemove: (String) -> Unit,
    onCancelInvitation: (RepositoryInvitation) -> Unit
) {
    val canManage = state.viewerIsAdmin != false
    val availablePermissions = CollaboratorPolicy.availablePermissions(state.repositoryOwnerType)
    var showAdd by remember { mutableStateOf(false) }
    var newUsername by remember { mutableStateOf("") }
    var newPermission by remember { mutableStateOf(CollaboratorPermission.Push) }
    var changeTarget by remember { mutableStateOf<Pair<String, CollaboratorPermission?>?>(null) }
    var changePermission by remember { mutableStateOf(CollaboratorPermission.Push) }
    var removeTarget by remember { mutableStateOf<RepositoryCollaborator?>(null) }
    var cancelTarget by remember { mutableStateOf<RepositoryInvitation?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        GlassCard(Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(tr("Collaborators"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    tr("People with access to this repository, exactly as GitHub reports them. " +
                        "Only a repository admin can add, change or remove collaborators."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.viewerIsAdmin == false) {
                    Text(
                        tr("You do not have admin access to this repository, so collaborators " +
                            "cannot be changed from your account. The list below is read-only."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                if (state.repositoryOwnerType.equals("User", ignoreCase = true)) {
                    Text(
                        tr("This repository belongs to a personal account. GitHub accepts " +
                            "Read, Write or Admin here; Triage and Maintain are only for " +
                            "organization repositories."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            newUsername = ""
                            newPermission = CollaboratorPermission.Push
                            showAdd = true
                        },
                        enabled = canManage && !state.collaboratorsBusy
                    ) { Text(tr("Add collaborator")) }
                    OutlinedButton(onClick = onRefresh, enabled = !state.collaboratorsBusy) {
                        Text(tr("Refresh"))
                    }
                }
                if (state.collaboratorsBusy) {
                    Text(tr("Working…"), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        if (state.collaborators.isEmpty()) {
            Text(
                tr("No collaborators were returned by GitHub for this repository."),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        state.collaborators.forEach { collaborator ->
            val isOwner = repositoryOwnerLogin != null &&
                collaborator.login.equals(repositoryOwnerLogin, ignoreCase = true)
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GitHubAvatar(
                            imageUrl = collaborator.avatarUrl,
                            fallbackText = collaborator.login,
                            contentDescription = collaborator.login,
                            modifier = Modifier.size(40.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text("@${collaborator.login}", fontWeight = FontWeight.Bold)
                            Text(
                                when {
                                    isOwner -> tr("Repository owner")
                                    collaborator.permission != null ->
                                        collaborator.permission!!.label + " • " +
                                            collaborator.permission!!.description
                                    else -> tr("Permission not reported by GitHub")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canManage && !isOwner) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    changeTarget = collaborator.login to collaborator.permission
                                    changePermission = collaborator.permission
                                        ?.takeIf { it in availablePermissions }
                                        ?: CollaboratorPermission.Push
                                },
                                enabled = !state.collaboratorsBusy
                            ) { Text(tr("Change permission")) }
                            TextButton(
                                onClick = { removeTarget = collaborator },
                                enabled = !state.collaboratorsBusy
                            ) { Text(tr("Remove")) }
                        }
                    }
                }
            }
        }

        Text(tr("Pending invitations"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        state.collaboratorInvitationsError?.let { error ->
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (state.collaboratorInvitations.isEmpty() && state.collaboratorInvitationsError == null) {
            Text(
                tr("No pending invitations. Invited people appear here until they accept."),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        state.collaboratorInvitations.forEach { invitation ->
            val login = invitation.invitee?.login.orEmpty()
            GlassCard(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GitHubAvatar(
                            imageUrl = invitation.invitee?.avatarUrl,
                            fallbackText = login.ifBlank { "?" },
                            contentDescription = login,
                            modifier = Modifier.size(40.dp)
                        )
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (login.isBlank()) tr("Invited user") else "@$login",
                                fontWeight = FontWeight.Bold
                            )
                            val permissionLabel = invitation.permission?.label
                                ?: tr("Permission not reported by GitHub")
                            val invitationState = if (invitation.expired) {
                                tr("Invitation expired")
                            } else {
                                tr("Waiting to accept")
                            }
                            Text(
                                "$permissionLabel • $invitationState",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (canManage && login.isNotBlank()) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            TextButton(
                                onClick = {
                                    changeTarget = login to invitation.permission
                                    changePermission = invitation.permission
                                        ?.takeIf { it in availablePermissions }
                                        ?: CollaboratorPermission.Push
                                },
                                enabled = !state.collaboratorsBusy
                            ) { Text(tr("Change permission")) }
                            TextButton(
                                onClick = { cancelTarget = invitation },
                                enabled = !state.collaboratorsBusy
                            ) { Text(tr("Cancel invitation")) }
                        }
                    }
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text(tr("Add collaborator")) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newUsername,
                        onValueChange = { newUsername = it },
                        label = { Text(tr("GitHub username")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        tr("GitHub sends an invitation unless they can be added immediately. " +
                            "They get access only after accepting an invitation."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionPicker(
                        available = availablePermissions,
                        selected = newPermission,
                        onSelect = { newPermission = it }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddOrUpdate(newUsername, newPermission) { success ->
                            if (success) showAdd = false
                        }
                    },
                    enabled = CollaboratorPolicy.isValidUsername(newUsername) &&
                        !state.collaboratorsBusy
                ) { Text(tr("Add / invite")) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(tr("Cancel")) } }
        )
    }

    changeTarget?.let { (login, current) ->
        AlertDialog(
            onDismissRequest = { changeTarget = null },
            title = { Text(tr("Change permission")) },
            text = {
                Column(
                    Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "@$login" + (current?.let { " • " + tr("Now") + ": " + it.label } ?: ""),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    PermissionPicker(
                        available = availablePermissions,
                        selected = changePermission,
                        onSelect = { changePermission = it }
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onAddOrUpdate(login, changePermission) { success ->
                            if (success) changeTarget = null
                        }
                    },
                    enabled = !state.collaboratorsBusy
                ) { Text(tr("Save permission")) }
            },
            dismissButton = { TextButton(onClick = { changeTarget = null }) { Text(tr("Cancel")) } }
        )
    }

    removeTarget?.let { collaborator ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text(tr("Remove collaborator?")) },
            text = {
                Text(
                    "@${collaborator.login} " + tr(
                        "will lose access to this repository. Their past commits, issues " +
                            "and pull requests stay. You can invite them again later."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    removeTarget = null
                    onRemove(collaborator.login)
                }) { Text(tr("Remove")) }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text(tr("Cancel")) } }
        )
    }

    cancelTarget?.let { invitation ->
        val login = invitation.invitee?.login.orEmpty()
        AlertDialog(
            onDismissRequest = { cancelTarget = null },
            title = { Text(tr("Cancel invitation?")) },
            text = {
                Text(
                    (if (login.isBlank()) "" else "@$login ") + tr(
                        "will no longer be able to accept this invitation. " +
                            "You can invite them again later."
                    )
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    cancelTarget = null
                    onCancelInvitation(invitation)
                }) { Text(tr("Cancel invitation")) }
            },
            dismissButton = { TextButton(onClick = { cancelTarget = null }) { Text(tr("Keep invitation")) } }
        )
    }
}

@Composable
private fun PermissionPicker(
    available: List<CollaboratorPermission>,
    selected: CollaboratorPermission,
    onSelect: (CollaboratorPermission) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        available.forEach { permission ->
            Row(
                Modifier.fillMaxWidth()
                    .clickable { onSelect(permission) }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RadioButton(
                    selected = selected == permission,
                    onClick = { onSelect(permission) }
                )
                Column(Modifier.weight(1f)) {
                    Text(tr(permission.label), fontWeight = FontWeight.Bold)
                    Text(
                        tr(permission.description),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
