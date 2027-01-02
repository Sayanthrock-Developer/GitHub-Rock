package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.ActionsCachesResponse
import com.sayanthrock.githubrock.core.model.WorkflowArtifactsResponse
import com.sayanthrock.githubrock.core.model.formatActionsCacheSize
import com.sayanthrock.githubrock.core.model.WorkflowJobsResponse
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkflowResponseModelTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun jobsEnvelopeAcceptsNumericTotalCount() {
        val response = json.decodeFromString<WorkflowJobsResponse>(
            """{"total_count":1,"jobs":[{"id":42,"name":"verify","status":"completed","conclusion":"success","steps":[]}] }""".trim()
        )

        assertEquals(1, response.totalCount)
        assertEquals("verify", response.jobs.single().name)
    }

    @Test
    fun artifactsEnvelopeAcceptsNumericTotalCountAndDigest() {
        val response = json.decodeFromString<WorkflowArtifactsResponse>(
            """{"total_count":1,"artifacts":[{"id":7,"name":"debug-apk","archive_download_url":"https://api.github.com/artifacts/7","expired":false,"size_in_bytes":2048,"digest":"sha256:abc123"}]}"""
        )

        assertEquals(1, response.totalCount)
        assertEquals("debug-apk", response.artifacts.single().name)
        assertEquals(2048, response.artifacts.single().sizeBytes)
        assertEquals("sha256:abc123", response.artifacts.single().digest)
    }

    @Test
    fun actionsCachesEnvelopeAndSizeFormat() {
        val response = json.decodeFromString<ActionsCachesResponse>(
            """{"total_count":1,"actions_caches":[{"id":9,"key":"gradle-linux","ref":"refs/heads/main","version":"abc","size_in_bytes":1536,"created_at":"2027-01-02T00:00:00Z","last_accessed_at":"2027-01-02T01:00:00Z"}]}"""
        )

        assertEquals(1, response.totalCount)
        assertEquals("gradle-linux", response.caches.single().key)
        assertEquals(1536, response.caches.single().sizeBytes)
        assertEquals("512 B", formatActionsCacheSize(512))
        assertEquals("1.5 KB", formatActionsCacheSize(1536))
        assertEquals("2 MB", formatActionsCacheSize(2 * 1024 * 1024))
    }
}
