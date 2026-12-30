package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.GitHubProfileDetailsParser
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubProfileDetailsParserTest {
    @Test fun graphQlProfileDetailsExposeContributionOrganizationsPronounsAndOrcid() {
        val data = Json.parseToJsonElement(
            """
            {"user":{
              "pronouns":"he/him",
              "isGitHubStar":true,
              "isDeveloperProgramMember":true,
              "isCampusExpert":false,
              "isBountyHunter":false,
              "isEmployee":false,
              "isHireable":true,
              "contributionsCollection":{"contributionCalendar":{"totalContributions":321,"weeks":[{"contributionDays":[{"date":"2026-07-18","contributionCount":4,"contributionLevel":"SECOND_QUARTILE"}]}]}},
              "organizations":{"totalCount":1,"nodes":[{"login":"open-source","name":"Open Source","avatarUrl":"https://example/avatar","url":"https://github.com/open-source"}]},
              "socialAccounts":{"nodes":[{"displayName":"0000-0002-1825-0097","provider":"GENERIC","url":"https://orcid.org/0000-0002-1825-0097"}]},
              "status":{"emoji":":wave:","message":"Building GitHub Rock","indicatesLimitedAvailability":true,"expiresAt":null},
              "viewerCanChangePinnedItems":true,
              "pinnedItemsRemaining":4,
              "pinnedItems":{"nodes":[
                {"id":"R_1","name":"GitHub-Rock","nameWithOwner":"Sayanthrock-Developer/GitHub-Rock","description":"Android GitHub client","url":"https://github.com/Sayanthrock-Developer/GitHub-Rock","isPrivate":false,"stargazerCount":42,"primaryLanguage":{"name":"Kotlin"}},
                {"id":"R_2","name":"rockchat","nameWithOwner":"SayanthRock/rockchat","description":null,"url":"https://github.com/SayanthRock/rockchat","isPrivate":true,"stargazerCount":7,"primaryLanguage":null}
              ]}
            }}
            """.trimIndent()
        ).jsonObject

        val details = requireNotNull(GitHubProfileDetailsParser.parse(data))

        assertEquals("he/him", details.pronouns)
        assertEquals(321, details.contributionsLastYear)
        assertEquals(4, details.contributionDays.single().count)
        assertEquals("open-source", details.organizations.single().login)
        assertEquals("0000-0002-1825-0097", details.orcid?.displayName)
        assertTrue("GitHub Star" in details.highlights)
        assertTrue("Available for hire" in details.highlights)
        assertEquals(":wave:", details.status?.emoji)
        assertEquals("Building GitHub Rock", details.status?.message)
        assertTrue(details.status?.limitedAvailability == true)
        assertTrue(details.viewerCanChangePinnedItems)
        assertEquals(4, details.pinnedItemsRemaining)
        assertEquals(
            listOf("Sayanthrock-Developer/GitHub-Rock", "SayanthRock/rockchat"),
            details.pinnedRepositories.map { it.nameWithOwner }
        )
        assertEquals(42, details.pinnedRepositories.first().stars)
        assertEquals("Kotlin", details.pinnedRepositories.first().language)
        assertTrue(details.pinnedRepositories.last().isPrivate)
    }
}
