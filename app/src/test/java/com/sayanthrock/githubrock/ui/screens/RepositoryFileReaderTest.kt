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
    }
}
