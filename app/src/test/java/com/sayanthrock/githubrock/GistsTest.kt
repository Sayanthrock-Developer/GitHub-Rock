package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.buildCreateGistBody
import com.sayanthrock.githubrock.ui.screens.parseGistSummary
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GistsTest {
    @Test fun parsesGistWithFiles() {
        val json = Json.parseToJsonElement(
            """
            {
              "id": "abc123",
              "description": "Notes",
              "public": false,
              "html_url": "https://gist.github.com/abc123",
              "updated_at": "2026-12-29T10:00:00Z",
              "files": {
                "b.txt": {"filename": "b.txt", "language": "Text", "size": 5, "content": "hello"},
                "a.kt": {"filename": "a.kt", "language": "Kotlin", "size": 3}
              }
            }
            """.trimIndent()
        ).jsonObject
        val gist = parseGistSummary(json)
        assertEquals("abc123", gist?.id)
        assertEquals("Notes", gist?.description)
        assertFalse(gist!!.public)
        assertEquals(listOf("a.kt", "b.txt"), gist.files.map { it.filename })
        assertEquals("hello", gist.files[1].content)
    }

    @Test fun missingIdIsRejected() {
        val json = Json.parseToJsonElement("""{"description":"x"}""").jsonObject
        assertNull(parseGistSummary(json))
    }

    @Test fun createBodyHasTrimmedFilenameAndSecretDefaultShape() {
        val body = buildCreateGistBody(" desc ", " notes.txt ", "hello", public = false)
        assertEquals("desc", body["description"]?.jsonPrimitive?.content)
        assertEquals("false", body["public"]?.jsonPrimitive?.content)
        val files = body["files"]!!.jsonObject
        assertTrue(files.containsKey("notes.txt"))
        assertEquals(
            "hello",
            files["notes.txt"]!!.jsonObject["content"]?.jsonPrimitive?.content
        )
    }
}
