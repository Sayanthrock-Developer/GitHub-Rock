package com.sayanthrock.githubrock.core.util

import com.sayanthrock.githubrock.core.diagnostics.BugReportHelper
import com.sayanthrock.githubrock.core.diagnostics.FeedbackCategory
import com.sayanthrock.githubrock.core.diagnostics.FeedbackTopic
import java.io.File
import kotlin.io.path.createTempDirectory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppCacheAndBugReportTest {
    @Test
    fun `clearDirectoryContents removes nested cache files while keeping root directory`() {
        val dir = createTempDirectory("cache-test").toFile()
        try {
            val nested = File(dir, "images/sub").apply { mkdirs() }
            val file = File(nested, "thumb.bin").apply { writeBytes(ByteArray(2048)) }
            assertEquals(2048L, AppCacheManager.directorySize(dir))

            AppCacheManager.clearDirectoryContents(dir)
            assertTrue(dir.exists())
            assertFalse(file.exists())
            assertEquals(0L, AppCacheManager.directorySize(dir))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun `formatBytes renders human readable units`() {
        assertEquals("512 B", AppCacheManager.formatBytes(512L))
        assertEquals("2.0 KB", AppCacheManager.formatBytes(2048L))
        assertEquals("1.5 MB", AppCacheManager.formatBytes(1572864L))
    }

    @Test
    fun `bug report body includes details and device section when enabled`() {
        val withInfo = BugReportHelper.buildIssueBody("Download failed on Wi-Fi", includeDeviceInfo = true)
        assertTrue(withInfo.contains("Download failed on Wi-Fi"))
        assertTrue(withInfo.contains("App & Device Info"))

        val withoutInfo = BugReportHelper.buildIssueBody("Simple report", includeDeviceInfo = false)
        assertEquals("Simple report", withoutInfo)
    }

    @Test
    fun `formatIssueTitle prefixes category unless already tagged`() {
        assertEquals("[Bug]: Crash on launch", BugReportHelper.formatIssueTitle("  Crash on launch  ", FeedbackCategory.Bug))
        assertEquals("[Feature]: Dark OLED mode", BugReportHelper.formatIssueTitle("Dark OLED mode", FeedbackCategory.FeatureRequest))
        assertEquals("[Change request]: Move button", BugReportHelper.formatIssueTitle("Move button", FeedbackCategory.ChangeRequest))
        assertEquals("[Feedback]: General note", BugReportHelper.formatIssueTitle("General note", FeedbackCategory.Other))
        assertEquals("[Bug]: [UI]: Existing prefix", BugReportHelper.formatIssueTitle("[UI]: Existing prefix", FeedbackCategory.Bug))
        assertEquals("", BugReportHelper.formatIssueTitle("   ", FeedbackCategory.Bug))
    }

    @Test
    fun `feedback body includes category and topic metadata with or without device info`() {
        val withoutDevice = BugReportHelper.buildIssueBody(
            description = "Search lags when scrolling",
            includeDeviceInfo = false,
            category = FeedbackCategory.Bug,
            topic = FeedbackTopic.Performance
        )
        assertTrue(withoutDevice.contains("Search lags when scrolling"))
        assertTrue(withoutDevice.contains("**Feedback Details**"))
        assertTrue(withoutDevice.contains("- Category: Bug"))
        assertTrue(withoutDevice.contains("- Topic: Performance"))
        assertFalse(withoutDevice.contains("App & Device Info"))

        val withDevice = BugReportHelper.buildIssueBody(
            description = "Add Malayalam font option",
            includeDeviceInfo = true,
            category = FeedbackCategory.FeatureRequest,
            topic = FeedbackTopic.TranslationLanguage
        )
        assertTrue(withDevice.contains("- Category: Feature request"))
        assertTrue(withDevice.contains("- Topic: Translation / Language"))
        assertTrue(withDevice.contains("**App & Device Info**"))
    }

    @Test
    fun `issueBrowserUrl links directly to repository issue`() {
        assertEquals(
            "https://github.com/Sayanthrock-Developer/GitHub-Rock/issues/518",
            BugReportHelper.issueBrowserUrl(518)
        )
    }
}
