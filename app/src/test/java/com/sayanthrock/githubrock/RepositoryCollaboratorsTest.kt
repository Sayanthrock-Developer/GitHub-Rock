package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.CollaboratorPermission
import com.sayanthrock.githubrock.core.model.CollaboratorPermissionRequest
import com.sayanthrock.githubrock.core.model.CollaboratorPolicy
import com.sayanthrock.githubrock.core.model.RepositoryCollaborator
import com.sayanthrock.githubrock.core.model.RepositoryInvitation
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Repository collaborators: real GitHub fields, permissions, honest errors. */
class RepositoryCollaboratorsTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun decodesCollaboratorWithRoleName() {
        val value = json.decodeFromString<RepositoryCollaborator>(
            """{"login":"octocat","id":1,"avatar_url":"https://example.com/a.png",""" +
                """"html_url":"https://github.com/octocat","type":"User","role_name":"maintain",""" +
                """"permissions":{"admin":false,"maintain":true,"push":true,"triage":true,"pull":true}}"""
        )
        assertEquals("octocat", value.login)
        assertEquals(CollaboratorPermission.Maintain, value.permission)
    }

    @Test
    fun permissionFallsBackToPermissionsHash() {
        val value = json.decodeFromString<RepositoryCollaborator>(
            """{"login":"hubot","permissions":{"admin":false,"maintain":false,""" +
                """"push":true,"triage":true,"pull":true}}"""
        )
        assertEquals(CollaboratorPermission.Push, value.permission)
    }

    @Test
    fun unknownPermissionIsNotInvented() {
        val value = json.decodeFromString<RepositoryCollaborator>(
            """{"login":"hubot","role_name":"custom-role"}"""
        )
        assertNull(value.permission)
    }

    @Test
    fun decodesPendingInvitation() {
        val value = json.decodeFromString<RepositoryInvitation>(
            """{"id":42,"invitee":{"login":"octocat","id":1},"permissions":"write",""" +
                """"expired":false,"created_at":"2026-12-30T00:00:00Z"}"""
        )
        assertEquals(42L, value.id)
        assertEquals("octocat", value.invitee?.login)
        assertEquals(CollaboratorPermission.Push, value.permission)
        assertFalse(value.expired)
    }

    @Test
    fun permissionRequestUsesDocumentedField() {
        val encoded = json.encodeToString(
            CollaboratorPermissionRequest.serializer(),
            CollaboratorPermissionRequest(CollaboratorPermission.Triage.apiValue)
        )
        assertEquals("""{"permission":"triage"}""", encoded)
    }

    @Test
    fun personalRepositoryOffersOnlyReadWriteAdmin() {
        assertEquals(
            listOf(
                CollaboratorPermission.Pull,
                CollaboratorPermission.Push,
                CollaboratorPermission.Admin
            ),
            CollaboratorPolicy.availablePermissions("User")
        )
        assertEquals(
            CollaboratorPermission.entries,
            CollaboratorPolicy.availablePermissions("Organization")
        )
        assertEquals(
            CollaboratorPermission.entries,
            CollaboratorPolicy.availablePermissions(null)
        )
    }

    @Test
    fun usernameValidation() {
        assertTrue(CollaboratorPolicy.isValidUsername("octocat"))
        assertTrue(CollaboratorPolicy.isValidUsername("SayanthRock"))
        assertTrue(CollaboratorPolicy.isValidUsername("a-b"))
        assertFalse(CollaboratorPolicy.isValidUsername(""))
        assertFalse(CollaboratorPolicy.isValidUsername("-octocat"))
        assertFalse(CollaboratorPolicy.isValidUsername("octocat-"))
        assertFalse(CollaboratorPolicy.isValidUsername("octo--cat"))
        assertFalse(CollaboratorPolicy.isValidUsername("octo cat"))
        assertFalse(CollaboratorPolicy.isValidUsername("a".repeat(40)))
    }

    @Test
    fun refusalExplainsAdminAccessAndChangesNothing() {
        val message = CollaboratorPolicy.errorMessage("remove @octocat as a collaborator", 403)
        assertTrue(message.contains("admin"))
        assertTrue(message.contains("Nothing was changed"))
        val validation = CollaboratorPolicy.errorMessage("add @octocat as a collaborator", 422)
        assertTrue(validation.contains("organization"))
    }
}
