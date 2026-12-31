package com.sayanthrock.githubrock.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RepositoryFileReaderTest {
    @Test
    fun fileKindsOpenReadablePage() {
        assertEquals(RepositoryFileKind.Markdown, repositoryFileKind("README.md"))
        assertEquals(RepositoryFileKind.Code, repositoryFileKind("app/src/Main.kt"))
        assertEquals(RepositoryFileKind.Text, repositoryFileKind("LICENSE"))
        assertEquals(RepositoryFileKind.Image, repositoryFileKind("docs/logo.png"))
        assertEquals(RepositoryFileKind.Binary, repositoryFileKind("app-release.apk"))
        assertTrue(isReadableRepositoryFile("notes.txt"))
        assertFalse(isReadableRepositoryFile("archive.zip"))
        assertEquals(RepositoryFileKind.Markdown, repositoryFileKind("docs/guide.MDX"))
        assertEquals(RepositoryFileKind.Text, repositoryFileKind(".gitignore"))
        assertEquals(
            "https://raw.githubusercontent.com/o/r/main/docs/img/logo.png",
            resolveRepositoryRawUrl("img/logo.png", "https://raw.githubusercontent.com/o/r/main/docs/README.md")
        )
    }
}
