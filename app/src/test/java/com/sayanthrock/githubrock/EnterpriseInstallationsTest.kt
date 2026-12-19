package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.enterpriseErrorMessage
import com.sayanthrock.githubrock.ui.screens.isMetadataOnlyInstallation
import com.sayanthrock.githubrock.ui.screens.isValidEnterpriseSlug
import com.sayanthrock.githubrock.ui.screens.parseInstallation
import com.sayanthrock.githubrock.ui.screens.parseInstallationRepositories
import com.sayanthrock.githubrock.ui.screens.parseUserInstallations
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EnterpriseInstallationsTest {

    @Test
    fun parsesUserInstallations() {
        val body = Json.parseToJsonElement(
            """
            {"total_count":1,"installations":[
              {"id":42,"app_slug":"sayanth-rock-mobile","target_type":"Organization",
               "repository_selection":"selected",
               "html_url":"https://github.com/organizations/example/settings/installations/42",
               "suspended_at":null,
               "account":{"login":"example-org","type":"Organization"},
               "permissions":{"contents":"read","metadata":"read"}}
            ]}
            """.trimIndent()
        ).jsonObject

        val installations = parseUserInstallations(body)
        assertEquals(1, installations.size)
        val installation = installations.single()
        assertEquals(42L, installation.id)
        assertEquals("sayanth-rock-mobile", installation.appSlug)
        assertEquals("example-org", installation.accountLogin)
        assertEquals("Organization", installation.targetType)
        assertEquals("selected", installation.repositorySelection)
        assertFalse(installation.suspended)
        assertEquals(listOf("contents: read", "metadata: read"), installation.permissions)
    }

    @Test
    fun parsesEnterpriseWrappedInstallationAndSuspension() {
        val item = Json.parseToJsonElement(
            """
            {"value":{"id":7,"app_slug":"orbit","repository_selection":"all",
             "suspended_at":"2026-12-01T00:00:00Z","permissions":{"checks":"write"}}}
            """.trimIndent()
        ).jsonObject

        val installation = parseInstallation(item)
        assertEquals(7L, installation?.id)
        assertEquals("orbit", installation?.appSlug)
        assertTrue(installation?.suspended == true)
    }

    @Test
    fun parsesInstallationRepositoriesWithTotal() {
        val body = Json.parseToJsonElement(
            """
            {"total_count":2,"repositories":[
              {"full_name":"example-org/public-repo","private":false},
              {"full_name":"example-org/secret-repo","private":true,"visibility":"private"}
            ]}
            """.trimIndent()
        ).jsonObject

        val (total, names) = parseInstallationRepositories(body)
        assertEquals(2, total)
        assertEquals(
            listOf("example-org/public-repo · public", "example-org/secret-repo · private"),
            names
        )
    }

    @Test
    fun validatesEnterpriseSlugs() {
        assertTrue(isValidEnterpriseSlug("my-enterprise"))
        assertTrue(isValidEnterpriseSlug("acme1"))
        assertFalse(isValidEnterpriseSlug(""))
        assertFalse(isValidEnterpriseSlug("-acme"))
        assertFalse(isValidEnterpriseSlug("acme corp"))
        assertFalse(isValidEnterpriseSlug("acme/corp"))
    }

    @Test
    fun errorMessagesAreHonest() {
        assertTrue(enterpriseErrorMessage(401).contains("Sign in"))
        assertTrue(enterpriseErrorMessage(403, enterprise = true).contains("Enterprise organization installations"))
        assertTrue(enterpriseErrorMessage(404, enterprise = true).contains("not installed on that enterprise"))
        assertTrue(enterpriseErrorMessage(429).contains("rate limit"))
    }

    @Test
    fun metadataOnlyInstallationIsDetected() {
        assertTrue(isMetadataOnlyInstallation(listOf("metadata: read")))
        assertFalse(isMetadataOnlyInstallation(emptyList()))
        assertFalse(isMetadataOnlyInstallation(listOf("metadata: read", "contents: read")))
    }
}
