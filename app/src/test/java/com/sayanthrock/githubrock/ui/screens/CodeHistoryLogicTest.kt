package com.sayanthrock.githubrock.ui.screens

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeHistoryLogicTest {

    private fun json(text: String): JsonObject =
        Json.parseToJsonElement(text).jsonObject

    @Test
    fun `parses a commit headline author and date`() {
        val commit = CodeHistoryLogic.parseCommit(
            json(
                """
                {"sha":"abcdef1234567890",
                 "commit":{"message":"Fix the thing\n\nLong body",
                           "author":{"name":"Sayanth","date":"2026-12-31T03:00:00Z"}},
                 "author":{"login":"SayanthRock","avatar_url":"https://example.test/a.png"}}
                """.trimIndent()
            )
        )
        assertEquals("abcdef1", commit?.shortSha)
        assertEquals("Fix the thing", commit?.headline)
        assertEquals("SayanthRock", commit?.authorLogin)
        assertEquals("2026-12-31T03:00:00Z", commit?.dateIso)
    }

    @Test
    fun `commit without sha is dropped not faked`() {
        assertNull(CodeHistoryLogic.parseCommit(json("""{"commit":{"message":"x"}}""")))
    }

    @Test
    fun `parses compare ahead behind commits and files`() {
        val result = CodeHistoryLogic.parseCompare(
            json(
                """
                {"status":"ahead","ahead_by":2,"behind_by":1,"total_commits":2,
                 "commits":[{"sha":"1111111aaaa","commit":{"message":"One","author":{"name":"A"}}}],
                 "files":[{"filename":"app/Main.kt","status":"modified",
                           "additions":3,"deletions":1,"patch":"@@ -1 +1 @@"},
                          {"filename":"logo.png","status":"added",
                           "additions":0,"deletions":0}]}
                """.trimIndent()
            )
        )
        assertEquals("ahead", result.status)
        assertEquals(2, result.aheadBy)
        assertEquals(1, result.behindBy)
        assertEquals(1, result.commits.size)
        assertEquals(2, result.files.size)
        assertEquals("@@ -1 +1 @@", result.files[0].patch)
        assertNull(result.files[1].patch)
    }

    @Test
    fun `parses blame ranges sorted by line`() {
        val ranges = CodeHistoryLogic.parseBlame(
            json(
                """
                {"repository":{"object":{"blame":{"ranges":[
                  {"startingLine":5,"endingLine":9,
                   "commit":{"oid":"2222222bbbb","messageHeadline":"Later",
                             "committedDate":"2026-12-30T00:00:00Z",
                             "author":{"name":"B","user":{"login":"bee","avatarUrl":"u2"}}}},
                  {"startingLine":1,"endingLine":4,
                   "commit":{"oid":"1111111aaaa","messageHeadline":"First",
                             "committedDate":"2026-12-29T00:00:00Z",
                             "author":{"name":"A","user":null}}}
                ]}}}}
                """.trimIndent()
            )
        )
        assertEquals(2, ranges.size)
        assertEquals(1, ranges[0].startingLine)
        assertEquals("First", ranges[0].headline)
        assertEquals("bee", ranges[1].authorLogin)
    }

    @Test
    fun `blame with no data is empty`() {
        assertTrue(CodeHistoryLogic.parseBlame(null).isEmpty())
        assertTrue(CodeHistoryLogic.parseBlame(json("""{"repository":null}""")).isEmpty())
    }

    @Test
    fun `ref validation rejects range breakers`() {
        assertTrue(CodeHistoryLogic.isValidRef("main"))
        assertTrue(CodeHistoryLogic.isValidRef("feature/code-history"))
        assertTrue(CodeHistoryLogic.isValidRef("v1.2.3"))
        assertFalse(CodeHistoryLogic.isValidRef(""))
        assertFalse(CodeHistoryLogic.isValidRef("main..dev"))
        assertFalse(CodeHistoryLogic.isValidRef("my branch"))
        assertFalse(CodeHistoryLogic.isValidRef("main~1"))
    }

    @Test
    fun `compare base head keeps slashes and encodes spaces`() {
        assertEquals(
            "main...feature/code-history",
            CodeHistoryLogic.compareBaseHead("main", "feature/code-history")
        )
    }

    @Test
    fun `blame expression joins ref and path`() {
        val variables = CodeHistoryLogic.blameVariables(
            "Sayanthrock-Developer", "GitHub-Rock", "main", "/app/Main.kt"
        )
        assertEquals(
            "\"main:app/Main.kt\"",
            variables["expression"].toString()
        )
    }
}
