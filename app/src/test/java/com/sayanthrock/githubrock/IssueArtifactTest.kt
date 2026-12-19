package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.IssueArtifact
import com.sayanthrock.githubrock.core.model.IssueArtifactLinks
import com.sayanthrock.githubrock.core.model.IssueArtifactRequest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IssueArtifactTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun decodesDocumentedArtifactShape() {
        val artifact = json.decodeFromString<IssueArtifact>(
            """{"id":42,"number":1,"type":"plan","name":"Launch plan",
               "body":"## Steps","description":"Plan",
               "creator":{"login":"octocat","id":1},
               "updated_by_actor":{"login":"monalisa","id":2},
               "created_at":"2026-09-21T15:00:00Z","updated_at":"2026-09-21T16:00:00Z"}"""
        )
        assertEquals(1, artifact.number)
        assertEquals("Plan", artifact.typeLabel)
        assertEquals("octocat", artifact.creator?.login)
    }

    @Test fun typeLabelsCoverAllDocumentedTypes() {
        assertEquals("Markdown", IssueArtifactLinks.typeLabel("generic"))
        assertEquals("Plan", IssueArtifactLinks.typeLabel("plan"))
        assertEquals("Link", IssueArtifactLinks.typeLabel("link"))
        assertEquals("HTML", IssueArtifactLinks.typeLabel("embedded_html"))
        assertEquals(listOf("generic", "plan", "link", "embedded_html"), IssueArtifactLinks.types)
    }

    @Test fun buildsExactArtifactUrl() {
        assertEquals(
            "https://github.com/octocat/Hello-World/issues/1347/artifacts/1",
            IssueArtifactLinks.artifactUrl("octocat", "Hello-World", 1347, 1)
        )
    }

    @Test fun createRequestEncodesDocumentedFields() {
        val encoded = Json { encodeDefaults = true }.encodeToString(
            IssueArtifactRequest.serializer(),
            IssueArtifactRequest("generic", "Research", "## Findings")
        )
        assertTrue(encoded.contains("\"type\":\"generic\""))
        assertTrue(encoded.contains("\"name\":\"Research\""))
        assertTrue(encoded.contains("\"body\":\"## Findings\""))
    }
}
