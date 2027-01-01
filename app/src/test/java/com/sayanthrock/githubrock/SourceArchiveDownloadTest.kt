package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.util.SourceArchiveDownload
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceArchiveDownloadTest {

    @Test
    fun branchZipUsesApiZipballEndpoint() {
        assertEquals(
            "https://api.github.com/repos/Sayanthrock-Developer/GitHub-Rock/zipball/main",
            SourceArchiveDownload.archiveUrl(
                "Sayanthrock-Developer",
                "GitHub-Rock",
                "main",
                SourceArchiveDownload.Format.ZIP
            )
        )
    }

    @Test
    fun branchWithSlashKeepsPathAndEncodesSegments() {
        assertEquals(
            "https://api.github.com/repos/owner/repo/tarball/feature/my%20branch",
            SourceArchiveDownload.archiveUrl(
                "owner",
                "repo",
                "feature/my branch",
                SourceArchiveDownload.Format.TAR_GZ
            )
        )
    }

    @Test
    fun fileNameIsSafeAndNeverBlank() {
        assertEquals(
            "GitHub-Rock-feature-x.zip",
            SourceArchiveDownload.fileName("GitHub-Rock", "feature/x", SourceArchiveDownload.Format.ZIP)
        )
        assertEquals(
            "repository-source.tar.gz",
            SourceArchiveDownload.fileName(" ", "/", SourceArchiveDownload.Format.TAR_GZ)
        )
    }
}
