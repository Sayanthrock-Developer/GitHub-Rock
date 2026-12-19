package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.cloneCommands
import com.sayanthrock.githubrock.data.repository.isValidBranchName
import com.sayanthrock.githubrock.data.repository.parseDesktopCommits
import com.sayanthrock.githubrock.data.repository.parseDesktopCompare
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubDesktopTest {

    @Test
    fun branchNamesValidated() {
        assertTrue(isValidBranchName("feature/pages"))
        assertFalse(isValidBranchName("bad branch"))
        assertFalse(isValidBranchName("../escape"))
        assertFalse(isValidBranchName("x.lock"))
    }

    @Test
    fun cloneCommandsAreReal() {
        val commands = cloneCommands("Sayanthrock-Developer", "GitHub-Rock")
        assertEquals(
            "git clone https://github.com/Sayanthrock-Developer/GitHub-Rock.git",
            commands[0].second
        )
        assertEquals("gh repo clone Sayanthrock-Developer/GitHub-Rock", commands[2].second)
    }

    @Test
    fun commitsAndCompareParse() {
        val commits = Json.parseToJsonElement(
            """
            [{"sha":"abcdef123456","html_url":"https://github.com/o/r/commit/abcdef",
              "author":{"login":"someone"},
              "commit":{"message":"Fix thing\n\nBody",
                        "author":{"name":"Some One","date":"2026-12-19T00:00:00Z"}}}]
            """.trimIndent()
        ).jsonArray.map { it.jsonObject }
        assertEquals("Fix thing", parseDesktopCommits(commits).single().message)

        val compare = parseDesktopCompare(
            Json.parseToJsonElement(
                """
                {"status":"ahead","ahead_by":2,"behind_by":0,"total_commits":2,
                 "html_url":"https://github.com/o/r/compare/main...feature",
                 "files":[{"filename":"a.kt"}]}
                """.trimIndent()
            ).jsonObject
        )
        assertEquals(2, compare.aheadBy)
        assertEquals(1, compare.filesChanged)
    }
}
