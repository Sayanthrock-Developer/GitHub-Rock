package com.sayanthrock.githubrock.core.files

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.Locale
import java.util.zip.ZipInputStream

enum class OfficeKind(val label: String, val appName: String) {
    Word("Word document", "Word"),
    Excel("Excel spreadsheet", "Excel"),
    PowerPoint("PowerPoint presentation", "PowerPoint"),
    OpenDocumentText("OpenDocument text", "Writer"),
    OpenDocumentSpreadsheet("OpenDocument spreadsheet", "Calc"),
    OpenDocumentPresentation("OpenDocument presentation", "Impress"),
    Csv("CSV spreadsheet", "Excel")
}

data class OfficeFileInfo(
    val kind: OfficeKind,
    val extension: String,
    val mimeType: String,
    /** Entry inside the zip-based formats that holds readable text, if any. */
    val textEntryPrefix: String?
) {
    val label: String get() = kind.label
}

/**
 * Office / OpenDocument recognition for repository browsing and downloads.
 * Creating or editing Office files with Copilot happens in the official
 * Copilot app with a Microsoft 365 Copilot licence; GitHub Rock only
 * recognises, downloads, shares and hands files to installed apps, plus
 * offers Copilot prompt shortcuts. No macro is ever executed.
 */
object OfficeFiles {
    private val byExtension: Map<String, OfficeFileInfo> = mapOf(
        "docx" to OfficeFileInfo(OfficeKind.Word, "docx",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "word/document.xml"),
        "doc" to OfficeFileInfo(OfficeKind.Word, "doc", "application/msword", null),
        "xlsx" to OfficeFileInfo(OfficeKind.Excel, "xlsx",
            "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", "xl/sharedStrings.xml"),
        "xls" to OfficeFileInfo(OfficeKind.Excel, "xls", "application/vnd.ms-excel", null),
        "pptx" to OfficeFileInfo(OfficeKind.PowerPoint, "pptx",
            "application/vnd.openxmlformats-officedocument.presentationml.presentation", "ppt/slides/"),
        "ppt" to OfficeFileInfo(OfficeKind.PowerPoint, "ppt", "application/vnd.ms-powerpoint", null),
        "odt" to OfficeFileInfo(OfficeKind.OpenDocumentText, "odt",
            "application/vnd.oasis.opendocument.text", "content.xml"),
        "ods" to OfficeFileInfo(OfficeKind.OpenDocumentSpreadsheet, "ods",
            "application/vnd.oasis.opendocument.spreadsheet", "content.xml"),
        "odp" to OfficeFileInfo(OfficeKind.OpenDocumentPresentation, "odp",
            "application/vnd.oasis.opendocument.presentation", "content.xml"),
        "csv" to OfficeFileInfo(OfficeKind.Csv, "csv", "text/csv", null)
    )

    fun extensionOf(fileName: String): String =
        fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)

    fun infoFor(fileName: String): OfficeFileInfo? = byExtension[extensionOf(fileName)]

    fun isOfficeFile(fileName: String): Boolean = infoFor(fileName) != null

    const val MAX_PREVIEW_ARCHIVE_BYTES = 10L * 1024L * 1024L
    const val MAX_PREVIEW_ENTRY_BYTES = 2L * 1024L * 1024L
    const val MAX_PREVIEW_CHARS = 20_000

    /**
     * Lightweight plain-text preview for zip-based formats (docx/xlsx/pptx/
     * odt/ods/odp). Reads only the document text entries, with archive and
     * entry size caps (zip-bomb guard), strips XML markup and never runs
     * macros or embedded objects. Returns null when no safe preview exists.
     */
    fun extractPreviewText(fileName: String, bytes: ByteArray): String? {
        val info = infoFor(fileName) ?: return null
        val prefix = info.textEntryPrefix ?: return null
        if (bytes.isEmpty() || bytes.size > MAX_PREVIEW_ARCHIVE_BYTES) return null
        val text = StringBuilder()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            var entriesRead = 0
            while (entry != null) {
                if (!entry.isDirectory && entry.name.startsWith(prefix) &&
                    entry.name.endsWith(".xml")
                ) {
                    if (++entriesRead > 50) return null
                    val xml = readEntryLimited(zip) ?: return null
                    val plain = xmlToPlainText(xml)
                    if (plain.isNotBlank()) {
                        if (text.isNotEmpty()) text.append("\n\n")
                        text.append(plain)
                        if (text.length >= MAX_PREVIEW_CHARS) break
                    }
                }
                entry = zip.nextEntry
            }
        }
        return text.toString().trim().take(MAX_PREVIEW_CHARS).ifBlank { null }
    }

    private fun readEntryLimited(zip: ZipInputStream): String? {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0L
        while (true) {
            val count = zip.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_PREVIEW_ENTRY_BYTES) return null
            out.write(buffer, 0, count)
        }
        return out.toString(Charsets.UTF_8.name())
    }

    internal fun xmlToPlainText(xml: String): String {
        var text = xml
            .replace(Regex("(?s)<[^>]+>"), " ")
        text = text
            .replace("&lt;", "<").replace("&gt;", ">")
            .replace("&quot;", "\"").replace("&apos;", "'")
            .replace("&amp;", "&")
        return text.replace(Regex("[ \\t]+"), " ")
            .lines().map(String::trim).filter(String::isNotBlank)
            .joinToString("\n")
    }
}

/** Copilot prompt shortcuts for Office work (official Copilot + M365 licence). */
object OfficeCopilotPrompts {
    data class Shortcut(val title: String, val appName: String, val prompt: String)

    val shortcuts: List<Shortcut> = listOf(
        Shortcut(
            "Draft product plan (Word)", "Word",
            "Draft a product plan as a Word document: summary, goals, audience, " +
                "milestones with dates, risks and open questions. Use clear headings."
        ),
        Shortcut(
            "Build release presentation (PowerPoint)", "PowerPoint",
            "Build a release presentation as a PowerPoint deck: title slide, " +
                "what is new, screenshots or demo notes, upgrade steps and Q&A."
        ),
        Shortcut(
            "Analyse project data (Excel)", "Excel",
            "Analyse this project data in Excel: clean the table, add summary " +
                "totals and averages, highlight trends, and suggest one chart."
        )
    )

    fun promptFor(shortcut: Shortcut, repositoryFullName: String?): String =
        if (repositoryFullName.isNullOrBlank()) shortcut.prompt
        else "${shortcut.prompt} Repository: $repositoryFullName."
}
