package com.sayanthrock.githubrock.ui.screens

import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelfUpdateCardTest {
    private fun app() = TrackedAppEntity(
        id = 7,
        sourceUrl = "https://github.com/Sayanthrock-Developer/GitHub-Rock",
        owner = "Sayanthrock-Developer",
        repository = "GitHub-Rock",
        packageName = "com.sayanthrock.githubrock",
        installedVersionName = "0.2.3",
        latestVersionName = "v0.2.4",
        latestApkUrl = "https://github.com/Sayanthrock-Developer/GitHub-Rock/releases/download/v0.2.4/GitHub-Rock-0.2.4.apk",
        latestAssetId = 42L
    )

    private fun download(
        assetId: Long? = null,
        sourceUrl: String = "https://example.com/other.apk",
        repositoryFullName: String? = null,
        totalBytes: Long = 0,
        downloadedBytes: Long = 0
    ) = DownloadEntity(
        fileName = "GitHub-Rock-0.2.4.apk",
        sourceUrl = sourceUrl,
        totalBytes = totalBytes,
        downloadedBytes = downloadedBytes,
        status = "downloading",
        repositoryFullName = repositoryFullName,
        assetId = assetId
    )

    @Test fun matchesSelfUpdateDownloadByAssetId() {
        assertTrue(isSelfUpdateDownload(download(assetId = 42L, repositoryFullName = "sayanthrock-developer/github-rock"), app()))
        assertFalse(isSelfUpdateDownload(download(assetId = 41L, repositoryFullName = "sayanthrock-developer/github-rock"), app()))
    }

    @Test fun matchesSelfUpdateDownloadByUrlAndRepository() {
        val byUrl = download(
            sourceUrl = app().latestApkUrl!!,
            repositoryFullName = "sayanthrock-developer/github-rock"
        )
        assertTrue(isSelfUpdateDownload(byUrl, app()))
        val otherRepo = download(
            sourceUrl = app().latestApkUrl!!,
            repositoryFullName = "someone/else"
        )
        assertFalse(isSelfUpdateDownload(otherRepo, app()))
    }

    @Test fun progressIsBoundedAndUnknownWithoutTotal() {
        assertEquals(0.5f, selfUpdateProgress(download(totalBytes = 200, downloadedBytes = 100))!!, 0.001f)
        assertEquals(1f, selfUpdateProgress(download(totalBytes = 200, downloadedBytes = 400))!!, 0.001f)
        assertNull(selfUpdateProgress(download(totalBytes = 0, downloadedBytes = 100)))
    }

    @Test fun notesSummaryStripsMarkdownAndCapsLines() {
        val body = """
            ## What's new
            - Browser sign-in fix
            - Update check in About
            https://example.com/details
            - Third
            - Fourth
            - Fifth
        """.trimIndent()
        assertEquals(
            "What's new\nBrowser sign-in fix\nUpdate check in About\nThird",
            selfUpdateNotesSummary(body)
        )
        assertNull(selfUpdateNotesSummary(null))
        assertNull(selfUpdateNotesSummary("  \n\n"))
    }
}
