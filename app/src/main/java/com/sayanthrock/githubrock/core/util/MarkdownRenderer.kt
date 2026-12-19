package com.sayanthrock.githubrock.core.util

import java.util.Locale

object MarkdownRenderer {
    private val imageRegex = Regex("!\\[([^]]*)\\]\\(([^)]+)\\)")
    private val htmlImageRegex = Regex("<img\\b[^>]*>", RegexOption.IGNORE_CASE)
    private fun cleanImageUrl(url: String): String = url.trim().removePrefix("<").removeSuffix(">")
        .substringBefore(" \"").substringBefore(" '").trim()
    private val htmlAttrRegex = Regex("\\b([A-Za-z_:][A-Za-z0-9_.:-]*)\\s*=\\s*[\\\"']([^\\\"']*)[\\\"']", RegexOption.IGNORE_CASE)
    private val htmlTableOpenRegex = Regex("<table\\b[^>]*>", RegexOption.IGNORE_CASE)
    private val htmlTableCloseRegex = Regex("</table\\s*>", RegexOption.IGNORE_CASE)
    private val htmlRowRegex = Regex("<tr\\b[^>]*>(.*?)</tr>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlCellRegex = Regex("<(th|td)\\b[^>]*>(.*?)</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlBrRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
    private val htmlAnchorRegex = Regex("<a\\b[^>]*href\\s*=\\s*[\"']([^\"']*)[\"'][^>]*>(.*?)</a>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlStrongRegex = Regex("<(strong|b)\\b[^>]*>(.*?)</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlEmRegex = Regex("<(em|i)\\b[^>]*>(.*?)</\\1>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlCodeRegex = Regex("<code\\b[^>]*>(.*?)</code>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
    private val htmlWhitespaceRegex = Regex("\\s+")

    private fun parseHtmlTable(html: String): MarkdownTable? {
        val parsedRows = htmlRowRegex.findAll(html).mapNotNull { rowMatch ->
            val cells = htmlCellRegex.findAll(rowMatch.groupValues[1])
                .map { cellMatch -> cleanHtmlTableCell(cellMatch.groupValues[2]) }
                .toList()
            cells.takeIf { it.isNotEmpty() }
        }.toList()
        if (parsedRows.isEmpty()) return null
        val rawHeaders = parsedRows.first()
        val rawBody = parsedRows.drop(1)
        val columnCount = maxOf(rawHeaders.size, rawBody.maxOfOrNull { it.size } ?: 0)
        if (columnCount == 0) return null
        val headers = rawHeaders + List((columnCount - rawHeaders.size).coerceAtLeast(0)) { "" }
        val rows = rawBody.map { row -> row + List((columnCount - row.size).coerceAtLeast(0)) { "" } }
        return MarkdownTable(headers, rows)
    }

    private fun cleanHtmlTableCell(raw: String): String {
        val withLinks = htmlAnchorRegex.replace(raw) { match ->
            val href = match.groupValues[1].trim()
            val inner = match.groupValues[2]
            val imgAlt = htmlImageRegex.find(inner)?.value?.let { tag ->
                htmlAttrRegex.findAll(tag).associate { it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues[2] }["alt"]
            }?.trim().orEmpty()
            val label = imgAlt.ifBlank {
                inner.replace(htmlBrRegex, " ").replace(Regex("<[^>]+>"), "").trim()
            }
            when {
                label.isBlank() -> href
                href.isBlank() -> label
                else -> "[$label]($href)"
            }
        }
        val withImages = htmlImageRegex.replace(withLinks) { match ->
            htmlAttrRegex.findAll(match.value)
                .associate { it.groupValues[1].lowercase(Locale.ROOT) to it.groupValues[2] }["alt"]
                ?.trim().orEmpty()
        }
        val formatted = withImages
            .replace(htmlBrRegex, " ")
            .replace(htmlCodeRegex) { "`${it.groupValues[1].trim()}`" }
            .replace(htmlStrongRegex) { "**${it.groupValues[2].trim()}**" }
            .replace(htmlEmRegex) { "*${it.groupValues[2].trim()}*" }
            .replace(Regex("<[^>]+>"), "")
        return decodeHtmlEntities(formatted).replace(htmlWhitespaceRegex, " ").trim()
    }

    fun render(markdown: String): List<MarkdownBlock> {
        val source = markdown.replace("\r\n", "\n").replace('\r', '\n')
        val lines = source.lines()
        val blocks = mutableListOf<MarkdownBlock>()
        val paragraph = mutableListOf<String>()
        val table = mutableListOf<String>()
        var inFence = false
        var fenceLanguage: String? = null
        val fenceLines = mutableListOf<String>()
        var index = 0
        fun flushParagraph() {
            if (paragraph.isNotEmpty()) {
                val text = paragraph.joinToString(" ").trim()
                if (text.isNotEmpty()) blocks += MarkdownBlock(MarkdownBlockKind.Paragraph, text)
                paragraph.clear()
            }
        }
        fun flushTable() {
            if (table.isEmpty()) return
            val rows = table.map { it.trim().removePrefix("|").removeSuffix("|").split('|').map(String::trim) }
            val separator = rows.getOrNull(1)
            val isSeparator = separator != null && separator.isNotEmpty() && separator.all { Regex(":?-{3,}:?").matches(it) }
            if (rows.size >= 2 && isSeparator) blocks += MarkdownBlock(MarkdownBlockKind.Table, "", MarkdownTable(rows.first(), rows.drop(2)))
            else paragraph += table
            table.clear()
        }
        fun isBlockHtmlWrapper(line: String) =
            line.trim().matches(Regex("</?(div|p|center|section|article|aside|header|footer|main|figure|figcaption)(\\s[^>]*)?/?>", RegexOption.IGNORE_CASE))
        fun isStandaloneMarkdownPunctuation(line: String) =
            line.trim().matches(Regex("^(#{1,6}|\\*{1,2}|_{1,2})$"))

        while (index < lines.size) {
            val line = lines[index].trimEnd()
            if (inFence) {
                if (line.trim().startsWith("```")) {
                    blocks += MarkdownBlock(MarkdownBlockKind.Code, fenceLines.joinToString("\n"), fenceLanguage)
                    fenceLines.clear(); inFence = false; fenceLanguage = null
                } else fenceLines += line
                index++; continue
            }
            val fence = Regex("^\\s*```(.*)$").find(line)
            if (fence != null) {
                flushTable(); flushParagraph()
                inFence = true; fenceLanguage = fence.groupValues[1].trim().ifBlank { null }
                index++; continue
            }
            if (line.isBlank()) { flushTable(); flushParagraph(); index++; continue }

            if (line.trim().startsWith("<details", true)) {
                flushTable(); flushParagraph()
                val detailLines = mutableListOf<String>()
                var end = index + 1
                while (end < lines.size && !lines[end].trim().equals("</details>", true)) { detailLines += lines[end]; end++ }
                val summary = detailLines.firstOrNull { it.trim().startsWith("<summary", true) }
                    ?.let { Regex("<summary\\b[^>]*>(.*?)</summary>", RegexOption.IGNORE_CASE).find(it)?.groupValues?.get(1) }
                    ?.let(::cleanInline)?.ifBlank { null } ?: "Details"
                val inner = detailLines.filterNot { it.trim().startsWith("<summary", true) }
                    .joinToString("\n").replace(Regex("</?summary\\b[^>]*>", RegexOption.IGNORE_CASE), "")
                blocks += MarkdownBlock(MarkdownBlockKind.Details, summary, DetailsMetadata(summary, render(inner)))
                index = if (end < lines.size) end + 1 else lines.size
                continue
            }

            if (line.trim().startsWith("<picture", true)) {
                flushTable(); flushParagraph()
                val pictureLines = mutableListOf<String>()
                var end = index + 1
                while (end < lines.size && !lines[end].trim().equals("</picture>", true)) { pictureLines += lines[end]; end++ }
                val html = pictureLines.joinToString("\n")
                fun attrs(tag: String) = htmlAttrRegex.findAll(tag).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                val sources = Regex("<source\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(html).map { attrs(it.value) }.toList()
                val imgAttrs = htmlImageRegex.find(html)?.value?.let(::attrs).orEmpty()
                val dark = sources.firstOrNull { it["media"].orEmpty().contains("prefers-color-scheme: dark", true) }?.get("srcset")
                val light = sources.firstOrNull { it["media"].orEmpty().contains("prefers-color-scheme: light", true) }?.get("srcset")
                val fallback = imgAttrs["src"]
                val alt = imgAttrs["alt"].orEmpty()
                if (!dark.isNullOrBlank() || !light.isNullOrBlank() || !fallback.isNullOrBlank())
                    blocks += MarkdownBlock(MarkdownBlockKind.Image, alt, ImageMetadata(fallback, light, dark, alt))
                index = if (end < lines.size) end + 1 else lines.size
                continue
            }

            if (line.trim().startsWith("<table", true)) {
                flushTable(); flushParagraph()
                var end = index
                var closed = false
                val tableLines = mutableListOf<String>()
                var depth = 0
                while (end < lines.size) {
                    val current = lines[end]
                    tableLines += current
                    depth += htmlTableOpenRegex.findAll(current).count()
                    depth -= htmlTableCloseRegex.findAll(current).count()
                    if (depth <= 0 && htmlTableCloseRegex.containsMatchIn(current)) {
                        closed = true
                        break
                    }
                    end++
                }
                if (closed) {
                    val parsedTable = parseHtmlTable(tableLines.joinToString("\n"))
                    if (parsedTable != null) {
                        blocks += MarkdownBlock(MarkdownBlockKind.Table, "", parsedTable)
                    }
                    index = end + 1
                    continue
                }
            }

            if (isBlockHtmlWrapper(line)) { index++; continue }
            if (isStandaloneMarkdownPunctuation(line)) {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Paragraph, line.trim()); index++; continue
            }
            Regex("^\\s*(#{1,6})\\s+(.+?)\\s*$").find(line)?.let {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Heading, it.groupValues[2], it.groupValues[1].length); index++; continue
            }
            if (line.matches(Regex("^\\s*((\\*\\s*){3,}|(-\\s*){3,}|(_\\s*){3,})$"))) {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Divider, ""); index++; continue
            }
            Regex("^\\s*[-*+]\\s+\\[([ xX])\\]\\s+(.+)$").find(line)?.let {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Task, it.groupValues[2], it.groupValues[1].equals("x", true)); index++; continue
            }
            Regex("^\\s*[-*+]\\s+(.+)$").find(line)?.let {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Bullet, it.groupValues[1], ListMetadata(false, 1)); index++; continue
            }
            Regex("^\\s*(\\d+)[.)]\\s+(.+)$").find(line)?.let {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Bullet, it.groupValues[2], ListMetadata(true, it.groupValues[1].toIntOrNull() ?: 1)); index++; continue
            }
            Regex("^\\s*>\\s*\\[!(NOTE|TIP|IMPORTANT|WARNING|CAUTION)\\]\\s*(.*)$", RegexOption.IGNORE_CASE).find(line)?.let {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Alert, it.groupValues[2], it.groupValues[1].uppercase(Locale.ROOT)); index++; continue
            }
            Regex("^\\s*>\\s?(.*)$").find(line)?.let {
                flushTable(); flushParagraph(); blocks += MarkdownBlock(MarkdownBlockKind.Quote, cleanInline(it.groupValues[1])); index++; continue
            }

            val htmlImages = htmlImageRegex.findAll(line).toList()
            fun htmlImageLink(tag: MatchResult): String? {
                val before = line.substring(0, tag.range.first)
                val anchor = Regex("<a\\b[^>]*>", RegexOption.IGNORE_CASE).findAll(before).lastOrNull() ?: return null
                // Only treat it as wrapping when no </a> closes it before the image.
                if (before.substring(anchor.range.last + 1).contains("</a>", ignoreCase = true)) return null
                return htmlAttrRegex.findAll(anchor.value)
                    .associate { it.groupValues[1].lowercase() to it.groupValues[2] }["href"]
            }
            if (htmlImages.size > 1) {
                flushTable(); flushParagraph()
                val row = htmlImages.mapNotNull { tag ->
                    val a = htmlAttrRegex.findAll(tag.value).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                    a["src"]?.let { ImageMetadata(it, it, it, a["alt"].orEmpty(), htmlImageLink(tag)) }
                }
                if (row.isNotEmpty()) blocks += MarkdownBlock(MarkdownBlockKind.ImageRow, "", row)
                index++; continue
            }
            if (htmlImages.size == 1) {
                flushTable(); flushParagraph()
                val tag = htmlImages.single()
                val a = htmlAttrRegex.findAll(tag.value).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                a["src"]?.let { blocks += MarkdownBlock(MarkdownBlockKind.Image, a["alt"].orEmpty(), ImageMetadata(it, it, it, a["alt"].orEmpty(), htmlImageLink(tag))) }
                val remaining = line.replace(tag.value, "")
                    .replace(Regex("</?a\\b[^>]*>", RegexOption.IGNORE_CASE), "").trim()
                if (remaining.isNotBlank()) paragraph += cleanInline(remaining)
                index++; continue
            }

            // GitHub READMEs commonly wrap badge images in links:
            // [![Build](badge.svg)](workflow-url). Keep the outer link on the
            // image metadata so tapping the badge opens it, while long-press
            // still offers image zoom/copy/share.
            val linkedImages = Regex("\\[!\\[([^]]*)\\]\\(([^)]+)\\)\\]\\(([^)]+)\\)")
                .findAll(line).toList()
            val markdownImageLine = line.replace(
                Regex("\\[(!\\[[^]]*\\]\\([^)]+\\))\\]\\([^)]+\\)"),
                "$1"
            )
            val images = imageRegex.findAll(markdownImageLine).toList()
            if (images.size > 1) {
                flushTable(); flushParagraph()
                blocks += MarkdownBlock(
                    MarkdownBlockKind.ImageRow, "",
                    images.map { image ->
                        val src = cleanImageUrl(image.groupValues[2])
                        ImageMetadata(src, src, src, image.groupValues[1], linkedImages.firstOrNull { cleanImageUrl(it.groupValues[2]) == src }?.groupValues?.get(3)?.let(::cleanImageUrl))
                    }
                )
                index++; continue
            }
            val image = images.singleOrNull()
            if (image != null && image.range.first == 0 && image.range.last == markdownImageLine.lastIndex) {
                flushTable(); flushParagraph()
                val src = cleanImageUrl(image.groupValues[2])
                blocks += MarkdownBlock(
                    MarkdownBlockKind.Image, image.groupValues[1],
                    ImageMetadata(src, src, src, image.groupValues[1], linkedImages.singleOrNull()?.groupValues?.get(3)?.let(::cleanImageUrl))
                )
                index++; continue
            }
            if (line.contains('|')) { flushParagraph(); table += line; index++; continue }
            paragraph += line.replace(Regex("</?(?!script\\b|style\\b)[A-Za-z][^>]*>", RegexOption.IGNORE_CASE), "")
            index++
        }
        if (inFence) blocks += MarkdownBlock(MarkdownBlockKind.Code, fenceLines.joinToString("\n"), fenceLanguage)
        flushTable(); flushParagraph()
        return blocks
    }

    fun cleanInline(text: String): String = decodeHtmlEntities(
        text.replace(Regex("<sup\\b[^>]*>(.*?)</sup>", RegexOption.IGNORE_CASE)) { toSuperscript(it.groupValues[1]) }
            .replace(Regex("<sub\\b[^>]*>(.*?)</sub>", RegexOption.IGNORE_CASE)) { toSubscript(it.groupValues[1]) }
            .replace(imageRegex) { it.groupValues[1] }
            .replace(Regex("\\[([^]]+)\\]\\(([^)]+)\\)")) { it.groupValues[1] }
            .replace(Regex("<https?://[^>]+>")) { it.value.removePrefix("<").removeSuffix(">") }
            .replace(Regex("`([^`]+)`")) { it.groupValues[1] }
            .replace(Regex("\\*\\*([^*]+)\\*\\*")) { it.groupValues[1] }
            .replace(Regex("__([^_]+)__")) { it.groupValues[1] }
            .replace(Regex("~~([^~]+)~~")) { it.groupValues[1] }
            .replace(Regex("(?<!\\*)\\*([^*]+)\\*(?!\\*)")) { it.groupValues[1] }
            .replace(Regex("(?<!_)_([^_]+)_(?!_)")) { it.groupValues[1] }
            .replace(Regex("<[^>]+>"), "")
    )
    fun decodeHtmlEntities(text: String): String = text
        .replace("&amp;", "&", true).replace("&lt;", "<", true).replace("&gt;", ">", true)
        .replace("&quot;", "\"", true).replace("&#39;", "'", true).replace("&apos;", "'", true)
    private fun toSuperscript(value: String) = value.map {
        when (it) { '0' -> '⁰'; '1' -> '¹'; '2' -> '²'; '3' -> '³'; '4' -> '⁴'; '5' -> '⁵'; '6' -> '⁶'; '7' -> '⁷'; '8' -> '⁸'; '9' -> '⁹'; '+' -> '⁺'; '-' -> '⁻'; '=' -> '⁼'; '(' -> '⁽'; ')' -> '⁾'; 'n' -> 'ⁿ'; 'i' -> 'ⁱ'; else -> it }
    }.joinToString("")
    private fun toSubscript(value: String) = value.map {
        when (it) { '0' -> '₀'; '1' -> '₁'; '2' -> '₂'; '3' -> '₃'; '4' -> '₄'; '5' -> '₅'; '6' -> '₆'; '7' -> '₇'; '8' -> '₈'; '9' -> '₉'; '+' -> '₊'; '-' -> '₋'; '=' -> '₌'; '(' -> '₍'; ')' -> '₎'; 'a' -> 'ₐ'; 'e' -> 'ₑ'; 'h' -> 'ₕ'; 'i' -> 'ᵢ'; 'j' -> 'ⱼ'; 'k' -> 'ₖ'; 'l' -> 'ₗ'; 'm' -> 'ₘ'; 'n' -> 'ₙ'; 'o' -> 'ₒ'; 'p' -> 'ₚ'; 'r' -> 'ᵣ'; 's' -> 'ₛ'; 't' -> 'ₜ'; 'u' -> 'ᵤ'; 'v' -> 'ᵥ'; 'x' -> 'ₓ'; else -> it }
    }.joinToString("")
}

