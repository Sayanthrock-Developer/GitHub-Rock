package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.PatchBodies
import com.sayanthrock.githubrock.data.repository.issueSearchQuery
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class PatchBodiesTest {
    @Test fun clearingMilestoneSendsExplicitNull() {
        val body = PatchBodies.issueMetadata(listOf("bug"), emptyList(), null)
        assertEquals(JsonNull, body["milestone"])
    }

    @Test fun clearingReleaseNameAndBodySendsExplicitNulls() {
        val body = PatchBodies.release("", "  ", draft = false, prerelease = true)
        assertEquals(JsonNull, body["name"])
        assertEquals(JsonNull, body["body"])
        assertEquals("true", body["prerelease"]?.jsonPrimitive?.content)
    }

    @Test fun issueSearchForcesIssueType() {
        assertEquals("crash type:issue", issueSearchQuery("crash"))
        assertEquals("crash type:issue", issueSearchQuery("crash type:pr"))
    }
}
