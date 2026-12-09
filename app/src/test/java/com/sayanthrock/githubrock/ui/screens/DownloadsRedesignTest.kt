package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.data.local.DownloadEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadsRedesignTest {
    private val downloads = listOf(
        DownloadEntity(
            id = 1,
            fileName = "GitHub-Rock.apk",
            sourceUrl = "https://github.com/Sayanthrock-Developer/GitHub-Rock/releases/download/v1/app.apk",
            status = "installable",
            repositoryFullName = "Sayanthrock-Developer/GitHub-Rock",
            releaseName = "v1",
            releaseUrl = "https://github.com/Sayanthrock-Developer/GitHub-Rock/releases/tag/v1",
            sha256 = "abc"
        ),
        DownloadEntity(id = 2, fileName = "screenshots.zip", sourceUrl = "https://github.com/example/project/releases/download/v1/screenshots.zip", status = "downloading", speedBytesPerSecond = 1024, etaSeconds = 42),
        DownloadEntity(id = 3, fileName = "notes.md", sourceUrl = "https://raw.githubusercontent.com/example/project/main/notes.md", status = "paused"),
        DownloadEntity(id = 4, fileName = "queued.apk", sourceUrl = "https://github.com/example/project/releases/download/v1/queued.apk", status = "queued"),
        DownloadEntity(id = 5, fileName = "broken.zip", sourceUrl = "https://github.com/example/project/releases/download/v1/broken.zip", status = "failed", errorMessage = "Checksum verification failed")
    )

    @Test
    fun filtersKeepApplicationsFilesAndLifecycleStatesSeparate() {
        assertEquals(listOf(1L, 4L), filterDownloads(downloads, DownloadListFilter.Applications).map { it.id })
        assertEquals(listOf(2L, 3L, 5L), filterDownloads(downloads, DownloadListFilter.Files).map { it.id })
        assertEquals(listOf(2L), filterDownloads(downloads, DownloadListFilter.Active).map { it.id })
        assertEquals(listOf(1L), filterDownloads(downloads, DownloadListFilter.Completed).map { it.id })
        assertEquals(listOf(5L), filterDownloads(downloads, DownloadListFilter.Failed).map { it.id })
        assertEquals(listOf(3L), filterDownloads(downloads, DownloadListFilter.Paused).map { it.id })
        assertEquals(listOf(4L), filterDownloads(downloads, DownloadListFilter.Queued).map { it.id })
        assertEquals(downloads, filterDownloads(downloads, DownloadListFilter.All))
    }

    @Test
    fun extractedApplicationLabelReplacesTheFilename() {
        assertEquals("GitHub Rock", preferredApplicationName("GitHub-Rock.apk", "GitHub Rock"))
        assertEquals("GitHub Rock", preferredApplicationName("GitHub-Rock.apk", null))
        assertEquals("Komi Store", preferredApplicationName("Komi_Store.apk", "  "))
    }

    @Test
    fun etaAndTimestampAreClearAndIndianTime() {
        assertEquals("45 sec", formatEta(45))
        assertEquals("2 min 30 sec", formatEta(150))
        assertEquals("1 h 5 min", formatEta(3900))
        // 2026-12-09T02:48:51Z is 8:18:51 AM IST.
        assertEquals("09 Dec 2026 · 8:18 AM IST", formatDownloadTimestamp(1796784531000L))
    }

    @Test
    fun storageBytesCountsCompletedAndPartialDownloads() {
        val items = listOf(
            DownloadEntity(id = 1, fileName = "a.apk", sourceUrl = "https://example.com/a.apk", status = "completed", totalBytes = 1000, downloadedBytes = 1000),
            DownloadEntity(id = 2, fileName = "b.zip", sourceUrl = "https://example.com/b.zip", status = "downloading", totalBytes = 5000, downloadedBytes = 700),
            DownloadEntity(id = 3, fileName = "c.zip", sourceUrl = "https://example.com/c.zip", status = "failed", totalBytes = 900, downloadedBytes = 0)
        )
        assertEquals(1700L, downloadStorageBytes(items))
    }

    @Test
    fun searchAndSortDownloadsWorks() {
        val items = listOf(
            DownloadEntity(id = 1, fileName = "beta.apk", sourceUrl = "https://example.com/beta.apk", status = "completed", createdAt = 100, totalBytes = 500),
            DownloadEntity(id = 2, fileName = "alpha.zip", sourceUrl = "https://example.com/alpha.zip", status = "completed", createdAt = 300, totalBytes = 900, repositoryFullName = "owner/alpha"),
            DownloadEntity(id = 3, fileName = "gamma.apk", sourceUrl = "https://example.com/gamma.apk", status = "paused", createdAt = 200, totalBytes = 100)
        )
        assertEquals(listOf(2L, 3L, 1L), searchAndSortDownloads(items, "", DownloadSort.Newest).map { it.id })
        assertEquals(listOf(2L, 1L, 3L), searchAndSortDownloads(items, "", DownloadSort.Largest).map { it.id })
        assertEquals(listOf(2L), searchAndSortDownloads(items, "alpha", DownloadSort.Name).map { it.id })
        assertEquals(listOf(1L, 3L), searchAndSortDownloads(items, ".apk", DownloadSort.Oldest).map { it.id })
    }

    @Test
    fun downloadRepositoryOwnerExtractsGitHubLogin() {
        assertEquals("Sayanthrock-Developer", downloadRepositoryOwner("Sayanthrock-Developer/GitHub-Rock"))
        assertEquals("example", downloadRepositoryOwner("example/project"))
        assertEquals("example", downloadRepositoryOwner("  example/project  "))
        assertEquals(null, downloadRepositoryOwner(""))
        assertEquals(null, downloadRepositoryOwner("/project"))
    }
}
