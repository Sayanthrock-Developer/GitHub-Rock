package com.sayanthrock.githubrock.data.repository

import androidx.work.WorkInfo
import com.sayanthrock.githubrock.download.isRetryableHttpStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadStuckActiveTest {
    @Test
    fun liveWorkStatesCountAsActive() {
        assertTrue(hasLiveDownloadWork(listOf(WorkInfo.State.ENQUEUED)))
        assertTrue(hasLiveDownloadWork(listOf(WorkInfo.State.RUNNING)))
        assertTrue(hasLiveDownloadWork(listOf(WorkInfo.State.BLOCKED)))
        assertTrue(
            hasLiveDownloadWork(listOf(WorkInfo.State.FAILED, WorkInfo.State.RUNNING))
        )
    }

    @Test
    fun missingOrFinishedWorkIsStuckAndMustReschedule() {
        assertFalse(hasLiveDownloadWork(emptyList()))
        assertFalse(hasLiveDownloadWork(listOf(WorkInfo.State.SUCCEEDED)))
        assertFalse(hasLiveDownloadWork(listOf(WorkInfo.State.FAILED)))
        assertFalse(hasLiveDownloadWork(listOf(WorkInfo.State.CANCELLED)))
    }

    @Test
    fun onlyTransientHttpStatusesRetry() {
        assertTrue(isRetryableHttpStatus(408))
        assertTrue(isRetryableHttpStatus(429))
        assertTrue(isRetryableHttpStatus(500))
        assertTrue(isRetryableHttpStatus(503))
        assertFalse(isRetryableHttpStatus(403))
        assertFalse(isRetryableHttpStatus(404))
        assertFalse(isRetryableHttpStatus(410))
    }
}
