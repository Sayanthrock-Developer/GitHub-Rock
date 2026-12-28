package com.sayanthrock.githubrock.ui.components

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.sayanthrock.githubrock.core.util.WorkflowLogHighlighter
import com.sayanthrock.githubrock.core.util.WorkflowLogMatch
import com.sayanthrock.githubrock.core.util.WorkflowLogSearch
import com.sayanthrock.githubrock.core.util.WorkflowLogTokenKind
import com.sayanthrock.githubrock.data.settings.LogDisplayStyle
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.theme.rockWarningColor

private val TerminalBackground = Color(0xFF0D1117)
private val TerminalSurface = Color(0xFF161B22)
private val TerminalBorder = Color(0xFF30363D)
private val TerminalText = Color(0xFFC9D1D9)
private val TerminalMuted = Color(0xFF7D8590)
private val TerminalBlue = Color(0xFF79C0FF)
private val TerminalPurple = Color(0xFFD2A8FF)
private val TerminalGreen = Color(0xFF7EE787)
private val TerminalYellow = Color(0xFFE3B341)
private val TerminalRed = Color(0xFFFF7B72)

private data class LogPalette(
    val normal: Color,
    val timestamp: Color,
    val command: Color,
    val success: Color,
    val warning: Color,
    val error: Color,
    val section: Color
)

/**
 * Workflow log viewer in the user's chosen style. Both styles share the
 * same search bar: a case-insensitive query with match count and
 * highlighting, previous/next match navigation that scrolls the line list,
 * and an errors-and-warnings-only filter chip.
 */
@Composable
fun WorkflowLogViewer(
    title: String,
    log: String?,
    style: LogDisplayStyle,
    onDismiss: () -> Unit
) {
    val displayLog = log ?: "Loading workflow logs…"
    WorkflowLogSurface(
        title = title,
        log = displayLog,
        terminal = style == LogDisplayStyle.Terminal,
        onDismiss = onDismiss
    )
}

