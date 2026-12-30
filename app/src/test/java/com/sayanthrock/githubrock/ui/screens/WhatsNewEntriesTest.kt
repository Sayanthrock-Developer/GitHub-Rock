package com.sayanthrock.githubrock.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewEntriesTest {
    @Test fun entriesAreNewestFirstWithRealContent() {
        assertEquals(
            listOf("v0.3.8", "v0.3.7", "v0.3.6", "v0.3.5", "v0.3.4", "v0.3.3", "v0.3.2", "v0.3.1", "v0.3.0", "v0.2.9", "v0.2.8", "v0.2.7", "v0.2.6", "v0.2.5", "v0.2.4"),
            whatsNewEntries.map { it.version }
        )
        whatsNewEntries.forEach { entry ->
            assertTrue(entry.title.isNotBlank())
            assertTrue(entry.date.isNotBlank())
            assertTrue(entry.highlights.isNotEmpty())
            assertTrue(entry.highlights.all { it.isNotBlank() })
        }
    }

    @Test fun translatableTextsCoverTitleSubtitleAndEveryEntry() {
        val texts = whatsNewTranslatableTexts("What's new", "Recent GitHub Rock improvements")
        assertEquals("What's new", texts.first())
        whatsNewEntries.forEach { entry ->
            assertTrue(texts.contains(entry.title))
            entry.highlights.forEach { assertTrue(texts.contains(it)) }
        }
    }

    @Test fun translationStateFallsBackToSourceText() {
        val state = ProfileUpdatesTranslationState(
            translations = mapOf("What's new" to "പുതിയത് എന്താണ്")
        )
        assertEquals("പുതിയത് എന്താണ്", state.translated("What's new"))
        assertEquals("Untranslated", state.translated("Untranslated"))
    }
}
