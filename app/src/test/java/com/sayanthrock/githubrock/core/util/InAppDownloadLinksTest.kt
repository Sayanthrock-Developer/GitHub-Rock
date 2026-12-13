package com.sayanthrock.githubrock.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InAppDownloadLinksTest {

    @Test
    fun releaseAssetUrlIsInAppDownload() {
        assertTrue(
            InAppDownloadLinks.isDirectDownloadUrl(
                "https://github.com/owner/repo/releases/download/v1.0/app.apk"
            )
        )
    }

    @Test
    fun sourceArchiveAndRawUrlsAreInAppDownloads() {
        assertTrue(InAppDownloadLinks.isDirectDownloadUrl("https://github.com/owner/repo/archive/refs/tags/v1.0.zip"))
        assertTrue(InAppDownloadLinks.isDirectDownloadUrl("https://codeload.github.com/owner/repo/zip/refs/tags/v1.0"))
        assertTrue(InAppDownloadLinks.isDirectDownloadUrl("https://raw.githubusercontent.com/owner/repo/main/file.txt"))
    }

    @Test
    fun releasePageAndWebPagesStayExternal() {
        assertFalse(InAppDownloadLinks.isDirectDownloadUrl("https://github.com/owner/repo/releases"))
        assertFalse(InAppDownloadLinks.isDirectDownloadUrl("https://github.com/owner/repo/releases/tag/v1.0"))
        assertFalse(InAppDownloadLinks.isDirectDownloadUrl("https://example.com/about"))
        assertFalse(InAppDownloadLinks.isDirectDownloadUrl(""))
        assertFalse(InAppDownloadLinks.isDirectDownloadUrl(null))
    }

    @Test
    fun fileNameComesFromUrlPath() {
        assertEquals(
            "app.apk",
            InAppDownloadLinks.fileNameFor("https://github.com/o/r/releases/download/v1/app.apk?x=1")
        )
        assertEquals("download", InAppDownloadLinks.fileNameFor("https://codeload.github.com/o/r/zip/v1"))
    }
}
