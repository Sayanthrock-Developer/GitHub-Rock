package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.GitHubOrganizationAccount
import com.sayanthrock.githubrock.data.repository.mergeOrganizations
import com.sayanthrock.githubrock.data.repository.parseInstallationOrganizations
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Test

class OrganizationVisibilityTest {

    @Test
    fun installedOrganizationIsParsedAndPersonalAccountSkipped() {
        val body = Json.parseToJsonElement(
            """
            {"total_count":2,"installations":[
              {"id":1,"account":{"login":"Sayanthrock-Developer","id":42,"type":"Organization","avatar_url":"https://example.com/a.png","html_url":"https://github.com/Sayanthrock-Developer"}},
              {"id":2,"account":{"login":"someuser","id":7,"type":"User"}}
            ]}
            """.trimIndent()
        ).jsonObject
        val orgs = parseInstallationOrganizations(body)
        assertEquals(listOf("Sayanthrock-Developer"), orgs.map { it.login })
        assertEquals(42L, orgs.single().id)
    }

    @Test
    fun mergeUnionsAndDeduplicatesCaseInsensitively() {
        val membership = GitHubOrganizationAccount("Acme", 1, description = "member")
        val installedDuplicate = GitHubOrganizationAccount("acme", 1)
        val installedOnly = GitHubOrganizationAccount("Sayanthrock-Developer", 42)
        val merged = mergeOrganizations(
            listOf(membership),
            listOf(installedDuplicate, installedOnly)
        )
        assertEquals(listOf("Acme", "Sayanthrock-Developer"), merged.map { it.login })
        assertEquals("member", merged.first().description)
    }
}
