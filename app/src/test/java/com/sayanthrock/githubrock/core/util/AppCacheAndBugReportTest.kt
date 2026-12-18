package com.sayanthrock.githubrock.core.util

import com.sayanthrock.githubrock.core.diagnostics.BugReportHelper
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
}
