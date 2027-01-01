package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.buildCreateStarListMutation
import com.sayanthrock.githubrock.data.repository.buildDeleteStarListMutation
import com.sayanthrock.githubrock.data.repository.buildUpdateUserListsForItemMutation
import com.sayanthrock.githubrock.data.repository.friendlyStarListError
import com.sayanthrock.githubrock.data.repository.parseStarLists
import com.sayanthrock.githubrock.data.repository.requireListId
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StarListsRepositoryTest {

    @Test
    fun parsesListsAndRepositoriesFromGraphQl() {
        val connection = Json.parseToJsonElement(
            """
            {
              "totalCount": 1,
              "nodes": [{
                "id": "UL_1",
                "name": "Android",
                "description": "Apps",
                "isPrivate": true,
                "items": {
                  "totalCount": 2,
                  "nodes": [
                    {
                      "id": "R_1",
                      "databaseId": 42,
                      "name": "GitHub-Rock",
                      "nameWithOwner": "Sayanthrock-Developer/GitHub-Rock",
                      "description": "Client",
                      "url": "https://github.com/Sayanthrock-Developer/GitHub-Rock",
                      "isPrivate": false,
                      "stargazerCount": 7,
                      "forkCount": 1,
                      "primaryLanguage": {"name": "Kotlin"},
                      "owner": {"login": "Sayanthrock-Developer"}
                    },
                    null
                  ]
                }
              }]
            }
            """.trimIndent()
        ) as JsonObject

        val lists = parseStarLists(connection)

        assertEquals(1, lists.size)
        assertEquals("Android", lists.single().name)
        assertTrue(lists.single().isPrivate)
        assertEquals(2, lists.single().totalCount)
        val repository = lists.single().repositories.single()
        assertEquals("R_1", repository.nodeId)
        assertEquals(42L, repository.id)
        assertEquals("Kotlin", repository.language)
        assertEquals(7, repository.stars)
    }

    @Test
    fun mutationsUseOfficialGraphQlFieldsAndEscapeNames() {
        val create = buildCreateStarListMutation("My \"list\"", "Line\nbreak", true)
        assertTrue(create.contains("createUserList"))
        assertTrue(create.contains("My \\\"list\\\""))
        assertTrue(create.contains("isPrivate: true"))

        assertTrue(buildDeleteStarListMutation("UL_1").contains("deleteUserList"))
        val update = buildUpdateUserListsForItemMutation("R_1", listOf("UL_1", "UL_2"))
        assertTrue(update.contains("updateUserListsForItem"))
        assertTrue(update.contains("listIds: [\"UL_1\", \"UL_2\"]"))
        assertTrue(
            buildUpdateUserListsForItemMutation("R_1", emptyList())
                .contains("listIds: []")
        )
    }

    @Test
    fun invalidIdsAndPermissionErrorsAreHonest() {
        assertEquals("UL_1", requireListId(" UL_1 "))
        val failure = runCatching { requireListId("bad id!") }.exceptionOrNull()
        assertTrue(failure is IllegalStateException)

        val message = friendlyStarListError(
            "Resource not accessible by integration",
            "create this star list"
        )
        assertTrue(message.contains("refused permission"))
        assertTrue(message.contains("browser sign-in"))
    }
}
