package com.sayanthrock.githubrock.core.util

import com.sayanthrock.githubrock.core.model.WorkflowJob
import java.time.Instant

data class WorkflowJobGraphNode(
    val job: WorkflowJob,
    val lane: Int,
    val startFraction: Float,
    val widthFraction: Float,
    val durationSeconds: Long?
)

object WorkflowJobGraph {
    fun nodes(jobs: List<WorkflowJob>, now: Instant = Instant.now()): List<WorkflowJobGraphNode> {
        if (jobs.isEmpty()) return emptyList()
        val timed = jobs.map { job ->
            val start = job.startedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
            val end = job.completedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
                ?: if (start != null && job.status != "completed") now else start
            Triple(job, start, end)
        }
        val starts = timed.mapNotNull { it.second }
        val ends = timed.mapNotNull { it.third }
        val graphStart = starts.minOrNull()
        val graphEnd = ends.maxOrNull()
        val span = if (graphStart != null && graphEnd != null) {
            (graphEnd.epochSecond - graphStart.epochSecond).coerceAtLeast(1L)
        } else 1L
        val sorted = timed.sortedWith(compareBy({ it.second ?: Instant.MAX }, { it.first.name.lowercase() }))
        val laneEnds = mutableListOf<Instant>()
        return sorted.map { (job, start, end) ->
            val lane = if (start == null) {
                laneEnds.size.also { laneEnds.add(Instant.MAX) }
            } else {
                val freeLane = laneEnds.indexOfFirst { !it.isAfter(start) }
                if (freeLane >= 0) {
                    laneEnds[freeLane] = end ?: start
                    freeLane
                } else {
                    laneEnds.add(end ?: start)
                    laneEnds.lastIndex
                }
            }
            val duration = if (start != null && end != null) {
                (end.epochSecond - start.epochSecond).coerceAtLeast(0L)
            } else null
            val startFraction = if (graphStart != null && start != null) {
                ((start.epochSecond - graphStart.epochSecond).toFloat() / span).coerceIn(0f, 1f)
            } else 0f
            val widthFraction = if (duration != null) {
                (duration.toFloat() / span).coerceIn(0.04f, 1f - startFraction)
            } else 0.04f
            WorkflowJobGraphNode(job, lane, startFraction, widthFraction, duration)
        }
    }
}
