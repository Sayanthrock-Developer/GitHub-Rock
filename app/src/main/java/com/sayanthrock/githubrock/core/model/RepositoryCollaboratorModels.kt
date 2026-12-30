package com.sayanthrock.githubrock.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Repository collaborator permission levels accepted by GitHub's REST API
 * (PUT /repos/{owner}/{repo}/collaborators/{username}).
 *
 * Organization-owned repositories accept all five. Repositories owned by a
 * personal account accept only pull, push and admin; triage and maintain
 * return HTTP 422 there, which the UI explains instead of hiding.
 */
enum class CollaboratorPermission(
    val apiValue: String,
    val label: String,
    val description: String
) {
    Pull("pull", "Read", "Can view and clone. Cannot push or change settings."),
    Triage("triage", "Triage", "Can manage issues and pull requests. Cannot push code. Organization repositories only."),
    Push("push", "Write", "Can push code and manage issues and pull requests."),
    Maintain("maintain", "Maintain", "Can manage the repository without sensitive or destructive actions. Organization repositories only."),
    Admin("admin", "Admin", "Full access, including settings and managing collaborators.");

    companion object {
        fun fromApiValue(value: String?): CollaboratorPermission? = when (value?.lowercase()) {
            "pull", "read" -> Pull
            "triage" -> Triage
            "push", "write" -> Push
            "maintain" -> Maintain
            "admin" -> Admin
            else -> null
        }
    }
}

/** Base role permissions GitHub reports for a collaborator or the viewer. */
@Serializable
data class RepositoryPermissions(
    val admin: Boolean = false,
    val maintain: Boolean = false,
    val push: Boolean = false,
    val triage: Boolean = false,
    val pull: Boolean = false
) {
    /** Highest permission actually granted, or null when none is reported. */
    val highest: CollaboratorPermission?
        get() = when {
            admin -> CollaboratorPermission.Admin
            maintain -> CollaboratorPermission.Maintain
            push -> CollaboratorPermission.Push
            triage -> CollaboratorPermission.Triage
            pull -> CollaboratorPermission.Pull
            else -> null
        }
}

/** One entry from GET /repos/{owner}/{repo}/collaborators. */
@Serializable
data class RepositoryCollaborator(
    val login: String = "",
    val id: Long = 0,
    @SerialName("avatar_url") val avatarUrl: String = "",
    @SerialName("html_url") val htmlUrl: String = "",
    val type: String = "",
    @SerialName("role_name") val roleName: String? = null,
    val permissions: RepositoryPermissions? = null
) {
    /** Real permission from GitHub; role_name wins, permissions are the fallback. */
    val permission: CollaboratorPermission?
        get() = CollaboratorPermission.fromApiValue(roleName) ?: permissions?.highest
}

/** Invitee summary inside a repository invitation. */
@Serializable
data class CollaboratorInvitee(
    val login: String = "",
    val id: Long = 0,
    @SerialName("avatar_url") val avatarUrl: String = "",
    @SerialName("html_url") val htmlUrl: String = ""
)

/**
 * One entry from GET /repos/{owner}/{repo}/invitations, also returned with
 * HTTP 201 when adding a collaborator creates an invitation instead of
 * adding them immediately.
 */
@Serializable
data class RepositoryInvitation(
    val id: Long = 0,
    val invitee: CollaboratorInvitee? = null,
    /** GitHub reports read/write/admin/triage/maintain here. */
    val permissions: String? = null,
    val expired: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("html_url") val htmlUrl: String = ""
) {
    val permission: CollaboratorPermission?
        get() = CollaboratorPermission.fromApiValue(permissions)
}

/** Body for PUT /repos/{owner}/{repo}/collaborators/{username}. */
@Serializable
data class CollaboratorPermissionRequest(val permission: String)

/** What GitHub actually did when a collaborator was added or changed. */
enum class CollaboratorAddOutcome {
    /** HTTP 201: an invitation was created; the user must accept it. */
    InvitationSent,

    /** HTTP 204: added immediately, or an existing permission was updated. */
    AddedOrUpdated
}

/** Collaborators plus pending invitations, exactly as GitHub returned them. */
data class CollaboratorsSnapshot(
    val collaborators: List<RepositoryCollaborator> = emptyList(),
    val invitations: List<RepositoryInvitation> = emptyList(),
    /** Set when invitations could not be read (admin access needed). */
    val invitationsError: String? = null,
    /** True/false when GitHub reported the viewer's permission; null = unknown. */
    val viewerIsAdmin: Boolean? = null,
    /** "User" or "Organization" when GitHub reported it; null = unknown. */
    val ownerType: String? = null
)

object CollaboratorPolicy {
    private val usernamePattern = Regex("^[A-Za-z0-9](?:[A-Za-z0-9-]{0,37}[A-Za-z0-9])?$")

    /** GitHub usernames: 1-39 chars, letters/digits/single hyphens. */
    fun isValidUsername(username: String): Boolean =
        username.trim().let { usernamePattern.matches(it) && !it.contains("--") }

    /**
     * Permissions to offer. Personal-account repositories only accept
     * pull/push/admin, so triage and maintain are not offered there.
     * Unknown owner type offers all five and GitHub's answer is shown.
     */
    fun availablePermissions(ownerType: String?): List<CollaboratorPermission> =
        if (ownerType.equals("User", ignoreCase = true)) {
            listOf(
                CollaboratorPermission.Pull,
                CollaboratorPermission.Push,
                CollaboratorPermission.Admin
            )
        } else {
            CollaboratorPermission.entries
        }

    /** Honest, plain explanation for a failed collaborator request. */
    fun errorMessage(action: String, httpCode: Int): String = when (httpCode) {
        401 -> "Sign in again to $action (HTTP 401)."
        403 -> "GitHub refused to $action (HTTP 403). Managing collaborators needs " +
            "repository admin access, and an organization policy may also block it. " +
            "Nothing was changed."
        404 -> "GitHub could not $action (HTTP 404). The repository or user was not " +
            "found, or your account does not have admin access to this repository. " +
            "Nothing was changed."
        422 -> "GitHub could not $action (HTTP 422). Check the username. Triage and " +
            "Maintain are only available on organization-owned repositories; a " +
            "personal repository accepts Read, Write or Admin. Nothing was changed."
        429 -> "GitHub rate limit reached (HTTP 429). Wait a little, then try again."
        else -> "GitHub could not $action (HTTP $httpCode). Nothing was changed."
    }

    /** Listing needs push access; managing needs admin. Said plainly. */
    fun listErrorMessage(httpCode: Int): String = when (httpCode) {
        401 -> "Sign in to see collaborators. GitHub only lists them for signed-in " +
            "users with push (write) access to this repository (HTTP 401)."
        403, 404 -> "Collaborators are not available for your account on this " +
            "repository (HTTP $httpCode). GitHub only lists collaborators to users " +
            "with push (write) access, and only a repository admin can add, change " +
            "or remove them. No list is shown because GitHub did not provide one."
        429 -> "GitHub rate limit reached (HTTP 429). Wait a little, then try again."
        else -> "GitHub could not provide the collaborators list (HTTP $httpCode)."
    }
}
