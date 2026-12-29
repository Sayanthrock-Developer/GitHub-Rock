package com.sayanthrock.githubrock.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.sayanthrock.githubrock.core.util.SyntaxSpan
import com.sayanthrock.githubrock.core.util.SyntaxTokenKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeEditorTest {

    @Test
    fun `gutter counts every line including a trailing empty one`() {
        assertEquals(1, CodeEditorLogic.lineCount(""))
        assertEquals(1, CodeEditorLogic.lineCount("val a = 1"))
        assertEquals(3, CodeEditorLogic.lineCount("one\ntwo\n"))
        assertEquals("1", CodeEditorLogic.gutterText(""))
        assertEquals("1\n2\n3", CodeEditorLogic.gutterText("one\ntwo\nthree"))
        assertEquals(2, CodeEditorLogic.gutterDigits((1..10).joinToString("\n")))
        assertEquals(3, CodeEditorLogic.gutterDigits((1..100).joinToString("\n")))
    }

    @Test
    fun `longest line and current line are measured from the text`() {
        val text = "short\na much longer line\nmid"
        assertEquals(18, CodeEditorLogic.longestLineLength(text))
        assertEquals(0, CodeEditorLogic.longestLineLength(""))
        assertEquals(1, CodeEditorLogic.currentLineNumber(text, 0))
        assertEquals(2, CodeEditorLogic.currentLineNumber(text, 6))
        assertEquals(3, CodeEditorLogic.currentLineNumber(text, text.length))
        // Out-of-range cursor offsets clamp instead of crashing.
        assertEquals(1, CodeEditorLogic.currentLineNumber(text, -5))
        assertEquals(3, CodeEditorLogic.currentLineNumber(text, 10_000))
    }

    @Test
    fun `spans are clamped to the text and empty ones dropped`() {
        val spans = listOf(
            SyntaxSpan(0, 3, SyntaxTokenKind.Keyword),
            SyntaxSpan(8, 99, SyntaxTokenKind.String),
            SyntaxSpan(4, 4, SyntaxTokenKind.Number),
            SyntaxSpan(-10, 2, SyntaxTokenKind.Comment),
            SyntaxSpan(50, 60, SyntaxTokenKind.Type)
        )
        assertEquals(
            listOf(
                SyntaxSpan(0, 3, SyntaxTokenKind.Keyword),
                SyntaxSpan(8, 10, SyntaxTokenKind.String),
                SyntaxSpan(0, 2, SyntaxTokenKind.Comment)
            ),
            CodeEditorLogic.validSpans(spans, textLength = 10)
        )
        assertTrue(CodeEditorLogic.shouldHighlight("val a = 1"))
        assertFalse(CodeEditorLogic.shouldHighlight("x".repeat(CodeEditorLogic.MAX_HIGHLIGHT_CHARS + 1)))
    }

    @Test
    fun `highlight transformation keeps text and offsets identical`() {
        val source = "val answer = 42"
        val transformation = SyntaxHighlightTransformation(
            spans = listOf(
                SyntaxSpan(0, 3, SyntaxTokenKind.Keyword),
                SyntaxSpan(13, 15, SyntaxTokenKind.Number)
            ),
            colorFor = { kind ->
                when (kind) {
                    SyntaxTokenKind.Keyword -> Color.Red
                    else -> Color.Blue
                }
            }
        )
        val transformed = transformation.filter(AnnotatedString(source))

        assertEquals(source, transformed.text.text)
        for (offset in 0..source.length) {
            assertEquals(offset, transformed.offsetMapping.originalToTransformed(offset))
            assertEquals(offset, transformed.offsetMapping.transformedToOriginal(offset))
        }
        val styles = transformed.text.spanStyles
        assertEquals(2, styles.size)
        assertEquals(Color.Red, styles.first { it.start == 0 }.item.color)
        assertEquals(Color.Blue, styles.first { it.start == 13 }.item.color)
    }

    @Test
    fun `highlight transformation is a no-op for empty text or no spans`() {
        val transformation = SyntaxHighlightTransformation(emptyList()) { Color.Red }
        val transformed = transformation.filter(AnnotatedString("plain text"))
        assertEquals("plain text", transformed.text.text)
        assertTrue(transformed.text.spanStyles.isEmpty())
    }
}
