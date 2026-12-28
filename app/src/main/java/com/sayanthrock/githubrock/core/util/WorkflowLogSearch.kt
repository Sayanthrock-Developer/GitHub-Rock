package com.sayanthrock.githubrock.core.util

/** One case-insensitive search hit inside a workflow log line. */
data class WorkflowLogMatch(
    val lineIndex: Int,
    val start: Int,
    val end: Int
)

/**
 * Pure search/filter logic for the workflow log viewer. Kept free of Compose
 * types so match finding, the errors-and-warnings filter and next/previous
 * navigation can be unit tested on the JVM.
 */
object WorkflowLogSearch {

    /**
     * Every non-overlapping occurrence of [query] in [lines], in reading
     * order. Matching is case-insensitive and ignores surrounding whitespace
     * in the query. [lineIndices] restricts the search to a subset of lines
     * (for example only the lines left visible by a filter); matches keep
     * their original line index so the viewer can scroll to them.
     */
    fun findMatches(
        lines: List<String>,
        query: String,
        lineIndices: List<Int> = lines.indices.toList()
    ): List<WorkflowLogMatch> {
        val needle = query.trim()
        if (needle.isEmpty()) return emptyList()
        return buildList {
            for (lineIndex in lineIndices) {
                val line = lines.getOrNull(lineIndex) ?: continue
                var from = 0
                while (from <= line.length - needle.length) {
                    val start = line.indexOf(needle, from, ignoreCase = true)
                    if (start < 0) break
                    add(WorkflowLogMatch(lineIndex = lineIndex, start = start, end = start + needle.length))
                    from = start + needle.length
                }
            }
        }
    }

    /** True when the line carries an error or warning token, matching the viewer's summary counts. */
    fun isErrorOrWarning(line: String): Boolean =
        WorkflowLogHighlighter.highlight(line).any {
            it.kind == WorkflowLogTokenKind.Error || it.kind == WorkflowLogTokenKind.Warning
        }

    /** Original indices of the lines to show, optionally keeping only errors and warnings. */
    fun visibleLineIndices(lines: List<String>, errorsAndWarningsOnly: Boolean): List<Int> =
        if (!errorsAndWarningsOnly) {
            lines.indices.toList()
        } else {
            lines.indices.filter { isErrorOrWarning(lines[it]) }
        }

    /**
     * Next/previous match ordinal with wrap-around, or -1 when there are no
     * matches. An out-of-range [current] (for example after the query
     * changed) restarts from the first match.
     */
    fun step(current: Int, count: Int, forward: Boolean): Int = when {
        count <= 0 -> -1
        current !in 0 until count -> 0
        else -> (current + if (forward) 1 else -1).mod(count)
    }
}