data class ImageMetadata(val fallbackUrl: String?, val lightUrl: String?, val darkUrl: String?, val alt: String = "", val linkUrl: String? = null)
data class DetailsMetadata(val summary: String, val blocks: List<MarkdownBlock>)

class MarkdownBlockKind private constructor(private val name: String) {
    override fun toString(): String = name
    companion object {
        val Paragraph = MarkdownBlockKind("Paragraph"); val Heading = MarkdownBlockKind("Heading")
        val Bullet = MarkdownBlockKind("Bullet"); val Task = MarkdownBlockKind("Task")
        val Quote = MarkdownBlockKind("Quote"); val Alert = MarkdownBlockKind("Alert")
        val Divider = MarkdownBlockKind("Divider"); val Code = MarkdownBlockKind("Code")
        val Table = MarkdownBlockKind("Table"); val Image = MarkdownBlockKind("Image")
        val ImageRow = MarkdownBlockKind("ImageRow"); val Details = MarkdownBlockKind("Details")
    }
}
data class ListMetadata(val ordered: Boolean, val level: Int)
data class MarkdownTable(val headers: List<String>, val rows: List<List<String>>)
data class MarkdownBlock(val kind: MarkdownBlockKind, val text: String, val metadata: Any? = null) {
    val level: Int get() = when (val value = metadata) { is Int -> value; is ListMetadata -> value.level; else -> 1 }
    val ordered: Boolean get() = (metadata as? ListMetadata)?.ordered ?: false
    val checked: Boolean get() = metadata as? Boolean ?: false
    val codeLanguage: String? get() = metadata as? String
    val url: String? get() = when (val value = metadata) { is String -> value; is ImageMetadata -> value.fallbackUrl; else -> null }
    val image: ImageMetadata? get() = metadata as? ImageMetadata
    val imageRow: List<ImageMetadata> get() = metadata as? List<ImageMetadata> ?: emptyList()
    val details: DetailsMetadata? get() = metadata as? DetailsMetadata
    val table: MarkdownTable? get() = metadata as? MarkdownTable
}
