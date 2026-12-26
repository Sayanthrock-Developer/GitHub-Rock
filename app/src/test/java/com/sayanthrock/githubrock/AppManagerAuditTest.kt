package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.InstalledAppFilter
import com.sayanthrock.githubrock.ui.screens.InstalledAppSort
import com.sayanthrock.githubrock.ui.screens.InstalledAppsUiState
import com.sayanthrock.githubrock.ui.screens.InstalledDeviceApp
import com.sayanthrock.githubrock.ui.screens.exportInstalledAppsCsv
import com.sayanthrock.githubrock.ui.screens.exportInstalledAppsJson
import com.sayanthrock.githubrock.ui.screens.exportInstalledAppsMarkdown
import com.sayanthrock.githubrock.ui.screens.filterInstalledApps
import com.sayanthrock.githubrock.ui.screens.sortInstalledApps
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppManagerAuditTest {
    private val apps = listOf(
        InstalledDeviceApp("Beta", "com.example.beta", "2.0", 2L, false, targetSdk = 35, splitCount = 3, apkSizeBytes = 300, lastUpdateTime = 200),
        InstalledDeviceApp("Alpha", "com.example.alpha", "1.0", 1L, false, targetSdk = 36, debuggable = true, apkSizeBytes = 100, lastUpdateTime = 300),
        InstalledDeviceApp("Settings", "com.android.settings", "15", 35L, true, targetSdk = 36, apkSizeBytes = 200, lastUpdateTime = 100)
    )

    @Test fun filtersDebuggableSplitsAndSystem() {
        assertEquals(listOf("Alpha"), filterInstalledApps(apps, "", true, InstalledAppFilter.DEBUGGABLE).map { it.label })
        assertEquals(listOf("Beta"), filterInstalledApps(apps, "", true, InstalledAppFilter.SPLITS).map { it.label })
        assertEquals(listOf("Settings"), filterInstalledApps(apps, "", false, InstalledAppFilter.SYSTEM).map { it.label })
        assertEquals(2, filterInstalledApps(apps, "", true, InstalledAppFilter.USER).size)
    }

    @Test fun sortsByNameUpdatedSdkAndSize() {
        assertEquals(listOf("Alpha", "Beta", "Settings"), sortInstalledApps(apps, InstalledAppSort.NAME).map { it.label })
        assertEquals(listOf("Alpha", "Beta", "Settings"), sortInstalledApps(apps, InstalledAppSort.LAST_UPDATED).map { it.label })
        assertEquals("Beta", sortInstalledApps(apps, InstalledAppSort.APK_SIZE).first().label)
        assertEquals(36, sortInstalledApps(apps, InstalledAppSort.TARGET_SDK).first().targetSdk)
    }

    @Test fun exportsMarkdownCsvAndJson() {
        assertTrue(exportInstalledAppsMarkdown(apps).contains("| Beta | com.example.beta |"))
        assertTrue(exportInstalledAppsCsv(apps).contains("\"com.example.alpha\""))
        assertTrue(exportInstalledAppsJson(apps).contains("\"package\": \"com.android.settings\""))
    }

    @Test fun uiStateStoresPrecomputedVisibleAppsAndTrimsSearch() {
        val filtered = filterInstalledApps(apps, "  BETA  ", showSystem = false)
        val sorted = sortInstalledApps(filtered, InstalledAppSort.NAME)
        val state = InstalledAppsUiState(
            loading = false,
            query = "  BETA  ",
            allApps = apps,
            visibleApps = sorted
        )
        assertEquals(listOf("Beta"), state.visibleApps.map { it.label })
        assertEquals("com.example.beta", state.visibleApps.single().packageName)
    }
}
