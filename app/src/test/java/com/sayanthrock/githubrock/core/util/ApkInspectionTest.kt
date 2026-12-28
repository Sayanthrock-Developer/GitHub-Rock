package com.sayanthrock.githubrock.core.util

import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ApkInspectionTest {
    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun detectArchitecturesReturnsEmptyListForMissingOrCorruptArchive() {
        val missing = File(tempFolder.root, "missing.apk")
        assertEquals(emptyList<String>(), detectArchitectures(missing))

        val corrupt = tempFolder.newFile("corrupt.apk").apply {
            writeText("not-a-valid-zip-archive")
        }
        assertEquals(emptyList<String>(), detectArchitectures(corrupt))
    }

    @Test
    fun detectArchitecturesExtractsSortedNativeAbisFromValidArchive() {
        val apk = tempFolder.newFile("valid.apk")
        ZipOutputStream(apk.outputStream()).use { zip ->
            zip.putNextEntry(ZipEntry("lib/armeabi-v7a/libapp.so"))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("lib/arm64-v8a/libapp.so"))
            zip.closeEntry()
            zip.putNextEntry(ZipEntry("classes.dex"))
            zip.closeEntry()
        }
        assertEquals(listOf("arm64-v8a", "armeabi-v7a"), detectArchitectures(apk))
    }
}
