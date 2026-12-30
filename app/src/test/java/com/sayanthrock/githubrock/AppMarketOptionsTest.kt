package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.util.PublicDownloadExporter
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.local.UpdateHistoryEntity
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import com.sayanthrock.githubrock.ui.screens.InstalledDeviceApp
import com.sayanthrock.githubrock.ui.screens.InstalledAppFilter
import com.sayanthrock.githubrock.ui.screens.InstalledAppUpdateInfo
import com.sayanthrock.githubrock.ui.screens.filterInstalledApps
import com.sayanthrock.githubrock.ui.screens.formatUpdateVersionTransition
import com.sayanthrock.githubrock.ui.screens.groupUpdateHistoryByDate
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppMarketOptionsTest {
    private val baseTracked = TrackedAppEntity(
        id = 1L,
        sourceUrl = "https://github.com/owner/app",
        owner = "owner",
        repository = "app",
        packageName = "com.example.app",
        installedVersionName = "1.0.0",
        latestVersionName = "1.1.0",
        latestApkUrl = "https://github.com/owner/app/releases/download/v1.1.0/app.apk",
        enabled = true
    )

    @Test
    fun pendingAppUpdateRespectsPermanentAndVersionIgnore() {
        assertTrue(hasPendingAppUpdate(baseTracked))
        assertFalse(hasPendingAppUpdate(baseTracked.copy(permanentlyIgnored = true)))
        assertFalse(hasPendingAppUpdate(baseTracked.copy(ignoredVersion = "1.1.0")))
        assertTrue(hasPendingAppUpdate(baseTracked.copy(ignoredVersion = "1.0.5")))
        assertFalse(hasPendingAppUpdate(baseTracked.copy(enabled = false)))
        assertFalse(hasPendingAppUpdate(baseTracked.copy(latestApkUrl = null)))
        assertFalse(hasPendingAppUpdate(baseTracked.copy(latestVersionName = "1.0.0")))
    }

    @Test
    fun installedAppsFilterHandlesSystemToggleAndSearch() {
        val apps = listOf(
            InstalledDeviceApp("GitHub Rock", "com.sayanthrock.githubrock", "1.0", 1L, isSystemApp = false),
            InstalledDeviceApp("F-Droid", "org.fdroid.fdroid", "1.20", 20L, isSystemApp = false),
            InstalledDeviceApp("System Settings", "com.android.settings", "15", 35L, isSystemApp = true)
        )
        assertEquals(listOf("GitHub Rock", "F-Droid"), filterInstalledApps(apps, "", showSystem = false).map { it.label })
        assertEquals(3, filterInstalledApps(apps, "", showSystem = true).size)
        assertEquals(listOf("F-Droid"), filterInstalledApps(apps, "fdroid", showSystem = false).map { it.label })
        assertEquals(listOf("System Settings"), filterInstalledApps(apps, "settings", showSystem = true).map { it.label })
        assertEquals(emptyList<InstalledDeviceApp>(), filterInstalledApps(apps, "settings", showSystem = false))
    }

    @Test
    fun installedAppsUpdateFilterShowsOnlyRealPendingUpdates() {
        val apps = listOf(
            InstalledDeviceApp("GitHub Rock", "com.sayanthrock.githubrock", "1.0", 1L, isSystemApp = false),
            InstalledDeviceApp("F-Droid", "org.fdroid.fdroid", "1.20", 20L, isSystemApp = false),
            InstalledDeviceApp("Unlinked", "com.example.unlinked", "2.0", 2L, isSystemApp = false)
        )
        val updates = mapOf(
            "com.sayanthrock.githubrock" to InstalledAppUpdateInfo(
                repository = "Sayanthrock-Developer/GitHub-Rock",
                latestVersionName = "1.1",
                updateAvailable = true
            ),
            "org.fdroid.fdroid" to InstalledAppUpdateInfo(
                repository = "fdroid/fdroidclient",
                latestVersionName = "1.20",
                updateAvailable = false
            )
        )
        assertEquals(
            listOf("GitHub Rock"),
            filterInstalledApps(apps, "", showSystem = false, InstalledAppFilter.UPDATES, updates).map { it.label }
        )
        assertEquals(
            listOf("GitHub Rock", "F-Droid"),
            filterInstalledApps(apps, "", showSystem = false, InstalledAppFilter.LINKED, updates).map { it.label }
        )
    }

    @Test
    fun updateHistoryGroupsByDateAndFormatsTransitions() {
        val zone = ZoneId.of("Asia/Kolkata")
        val today = LocalDate.of(2026, 12, 12)
        val todayMs = today.atTime(10, 0).atZone(zone).toInstant().toEpochMilli()
        val yesterdayMs = today.minusDays(1).atTime(18, 30).atZone(zone).toInstant().toEpochMilli()
        val olderMs = today.minusDays(5).atTime(9, 15).atZone(zone).toInstant().toEpochMilli()

        val entries = listOf(
            UpdateHistoryEntity(id = 1, packageName = "a", appName = "Older", newVersionName = "1.0", installedAt = olderMs),
            UpdateHistoryEntity(id = 2, packageName = "b", appName = "Today", previousVersionName = "1.0", newVersionName = "1.1", installedAt = todayMs),
            UpdateHistoryEntity(id = 3, packageName = "c", appName = "Yesterday", newVersionName = "2.0", installedAt = yesterdayMs)
        )
        val groups = groupUpdateHistoryByDate(entries, today = today, zone = zone)
        assertEquals(listOf("Today", "Yesterday", "7 Dec 2026"), groups.map { it.label })
        assertEquals("1.0 → 1.1", formatUpdateVersionTransition("1.0", "1.1"))
        assertEquals("Installed 2.0", formatUpdateVersionTransition(null, "2.0"))
        assertEquals("Installed 2.0", formatUpdateVersionTransition("2.0", "2.0"))
    }

    @Test
    fun publicDownloadExporterNormalizesDisplayNamesAndMimeTypes() {
        assertEquals("app-v1.0_release.apk", PublicDownloadExporter.safePublicDisplayName(" app-v1.0/release.apk "))
        assertEquals("download.bin", PublicDownloadExporter.safePublicDisplayName("   "))
        assertEquals("application/vnd.android.package-archive", PublicDownloadExporter.mimeTypeForFileName("app.APK"))
        assertEquals("application/zip", PublicDownloadExporter.mimeTypeForFileName("archive.zip"))
        assertEquals("application/octet-stream", PublicDownloadExporter.mimeTypeForFileName("readme.md"))
    }
}
