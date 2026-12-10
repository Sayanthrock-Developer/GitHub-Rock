package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.core.model.WorkflowArtifact
import com.sayanthrock.githubrock.core.model.WorkflowRun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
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

        assertEquals("2.00 MB · Expires 20 Dec 2026, 05:30 AM IST", artifactDetailLine(artifact))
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

    @Test
    fun formatBuildTimeIstConvertsUtcToIndianTime() {
        assertEquals("09 Dec 2026, 08:02 AM IST", formatBuildTimeIst("2026-12-09T02:32:00Z"))
        assertEquals("", formatBuildTimeIst(null))
        assertEquals("", formatBuildTimeIst(""))
    }

    @Test
    fun buildRunTimeLineShowsStartAndEndInIndianTime() {
        val run = WorkflowRun(
            id = 1,
            status = "completed",
            conclusion = "success",
            createdAt = "2026-12-09T02:30:00Z",
            runStartedAt = "2026-12-09T02:32:00Z",
            updatedAt = "2026-12-09T02:40:00Z"
        )

        assertEquals(
            "Started 09 Dec 2026, 08:02 AM IST · Ended 09 Dec 2026, 08:10 AM IST",
            buildRunTimeLine(run)
        )
    }

    @Test
    fun canRerunFailedJobsOnlyForCompletedFailures() {
        assertTrue(canRerunFailedJobs(WorkflowRun(id = 1, status = "completed", conclusion = "failure", createdAt = "2026-12-09T02:30:00Z")))
        assertTrue(canRerunFailedJobs(WorkflowRun(id = 2, status = "completed", conclusion = "timed_out", createdAt = "2026-12-09T02:30:00Z")))
        assertFalse(canRerunFailedJobs(WorkflowRun(id = 3, status = "completed", conclusion = "success", createdAt = "2026-12-09T02:30:00Z")))
        assertFalse(canRerunFailedJobs(WorkflowRun(id = 4, status = "completed", conclusion = "cancelled", createdAt = "2026-12-09T02:30:00Z")))
        assertFalse(canRerunFailedJobs(WorkflowRun(id = 5, status = "in_progress", conclusion = null, createdAt = "2026-12-09T02:30:00Z")))
    }
}
