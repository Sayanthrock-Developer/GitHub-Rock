package com.sayanthrock.githubrock.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    @Test
    fun publishedDateUsesIndianTimeAcrossUtcMidnight() {
        // 19:30 UTC is 01:00 IST the next day.
        assertEquals("16 Dec 2026 · 1:00 AM IST", ReleaseNotes.formatPublishedIst("2026-12-15T19:30:00Z"))
        assertEquals("15 Dec 2026 · 6:00 PM IST", ReleaseNotes.formatPublishedIst("2026-12-15T12:30:00Z"))
    }

    @Test
    fun publishedDateHandlesOffsetsAndBadValues() {
        assertEquals("15 Dec 2026 · 6:00 PM IST", ReleaseNotes.formatPublishedIst("2026-12-15T17:30:00+05:00"))
        assertNull(ReleaseNotes.formatPublishedIst(null))
        assertNull(ReleaseNotes.formatPublishedIst(""))
        assertNull(ReleaseNotes.formatPublishedIst("not-a-date"))
    }

    @Test
    fun shareTextKeepsFullNotesAndUrl() {
        val body = (1..30).joinToString("\n") { "- change $it" }
        val text = ReleaseNotes.shareText("Release 1.0", "v1.0", body, "https://example.com/r")
        assertTrue(text.contains("- change 30"))
        assertTrue(text.endsWith("https://example.com/r"))
    }

    @Test
    fun shareTextExplainsEmptyNotes() {
        assertTrue(ReleaseNotes.shareText("v1", "v1", "  ", null).contains("No release notes"))
    }
}
