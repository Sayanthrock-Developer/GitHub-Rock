package com.sayanthrock.githubrock.ui.components

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.core.util.SyntaxHighlighter
import com.sayanthrock.githubrock.core.util.SyntaxSpan
import com.sayanthrock.githubrock.core.util.SyntaxTokenKind
import com.sayanthrock.githubrock.ui.theme.LocalCodeColors

/**
 * Pure text measurements behind [CodeEditor], kept separate from Compose so
 * the gutter and highlighting rules can be unit-tested on the JVM.
 */
object CodeEditorLogic {
    /** Above this size highlighting is skipped so typing stays responsive. */
    const val MAX_HIGHLIGHT_CHARS = 200_000

    /** Widest line the editor sizes itself for; longer lines scroll. */
    const val MAX_SIZED_LINE_CHARS = 1_200

    fun lineCount(text: String): Int = text.count { it == '\n' } + 1

    fun gutterText(text: String): String =
        (1..lineCount(text)).joinToString(separator = "\n")

    fun gutterDigits(text: String): Int = lineCount(text).toString().length

    fun longestLineLength(text: String): Int {
        var longest = 0
        var current = 0
        for (char in text) {
            if (char == '\n') {
                if (current > longest) longest = current
                current = 0
            } else {
                current++
            }
        }
        return maxOf(longest, current)
    }

    /** 1-based line containing [cursorOffset], clamped into the text. */
    fun currentLineNumber(text: String, cursorOffset: Int): Int {
        val offset = cursorOffset.coerceIn(0, text.length)
        return text.substring(0, offset).count { it == '\n' } + 1
    }

    fun shouldHighlight(text: String): Boolean = text.length <= MAX_HIGHLIGHT_CHARS

    /**
     * Drops empty spans and clamps the rest into [textLength] so a stale span
     * list can never point outside the text being edited.
     */
    fun validSpans(spans: List<SyntaxSpan>, textLength: Int): List<SyntaxSpan> =
        spans.mapNotNull { span ->
            val start = span.start.coerceIn(0, textLength)
            val end = span.end.coerceIn(0, textLength)
            if (start < end) SyntaxSpan(start, end, span.kind) else null
        }
}

/**
 * Colours the edited text in place. The transformed text is exactly the
 * input text, so offsets map identically and the cursor never shifts.
 */
class SyntaxHighlightTransformation(
    private val spans: List<SyntaxSpan>,
    private val colorFor: (SyntaxTokenKind) -> Color
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val source = text.text
        if (source.isEmpty() || spans.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }
        val annotated = AnnotatedString.Builder(source).apply {
            CodeEditorLogic.validSpans(spans, source.length).forEach { span ->
                addStyle(SpanStyle(color = colorFor(span.kind)), span.start, span.end)
            }
        }.toAnnotatedString()
        return TransformedText(annotated, OffsetMapping.Identity)
    }
}

/**
 * Real code editor: syntax colours while typing, a line-number gutter that
 * scrolls together with the text (one scroll container for both), and
 * horizontal scrolling for long lines instead of wrapping, so gutter numbers
 * always line up with their line.
 */
@Composable
fun CodeEditor(
    fileName: String,
    content: String,
    onContentChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    var fieldValue by remember(fileName) { mutableStateOf(TextFieldValue(content)) }
    // Text we last sent up. Incoming content equal to it is our own typing
    // coming back through state, never an external reset to apply.
    var lastEmitted by remember(fileName) { mutableStateOf(content) }
    LaunchedEffect(content) {
        if (content != lastEmitted) {
            lastEmitted = content
            fieldValue = fieldValue.copy(
                text = content,
                selection = TextRange(
                    fieldValue.selection.start.coerceIn(0, content.length),
                    fieldValue.selection.end.coerceIn(0, content.length)
                )
            )
        }
    }

    val codeColors = LocalCodeColors.current
    val text = fieldValue.text
    val spans = remember(fileName, text) {
        if (CodeEditorLogic.shouldHighlight(text)) {
            SyntaxHighlighter.highlight(fileName, text)
        } else {
            emptyList()
        }
    }
    val transformation = remember(spans, codeColors) {
        SyntaxHighlightTransformation(spans) { kind ->
            when (kind) {
                SyntaxTokenKind.Keyword -> codeColors.keyword
                SyntaxTokenKind.String -> codeColors.string
                SyntaxTokenKind.Comment -> codeColors.comment
                SyntaxTokenKind.Number -> codeColors.number
                SyntaxTokenKind.Type -> codeColors.type
                SyntaxTokenKind.Tag -> codeColors.type
                SyntaxTokenKind.Attribute -> codeColors.property
                SyntaxTokenKind.Property -> codeColors.property
                SyntaxTokenKind.Markdown -> codeColors.keyword
            }
        }
    }

    val editorStyle = TextStyle(
        color = MaterialTheme.colorScheme.onSurface,
        fontFamily = FontFamily.Monospace,
        fontSize = 13.sp,
        lineHeight = 18.sp
    )
    val density = LocalDensity.current
    // Monospace advance is about 0.6em; size the field to its longest line
    // (capped) so horizontal scrolling can reach the end of long lines.
    val charWidth = with(density) { (13.sp.toPx() * 0.6f).toDp() }
    val sizedChars = CodeEditorLogic.longestLineLength(text)
        .coerceIn(24, CodeEditorLogic.MAX_SIZED_LINE_CHARS)
    val fieldWidth = charWidth * sizedChars + 32.dp
    val gutterWidth = charWidth * CodeEditorLogic.gutterDigits(text) + 20.dp
    val currentLine = CodeEditorLogic.currentLineNumber(text, fieldValue.selection.start)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(380.dp)
            .clip(RoundedCornerShape(RockRadius.md))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(RockRadius.md)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 10.dp)
        ) {
            Text(
                text = CodeEditorLogic.gutterText(text),
                modifier = Modifier
                    .width(gutterWidth)
                    .padding(end = 8.dp),
                style = editorStyle.copy(
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                    textAlign = TextAlign.End
                )
            )
            BasicTextField(
                value = fieldValue,
                onValueChange = { newValue ->
                    fieldValue = newValue
                    if (newValue.text != lastEmitted) {
                        lastEmitted = newValue.text
                        onContentChange(newValue.text)
                    }
                },
                modifier = Modifier.width(fieldWidth).heightIn(min = 352.dp),
                enabled = enabled,
                textStyle = editorStyle,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                visualTransformation = transformation,
                decorationBox = { innerTextField ->
                    Box {
                        if (text.isEmpty()) {
                            Text(
                                text = tr("File contents"),
                                style = editorStyle.copy(
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        innerTextField()
                    }
                }
            )
        }
    }
    Text(
        text = "${tr("Line")} $currentLine • ${CodeEditorLogic.lineCount(text)} ${tr("lines")}",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
