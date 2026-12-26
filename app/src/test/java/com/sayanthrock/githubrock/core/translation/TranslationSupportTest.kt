package com.sayanthrock.githubrock.core.translation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslationSupportTest {
    @Test
    fun `malayalam and other previously missing languages are supported`() {
        assertTrue(GoogleTranslationService.isSupported("ml"))
        assertTrue(GoogleTranslationService.isSupported("ml-IN"))
        assertTrue(GoogleTranslationService.isSupported("pa"))
        assertTrue(GoogleTranslationService.isSupported("km"))
        assertTrue(GoogleTranslationService.supportedLanguages.size >= 100)
        assertEquals(
            GoogleTranslationService.supportedLanguages.size,
            GoogleTranslationService.supportedLanguages.distinctBy { it.code }.size,
        )
    }

    @Test
    fun `language tags are normalised`() {
        assertEquals("ml", GoogleTranslationService.normalizeLanguageCode("ml_IN"))
        assertEquals("zh-CN", GoogleTranslationService.normalizeLanguageCode("zh"))
        assertEquals("zh-TW", GoogleTranslationService.normalizeLanguageCode("zh-Hant"))
        assertEquals("he", GoogleTranslationService.normalizeLanguageCode("iw"))
        assertEquals("tl", GoogleTranslationService.normalizeLanguageCode("fil"))
        assertEquals("no", GoogleTranslationService.normalizeLanguageCode("nb-NO"))
        assertFalse(GoogleTranslationService.isSupported("xx"))
    }

    @Test
    fun `long text is chunked without losing content`() {
        val text = (1..200).joinToString(". ") { "Sentence number $it with some words" } + "."
        val chunks = GoogleTranslationService.chunkText(text, maxChars = 300)
        assertTrue(chunks.size > 1)
        assertTrue(chunks.all { it.length <= 300 })
        assertEquals(text, chunks.joinToString(""))
        assertEquals(listOf("short"), GoogleTranslationService.chunkText("short"))
    }

    @Test
    fun `translator fallback chain starts with the selected provider`() {
        assertEquals(
            listOf(
                TranslatorProvider.OnDevice,
                TranslatorProvider.Yandex,
                TranslatorProvider.DuckDuckGo,
            ),
            TranslatorService.fallbackChain(TranslatorProvider.Auto),
        )
        assertEquals(
            listOf(
                TranslatorProvider.DuckDuckGo,
                TranslatorProvider.OnDevice,
                TranslatorProvider.Yandex,
            ),
            TranslatorService.fallbackChain(TranslatorProvider.DuckDuckGo),
        )
    }

    @Test
    fun `translator target languages are the six offered languages`() {
        assertEquals(
            listOf("ml", "en", "hi", "ta", "te", "kn"),
            TranslatorSettings.targetLanguages.map { it.code },
        )
        assertTrue(TranslatorSettings.isOfferedTarget("ml-IN"))
        assertFalse(TranslatorSettings.isOfferedTarget("fr"))
        assertEquals(TranslatorProvider.Yandex, TranslatorProvider.fromStored("yandex"))
        assertEquals(TranslatorProvider.Auto, TranslatorProvider.fromStored("unknown"))
        assertEquals(TranslatorProvider.Auto, TranslatorProvider.fromStored(null))
    }

    @Test
    fun `ui strings that must not be translated are skipped`() {
        assertTrue(UiTranslator.shouldTranslate("Settings"))
        assertFalse(UiTranslator.shouldTranslate("GitHub Rock"))
        assertFalse(UiTranslator.shouldTranslate("https://github.com"))
        assertFalse(UiTranslator.shouldTranslate("123"))
        assertFalse(UiTranslator.shouldTranslate("a"))
    }

    @Test
    fun `malformed translation responses return null without throwing`() {
        val service = GoogleTranslationService()
        assertEquals("Hola mundo", service.parseNetworkTranslation("""[[["Hola ","Hello "],["mundo","world"]]]"""))
        assertEquals(null, service.parseNetworkTranslation("<html><body>502 Bad Gateway</body></html>"))
        assertEquals(null, service.parseNetworkTranslation("[[["))
        assertEquals(null, service.parseNetworkTranslation("[]"))
        assertEquals(null, service.parseNetworkTranslation(""))
    }
}
