package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.components.translateCopyText
import com.sayanthrock.githubrock.ui.components.translateShownText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TranslateShownTextTest {
    @Test
    fun `caller shown original is not duplicated before translation`() {
        assertNull(
            translateShownText(
                original = "Hello",
                translated = null,
                showingTranslated = false,
                showOriginal = false,
            ),
        )
    }

    @Test
    fun `shown translation renders below caller shown original`() {
        assertEquals(
            "Hola",
            translateShownText(
                original = "Hello",
                translated = "Hola",
                showingTranslated = true,
                showOriginal = false,
            ),
        )
    }

    @Test
    fun `show original hides translation when caller shows original`() {
        assertNull(
            translateShownText(
                original = "Hello",
                translated = "Hola",
                showingTranslated = false,
                showOriginal = false,
            ),
        )
    }

    @Test
    fun `own original still shows while translation is loading or hidden`() {
        assertEquals(
            "Hello",
            translateShownText(
                original = "Hello",
                translated = null,
                showingTranslated = true,
                showOriginal = true,
            ),
        )
        assertEquals(
            "Hello",
            translateShownText(
                original = "Hello",
                translated = "Hola",
                showingTranslated = false,
                showOriginal = true,
            ),
        )
    }

    @Test
    fun `copy uses shown translation or original`() {
        assertEquals("Hola", translateCopyText("Hello", "Hola", showingTranslated = true))
        assertEquals("Hello", translateCopyText("Hello", "Hola", showingTranslated = false))
        assertEquals("Hello", translateCopyText("Hello", null, showingTranslated = true))
    }
}
