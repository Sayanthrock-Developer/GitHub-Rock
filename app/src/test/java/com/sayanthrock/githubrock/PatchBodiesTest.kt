package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.PatchBodies
import com.sayanthrock.githubrock.data.repository.encodePathSegment
import com.sayanthrock.githubrock.data.repository.issueSearchQuery
import com.sayanthrock.githubrock.data.repository.milestoneDueOnIso
import com.sayanthrock.githubrock.data.repository.normalizeLabelColor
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

    @Test fun labelBodyClearsDescriptionWithExplicitNull() {
        val body = PatchBodies.label("bug", "d73a4a", "")
        assertEquals("bug", body["name"]?.jsonPrimitive?.content)
        assertEquals(JsonNull, body["description"])
    }

    @Test fun milestoneBodyClearsDueDateWithExplicitNull() {
        val body = PatchBodies.milestone("v1", "open", "", null)
        assertEquals(JsonNull, body["description"])
        assertEquals(JsonNull, body["due_on"])
    }

    @Test fun labelColorAndMilestoneDateAreValidated() {
        assertEquals("d73a4a", normalizeLabelColor("#D73A4A"))
        assertEquals("2027-01-31T23:59:59Z", milestoneDueOnIso("2027-01-31"))
        assertEquals(null, milestoneDueOnIso(""))
        assertEquals("help%20wanted", encodePathSegment("help wanted"))
    }

    @Test fun issueSearchForcesIssueType() {
        assertEquals("crash type:issue", issueSearchQuery("crash"))
        assertEquals("crash type:issue", issueSearchQuery("crash type:pr"))
    }
}
