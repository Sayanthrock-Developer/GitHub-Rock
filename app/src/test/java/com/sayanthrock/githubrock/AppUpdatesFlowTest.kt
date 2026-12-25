package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.ui.screens.TrackedAppsViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdatesFlowTest {
    private val app = TrackedAppEntity(
        id = 1, sourceUrl = "https://github.com/o/r", owner = "o", repository = "r",
        packageName = "com.o.r", installedVersionName = "1.0",
        latestVersionName = "v2.0", latestApkUrl = "https://example.com/r.apk",
        latestAssetId = 42
    )

    @Test fun sameDownloadRowMatchesByAsset() {
        val row = DownloadEntity(fileName = "r.apk", sourceUrl = "https://x/r.apk",
            status = "downloading", assetId = 42, downloadedBytes = 50, totalBytes = 100)
        assertTrue(TrackedAppsViewModel.matchesApp(row, app))
    }

    @Test fun otherReleaseDoesNotMatch() {
        val row = DownloadEntity(fileName = "r.apk", sourceUrl = "https://x/old.apk",
            status = "downloading", repositoryFullName = "o/r", releaseName = "v1.5")
        assertFalse(TrackedAppsViewModel.matchesApp(row, app.copy(latestAssetId = null)))
    }
}
