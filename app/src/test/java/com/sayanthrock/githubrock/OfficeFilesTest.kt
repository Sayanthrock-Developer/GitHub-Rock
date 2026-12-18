package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.files.OfficeCopilotPrompts
import com.sayanthrock.githubrock.core.files.OfficeFiles
import com.sayanthrock.githubrock.core.files.OfficeKind
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfficeFilesTest {
    @Test fun recognisesOfficeExtensionsCaseInsensitively() {
        assertEquals(OfficeKind.Word, OfficeFiles.infoFor("Plan.DOCX")?.kind)
        assertEquals(OfficeKind.Excel, OfficeFiles.infoFor("data.xlsx")?.kind)
        assertEquals(OfficeKind.PowerPoint, OfficeFiles.infoFor("deck.pptx")?.kind)
        assertEquals(OfficeKind.OpenDocumentText, OfficeFiles.infoFor("notes.odt")?.kind)
        assertTrue(OfficeFiles.isOfficeFile("report.doc"))
        assertFalse(OfficeFiles.isOfficeFile("Main.kt"))
        assertNull(OfficeFiles.infoFor("archive.zip"))
    }

    @Test fun mimeTypesAreCorrect() {
        assertEquals(
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            OfficeFiles.infoFor("a.docx")?.mimeType
        )
        assertEquals("application/vnd.ms-excel", OfficeFiles.infoFor("a.xls")?.mimeType)
        assertEquals("text/csv", OfficeFiles.infoFor("a.csv")?.mimeType)
    }

    @Test fun extractsDocxPreviewTextSafely() {
        val bytes = zipOf(
            "word/document.xml" to "<w:document><w:p><w:r><w:t>Hello &amp; welcome</w:t></w:r></w:p></w:document>",
            "word/vbaProject.bin" to "macro-bytes"
        )
        val preview = OfficeFiles.extractPreviewText("plan.docx", bytes)
        assertEquals("Hello & welcome", preview)
    }

    @Test fun legacyFormatsHaveNoPreview() {
        assertNull(OfficeFiles.extractPreviewText("old.doc", byteArrayOf(1, 2, 3)))
        assertNull(OfficeFiles.extractPreviewText("sheet.csv", "a,b".toByteArray()))
    }

    @Test fun copilotShortcutsCoverWordPowerPointExcel() {
        assertEquals(
            listOf("Word", "PowerPoint", "Excel"),
            OfficeCopilotPrompts.shortcuts.map { it.appName }
        )
        val prompt = OfficeCopilotPrompts.promptFor(
            OfficeCopilotPrompts.shortcuts.first(), "owner/repo"
        )
        assertTrue(prompt.contains("Word document"))
        assertTrue(prompt.contains("owner/repo"))
    }

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray())
                zip.closeEntry()
            }
        }
        return out.toByteArray()
    }
}
