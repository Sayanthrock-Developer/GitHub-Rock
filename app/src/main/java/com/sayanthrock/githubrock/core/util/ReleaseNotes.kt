package com.sayanthrock.githubrock.core.util

import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Release-note helpers shared by the hub, detail and app-update screens. */
object ReleaseNotes {
    private val istZone: ZoneId = ZoneId.of("Asia/Kolkata")
    private val istFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMM yyyy · h:mm a 'IST'", Locale.ENGLISH).withZone(istZone)

    /** Formats a GitHub/forge ISO timestamp in Indian time; null when absent/unparseable. */
    fun formatPublishedIst(publishedAt: String?): String? {
        val value = publishedAt?.trim()?.takeIf(String::isNotEmpty) ?: return null
        val instant = runCatching { Instant.parse(value) }.getOrNull()
            ?: runCatching { OffsetDateTime.parse(value).toInstant() }.getOrNull()
            ?: return null
        return istFormatter.format(instant)
    }

    /** Full plain text for copy/share; never truncates the notes. */
    fun shareText(title: String?, tag: String?, body: String?, url: String?): String {
        val heading = listOfNotNull(
            title?.trim()?.takeIf(String::isNotEmpty),
            tag?.trim()?.takeIf(String::isNotEmpty)?.takeIf { it != title?.trim() }
        ).joinToString(" · ")
        return listOfNotNull(
            heading.takeIf(String::isNotEmpty),
            body?.trim()?.takeIf(String::isNotEmpty) ?: "No release notes were provided.",
            url?.trim()?.takeIf(String::isNotEmpty)
        ).joinToString("\n\n")
    }
}
