package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.buildChangeUserStatusMutation
import com.sayanthrock.githubrock.data.repository.buildUpdatePinnedItemsMutation
import com.sayanthrock.githubrock.data.repository.escapeGraphQlString
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProfilePinsStatusMutationTest {
    @Test fun statusMutationCarriesEmojiMessageAndBusy() {
        val mutation = buildChangeUserStatusMutation(":wave:", "Building", true)
        assertTrue(mutation.contains("changeUserStatus"))
        assertTrue(mutation.contains("emoji: \":wave:\""))
        assertTrue(mutation.contains("message: \"Building\""))
        assertTrue(mutation.contains("limitedAvailability: true"))
    }

    @Test fun clearingStatusOmitsEmojiAndMessage() {
        val mutation = buildChangeUserStatusMutation(null, null, false)
        assertTrue(mutation.contains("limitedAvailability: false"))
        assertTrue(!mutation.contains("emoji:"))
        assertTrue(!mutation.contains("message:"))
    }

    @Test fun statusTextIsEscapedSoQuotesCannotBreakTheMutation() {
        assertEquals("say \\\"hi\\\"\\nnow", escapeGraphQlString("say \"hi\"\nnow"))
        val mutation = buildChangeUserStatusMutation(null, "a\"b", false)
        assertTrue(mutation.contains("message: \"a\\\"b\""))
    }

    @Test fun pinnedMutationKeepsTheChosenOrder() {
        val mutation = buildUpdatePinnedItemsMutation(listOf("R_2", "R_1", "R_3"))
        assertTrue(mutation.contains("updatePinnedItems"))
        assertTrue(mutation.contains("itemIds: [\"R_2\", \"R_1\", \"R_3\"]"))
    }

    @Test fun pinnedMutationCanClearAllPins() {
        val mutation = buildUpdatePinnedItemsMutation(emptyList())
        assertTrue(mutation.contains("itemIds: []"))
    }
}