@Composable
private fun WorkflowLogSurface(title: String, log: String, terminal: Boolean, onDismiss: () -> Unit) {
    val clipboard = LocalClipboardManager.current
    val lines = remember(log) { log.lines() }
    val palette = logPalette(terminal = terminal)

    var query by remember(log) { mutableStateOf("") }
    var errorsAndWarningsOnly by remember(log) { mutableStateOf(false) }
    val visibleIndices = remember(lines, errorsAndWarningsOnly) {
        WorkflowLogSearch.visibleLineIndices(lines, errorsAndWarningsOnly)
    }
    val matches = remember(lines, visibleIndices, query) {
        WorkflowLogSearch.findMatches(lines, query, visibleIndices)
    }
    val matchesByLine = remember(matches) { matches.groupBy { it.lineIndex } }
    // Restart from the first match whenever the query or filter changes.
    var currentMatch by remember(log, query, errorsAndWarningsOnly) { mutableStateOf(0) }
    val activeMatch = matches.getOrNull(currentMatch)

    val listState = rememberLazyListState()
    val horizontal = rememberScrollState()
    LaunchedEffect(currentMatch, query, errorsAndWarningsOnly, log) {
        val match = matches.getOrNull(currentMatch) ?: return@LaunchedEffect
        val position = visibleIndices.indexOf(match.lineIndex)
        if (position >= 0) listState.animateScrollToItem(position)
    }

    val matchBackground = if (terminal) {
        TerminalYellow.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val activeMatchBackground = if (terminal) TerminalYellow else MaterialTheme.colorScheme.tertiary
    val activeMatchText = if (terminal) Color.Black else MaterialTheme.colorScheme.onTertiary
    val activeLineBackground = if (terminal) {
        TerminalBlue.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    }

    val content: @Composable () -> Unit = {
        Column {
            LogHeader(
                title = title,
                log = log,
                darkTerminal = terminal,
                onCopy = { clipboard.setText(AnnotatedString(log)) },
                onDismiss = onDismiss
            )
            LogSearchBar(
                query = query,
                onQueryChange = { query = it },
                matchCount = matches.size,
                currentMatch = currentMatch,
                onPrevious = {
                    currentMatch = WorkflowLogSearch.step(currentMatch, matches.size, forward = false)
                        .coerceAtLeast(0)
                },
                onNext = {
                    currentMatch = WorkflowLogSearch.step(currentMatch, matches.size, forward = true)
                        .coerceAtLeast(0)
                },
                errorsAndWarningsOnly = errorsAndWarningsOnly,
                onToggleErrorsAndWarnings = { errorsAndWarningsOnly = !errorsAndWarningsOnly },
                visibleLineCount = visibleIndices.size,
                darkTerminal = terminal
            )
            HorizontalDivider(color = if (terminal) TerminalBorder else MaterialTheme.colorScheme.outlineVariant)
            RockLazyScrollArea(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = listState,
                listModifier = Modifier
                    .fillMaxSize()
                    .horizontalScroll(horizontal)
                    .padding(vertical = 8.dp),
                scrollbarColor = if (terminal) TerminalMuted else null,
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                if (visibleIndices.isEmpty()) {
                    item {
                        Text(
                            text = tr("No errors or warnings in this log."),
                            color = if (terminal) TerminalMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                itemsIndexed(visibleIndices, key = { _, lineIndex -> lineIndex }) { position, lineIndex ->
                    val line = lines[lineIndex]
                    val isActiveLine = activeMatch?.lineIndex == lineIndex
                    Row(
                        modifier = Modifier
                            .widthIn(min = if (terminal) 760.dp else 560.dp)
                            .background(
                                when {
                                    isActiveLine -> activeLineBackground
                                    terminal && position % 2 != 0 -> Color.White.copy(alpha = .012f)
                                    else -> Color.Transparent
                                }
                            )
                            .padding(horizontal = if (terminal) 0.dp else 12.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Text(
                            text = (lineIndex + 1).toString().padStart(4),
                            color = if (terminal) TerminalMuted else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            modifier = Modifier.width(56.dp).padding(end = 12.dp)
                        )
                        val annotated = highlightedLine(
                            line = line,
                            palette = palette,
                            lineMatches = matchesByLine[lineIndex].orEmpty(),
                            activeMatch = activeMatch?.takeIf { it.lineIndex == lineIndex },
                            matchBackground = matchBackground,
                            activeMatchBackground = activeMatchBackground,
                            activeMatchText = activeMatchText
                        )
                        if (terminal) {
                            Text(
                                text = annotated,
                                color = TerminalText,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                lineHeight = 18.sp
                            )
                        } else {
                            SelectionContainer {
                                Text(
                                    text = annotated,
                                    fontFamily = FontFamily.Monospace,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }
            if (!terminal) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) { Text(tr("Close")) }
                }
            }
        }
    }

    if (terminal) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Surface(Modifier.fillMaxSize(), color = TerminalBackground) { content() }
        }
    } else {
        Dialog(onDismissRequest = onDismiss) {
            Surface(
                modifier = Modifier.fillMaxWidth().heightIn(min = 360.dp, max = 680.dp),
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainerHigh
            ) { content() }
        }
    }
}

@Composable
private fun LogSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    matchCount: Int,
    currentMatch: Int,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    errorsAndWarningsOnly: Boolean,
    onToggleErrorsAndWarnings: () -> Unit,
    visibleLineCount: Int,
    darkTerminal: Boolean
) {
    val primary = if (darkTerminal) Color.White else MaterialTheme.colorScheme.onSurface
    val secondary = if (darkTerminal) TerminalMuted else MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (darkTerminal) TerminalSurface else Color.Transparent)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                placeholder = { Text(tr("Search logs")) },
                leadingIcon = {
                    Icon(RockIcon.Search.vector(), contentDescription = null)
                },
                trailingIcon = if (query.isNotEmpty()) {
                    {
                        IconButton(onClick = { onQueryChange("") }) {
                            Icon(RockIcon.Close.vector(), contentDescription = tr("Clear search"))
                        }
                    }
                } else {
                    null
                },
                colors = if (darkTerminal) {
                    OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TerminalText,
                        unfocusedTextColor = TerminalText,
                        focusedBorderColor = TerminalBlue,
                        unfocusedBorderColor = TerminalBorder,
                        cursorColor = TerminalBlue,
                        focusedPlaceholderColor = TerminalMuted,
                        unfocusedPlaceholderColor = TerminalMuted,
                        focusedLeadingIconColor = TerminalMuted,
                        unfocusedLeadingIconColor = TerminalMuted,
                        focusedTrailingIconColor = TerminalMuted,
                        unfocusedTrailingIconColor = TerminalMuted
                    )
                } else {
                    OutlinedTextFieldDefaults.colors()
                },
                modifier = Modifier.weight(1f)
            )
            if (query.isNotBlank()) {
                Text(
                    text = if (matchCount == 0) "0" else "${currentMatch + 1} / $matchCount",
                    color = if (matchCount == 0) MaterialTheme.colorScheme.error else secondary,
                    style = MaterialTheme.typography.labelLarge,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(min = 52.dp)
                )
            }
            IconButton(onClick = onPrevious, enabled = matchCount > 0) {
                Icon(
                    RockIcon.ExpandLess.vector(),
                    contentDescription = tr("Previous match"),
                    tint = if (matchCount > 0) primary else secondary.copy(alpha = 0.4f)
                )
            }
            IconButton(onClick = onNext, enabled = matchCount > 0) {
                Icon(
                    RockIcon.ExpandMore.vector(),
                    contentDescription = tr("Next match"),
                    tint = if (matchCount > 0) primary else secondary.copy(alpha = 0.4f)
                )
            }
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            RockFilterPill(
                selected = errorsAndWarningsOnly,
                label = tr("Errors & warnings"),
                onClick = onToggleErrorsAndWarnings
            )
            if (errorsAndWarningsOnly) {
                Text(
                    text = "$visibleLineCount ${tr("lines shown")}",
                    color = secondary,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
    }
}

@Composable
private fun LogHeader(
    title: String,
    log: String,
    darkTerminal: Boolean,
    onCopy: () -> Unit,
    onDismiss: () -> Unit
) {
    val summary = remember(log) { WorkflowLogHighlighter.summary(log) }
    val primary = if (darkTerminal) Color.White else MaterialTheme.colorScheme.onSurface
    val secondary = if (darkTerminal) TerminalMuted else MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (darkTerminal) TerminalSurface else Color.Transparent)
            .padding(start = 16.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf(TerminalRed, TerminalYellow, TerminalGreen).forEach { color ->
                Surface(Modifier.size(9.dp), shape = androidx.compose.foundation.shape.CircleShape, color = color) {}
            }
        }
        Column(Modifier.weight(1f)) {
            Text(title, color = primary, fontWeight = FontWeight.Bold, maxLines = 1)
            Text(
                "${summary.lines} lines · ${summary.warnings} warnings · ${summary.errors} errors",
                color = secondary,
                style = MaterialTheme.typography.labelSmall
            )
        }
        IconButton(onClick = onCopy) {
            Icon(RockIcon.Copy.vector(), contentDescription = "Copy complete log", tint = primary)
        }
        IconButton(onClick = onDismiss) {
            Icon(RockIcon.Back.vector(), contentDescription = "Close logs", tint = primary)
        }
    }
}

