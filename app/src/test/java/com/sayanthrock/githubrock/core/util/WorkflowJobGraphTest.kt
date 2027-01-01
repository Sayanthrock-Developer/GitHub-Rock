package com.sayanthrock.githubrock.core.util

import com.sayanthrock.githubrock.core.model.WorkflowJob
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowJobGraphTest {
    @Test
    fun overlappingJobsUseDifferentLanesAndSequentialJobsReuseLane() {
        val nodes = WorkflowJobGraph.nodes(
            listOf(
                WorkflowJob(1, "build", "completed", "success", startedAt = "2027-01-02T00:00:00Z", completedAt = "2027-01-02T00:10:00Z"),
                WorkflowJob(2, "test", "completed", "success", startedAt = "2027-01-02T00:05:00Z", completedAt = "2027-01-02T00:15:00Z"),
                WorkflowJob(3, "release", "completed", "success", startedAt = "2027-01-02T00:15:00Z", completedAt = "2027-01-02T00:20:00Z")
            ),
            Instant.parse("2027-01-02T00:20:00Z")
        )
        assertEquals(listOf(0, 1, 0), nodes.map { it.lane })
        assertEquals(600L, nodes.first().durationSeconds)
        assertTrue(nodes[1].startFraction > 0f)
        assertTrue(nodes.all { it.widthFraction > 0f })
    }

    @Test
    fun queuedJobWithoutTimesStillGetsNode() {
        val node = WorkflowJobGraph.nodes(
            listOf(WorkflowJob(9, "queued", "queued")),
            Instant.parse("2027-01-02T00:20:00Z")
        ).single()
        assertEquals(0, node.lane)
        assertEquals(null, node.durationSeconds)
    }
}
