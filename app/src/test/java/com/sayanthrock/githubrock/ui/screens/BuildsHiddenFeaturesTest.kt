package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.model.WorkflowArtifact
import org.junit.Assert.assertEquals
import org.junit.Test

class BuildsHiddenFeaturesTest {
    @Test
    fun artifactDetailLineShowsSizeAndExpiry() {
        val artifact = WorkflowArtifact(
            id = 1,
            name = "app-debug",
            archiveDownloadUrl = "https://example.invalid/artifact.zip",
            expired = false,
            sizeBytes = 2_097_152,
            expiredAt = "2026-12-20T00:00:00Z"
        )

        assertEquals("2.00 MB · Expires 2026-12-20T00:00:00Z", artifactDetailLine(artifact))
    }

    @Test
    fun artifactDetailLineShowsExpiredState() {
        val artifact = WorkflowArtifact(
            id = 2,
            name = "app-release",
            archiveDownloadUrl = "https://example.invalid/artifact.zip",
            expired = true,
            sizeBytes = 512,
            expiredAt = "2026-12-01T00:00:00Z"
        )

        assertEquals("512 bytes · Expired", artifactDetailLine(artifact))
    }
}
