package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.QueueDownloadControl
import com.sayanthrock.githubrock.core.network.isGitHubHost
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.ui.screens.primaryActionLabel
import com.sayanthrock.githubrock.ui.screens.queueDownloadControls
import com.sayanthrock.githubrock.ui.screens.downloadProgressText
import com.sayanthrock.githubrock.ui.screens.downloadStageLabel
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

    @Test
    fun progressTextShowsPercentDownloadedRemainingSpeedAndEta() {
        val item = DownloadEntity(
            fileName = "app.apk", sourceUrl = "https://example.com/app.apk", status = "downloading",
            downloadedBytes = 5L * 1024 * 1024, totalBytes = 10L * 1024 * 1024,
            speedBytesPerSecond = 1024L * 1024, etaSeconds = 5L
        )
        assertEquals("Downloading \u00b7 50% \u00b7 5.0 MB of 10.0 MB \u00b7 5.0 MB left \u00b7 1.0 MB/s \u00b7 5 sec left", downloadProgressText(item))
    }

    @Test
    fun progressTextWithoutTotalShowsDownloadedOnly() {
        val item = DownloadEntity(
            fileName = "app.apk", sourceUrl = "https://example.com/app.apk", status = "downloading",
            downloadedBytes = 2L * 1024 * 1024
        )
        assertEquals("Downloading \u00b7 2.0 MB downloaded", downloadProgressText(item))
    }

    @Test
    fun queuedDownloadShowsWaitingStage() {
        assertEquals("Waiting to download", downloadStageLabel("queued"))
        assertEquals("Paused", downloadStageLabel("paused"))
        assertEquals("Verifying", downloadStageLabel("verifying"))
        val item = DownloadEntity(
            fileName = "app.apk", sourceUrl = "https://example.com/app.apk", status = "queued"
        )
        assertEquals("Waiting to download \u00b7 0 B downloaded", downloadProgressText(item))
    }
}
