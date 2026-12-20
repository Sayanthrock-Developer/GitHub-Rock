package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.QueueDownloadControl
import com.sayanthrock.githubrock.core.network.isGitHubHost
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.ui.screens.primaryActionLabel
import com.sayanthrock.githubrock.ui.screens.queueDownloadControls
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadControlsTest {
    @Test
    fun activeDownloadsCanPauseOrCancel() {
        listOf("queued", "downloading", "retrying").forEach { status ->
            assertEquals(
                setOf(QueueDownloadControl.Pause, QueueDownloadControl.Cancel),
                queueDownloadControls(status)
            )
        }
    }

    @Test
    fun pausedDownloadsCanResumeOrCancel() {
        assertEquals(
            setOf(QueueDownloadControl.Resume, QueueDownloadControl.Cancel),
            queueDownloadControls("paused")
        )
    }

    @Test
    fun stoppedDownloadsCanRestartWithoutDuplicatingHistory() {
        listOf("failed", "cancelled").forEach { status ->
            assertEquals(
                setOf(QueueDownloadControl.Retry),
                queueDownloadControls(status)
            )
        }
    }

    @Test
    fun installableApkPrimaryActionIsInstall() {
        val item = DownloadEntity(fileName = "app.apk", sourceUrl = "https://example.com/app.apk", status = "installable")
        assertEquals("Install", primaryActionLabel(item))
    }

    @Test
    fun completedApkWithUnknownInstallStatePrimaryActionIsInstall() {
        val item = DownloadEntity(fileName = "app.apk", sourceUrl = "https://example.com/app.apk", status = "completed")
        assertEquals("Install", primaryActionLabel(item))
    }

    @Test
    fun gitHubTokenHostScopeExcludesForgesAndMirrors() {
        assertTrue(isGitHubHost("api.github.com"))
        assertTrue(isGitHubHost("github.com"))
        assertFalse(isGitHubHost("codeberg.org"))
        assertFalse(isGitHubHost("example.com"))
        assertFalse(isGitHubHost("notgithub.com"))
    }

    @Test
    fun completedAndUnknownStatesHaveNoQueueControls() {
        assertTrue(queueDownloadControls("completed").isEmpty())
        assertTrue(queueDownloadControls("unknown").isEmpty())
    }
}
