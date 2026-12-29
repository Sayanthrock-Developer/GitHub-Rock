package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.util.WorkflowLogMatch
import com.sayanthrock.githubrock.core.util.WorkflowLogSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowLogSearchTest {
    private val lines = listOf(
        "2026-07-18T15:31:45Z ##[group]Run ./gradlew test",
        "Compiling FAILED module, retrying failed task",
        "##[warning] Slow network mirror",
        "##[error] BUILD FAILED with exception",
        "All good"
    )

    @Test fun findMatchesIsCaseInsensitiveAndFindsEveryOccurrence() {
        val matches = WorkflowLogSearch.findMatches(lines, "failed")

        assertEquals(
            listOf(
                WorkflowLogMatch(lineIndex = 1, start = 10, end = 16),
                WorkflowLogMatch(lineIndex = 1, start = 34, end = 40),
                WorkflowLogMatch(lineIndex = 3, start = 16, end = 22)
            ),
            matches
        )
    }

    @Test fun findMatchesTrimsQueryAndReturnsEmptyForBlank() {
        assertEquals(3, WorkflowLogSearch.findMatches(lines, "  failed  ").size)
        assertTrue(WorkflowLogSearch.findMatches(lines, "   ").isEmpty())
        assertTrue(WorkflowLogSearch.findMatches(lines, "not-present").isEmpty())
    }

    @Test fun findMatchesCanBeRestrictedToVisibleLines() {
        val visible = WorkflowLogSearch.visibleLineIndices(lines, errorsAndWarningsOnly = true)
        val matches = WorkflowLogSearch.findMatches(lines, "failed", visible)

        // Lines 1 and 3 are both visible error lines, so all three hits stay.
        assertEquals(
            listOf(
                WorkflowLogMatch(lineIndex = 1, start = 10, end = 16),
                WorkflowLogMatch(lineIndex = 1, start = 34, end = 40),
                WorkflowLogMatch(lineIndex = 3, start = 16, end = 22)
            ),
            matches
        )
    }

    @Test fun visibleLineIndicesKeepsOnlyErrorsAndWarningsWhenFiltered() {
        assertEquals(
            listOf(0, 1, 2, 3, 4),
            WorkflowLogSearch.visibleLineIndices(lines, errorsAndWarningsOnly = false)
        )
        // Line 1 matches through its "FAILED" error token, line 2 is a
        // warning and line 3 is an error; the group and plain lines drop out.
        assertEquals(
            listOf(1, 2, 3),
            WorkflowLogSearch.visibleLineIndices(lines, errorsAndWarningsOnly = true)
        )
    }

    @Test fun stepWrapsAroundAndHandlesNoMatches() {
        assertEquals(1, WorkflowLogSearch.step(current = 0, count = 3, forward = true))
        assertEquals(0, WorkflowLogSearch.step(current = 2, count = 3, forward = true))
        assertEquals(2, WorkflowLogSearch.step(current = 0, count = 3, forward = false))
        assertEquals(0, WorkflowLogSearch.step(current = 9, count = 3, forward = true))
        assertEquals(-1, WorkflowLogSearch.step(current = 0, count = 0, forward = true))
    }
}