private fun highlightedLine(
    line: String,
    palette: LogPalette,
    lineMatches: List<WorkflowLogMatch> = emptyList(),
    activeMatch: WorkflowLogMatch? = null,
    matchBackground: Color = Color.Transparent,
    activeMatchBackground: Color = Color.Transparent,
    activeMatchText: Color = Color.Unspecified
): AnnotatedString {
    val spans = WorkflowLogHighlighter.highlight(line)
    return buildAnnotatedString {
        var cursor = 0
        spans.forEach { span ->
            if (span.start > cursor) withStyle(SpanStyle(color = palette.normal)) {
                append(line.substring(cursor, span.start))
            }
            withStyle(SpanStyle(color = tokenColor(span.kind, palette), fontWeight = tokenWeight(span.kind))) {
                append(line.substring(span.start, span.end))
            }
            cursor = span.end
        }
        if (cursor < line.length) withStyle(SpanStyle(color = palette.normal)) {
            append(line.substring(cursor))
        }
        // Search highlighting sits on top of the syntax colours.
        lineMatches.forEach { match ->
            val isActive = match == activeMatch
            addStyle(
                SpanStyle(
                    background = if (isActive) activeMatchBackground else matchBackground,
                    color = if (isActive) activeMatchText else Color.Unspecified,
                    fontWeight = if (isActive) FontWeight.Bold else null
                ),
                match.start.coerceIn(0, line.length),
                match.end.coerceIn(0, line.length)
            )
        }
    }
}

@Composable
private fun logPalette(terminal: Boolean): LogPalette = if (terminal) {
    LogPalette(TerminalText, TerminalMuted, TerminalPurple, TerminalGreen, TerminalYellow, TerminalRed, TerminalBlue)
} else {
    LogPalette(
        normal = MaterialTheme.colorScheme.onSurface,
        timestamp = MaterialTheme.colorScheme.onSurfaceVariant,
        command = MaterialTheme.colorScheme.primary,
        success = MaterialTheme.colorScheme.tertiary,
        warning = rockWarningColor(),
        error = MaterialTheme.colorScheme.error,
        section = MaterialTheme.colorScheme.secondary
    )
}

private fun tokenColor(kind: WorkflowLogTokenKind, palette: LogPalette): Color = when (kind) {
    WorkflowLogTokenKind.Timestamp -> palette.timestamp
    WorkflowLogTokenKind.Command -> palette.command
    WorkflowLogTokenKind.Success -> palette.success
    WorkflowLogTokenKind.Warning -> palette.warning
    WorkflowLogTokenKind.Error -> palette.error
    WorkflowLogTokenKind.Section -> palette.section
}

private fun tokenWeight(kind: WorkflowLogTokenKind): FontWeight? = when (kind) {
    WorkflowLogTokenKind.Error, WorkflowLogTokenKind.Warning, WorkflowLogTokenKind.Section -> FontWeight.SemiBold
    else -> null
}
