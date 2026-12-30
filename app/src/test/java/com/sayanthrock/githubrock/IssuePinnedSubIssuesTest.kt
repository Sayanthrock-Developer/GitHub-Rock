package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.parseIssueHierarchy
import com.sayanthrock.githubrock.data.repository.parseIssueReference
import com.sayanthrock.githubrock.data.repository.parsePinnedIssues
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class IssuePinnedSubIssuesTest {
    private fun issueJson(number: Int, state: String = "OPEN") = """
        {"id":"I_$number","databaseId":${1000 + number},"number":$number,
         "title":"Issue $number","state":"$state",
         "url":"https://github.com/owner/repo/issues/$number",
         "updatedAt":"2026-12-30T00:00:00Z","author":{"login":"octocat"},
         "comments":{"totalCount":2},
         "labels":{"nodes":[{"name":"bug","color":"d73a4a"}]},
         "repository":{"nameWithOwner":"owner/repo"}}
    """.trimIndent()

    @Test fun parsePinnedIssuesReadsGraphQlNodes() {
        val data = Json.parseToJsonElement(
            """{"repository":{"pinnedIssues":{"nodes":[{"issue":${issueJson(7)}}]}}}"""
        ).jsonObject
        val pinned = parsePinnedIssues(data)
        assertEquals(1, pinned.size)
        assertEquals(7, pinned.single().issue.number)
        assertEquals("I_7", pinned.single().issue.nodeId)
        assertEquals(1007L, pinned.single().issue.id)
        assertEquals("open", pinned.single().issue.state)
        assertEquals("owner/repo", pinned.single().repositoryFullName)
        assertEquals("bug", pinned.single().issue.labels.single().name)
        assertTrue(parsePinnedIssues(null).isEmpty())
    }

    @Test fun parseIssueHierarchyReadsParentSubIssuesAndSummary() {
        val data = Json.parseToJsonElement(
            """{"repository":{"issue":{
                "parent":${issueJson(1)},
                "subIssues":{"totalCount":2,"nodes":[${issueJson(2)},${issueJson(3, "CLOSED")}]},
                "subIssuesSummary":{"total":2,"completed":1}
            }}}"""
        ).jsonObject
        val hierarchy = parseIssueHierarchy(data)
        assertEquals(1, hierarchy?.parent?.issue?.number)
        assertEquals(listOf(2, 3), hierarchy?.subIssues?.map { it.issue.number })
        assertEquals(2, hierarchy?.total)
        assertEquals(1, hierarchy?.completed)
        assertNull(parseIssueHierarchy(null))
    }

    @Test fun parseIssueHierarchyHandlesNoParent() {
        val data = Json.parseToJsonElement(
            """{"repository":{"issue":{"parent":null,
                "subIssues":{"totalCount":0,"nodes":[]},
                "subIssuesSummary":{"total":0,"completed":0}}}}"""
        ).jsonObject
        val hierarchy = parseIssueHierarchy(data)
        assertNull(hierarchy?.parent)
        assertTrue(hierarchy?.subIssues?.isEmpty() == true)
    }

    @Test fun parseIssueReferenceAcceptsNumberOwnerRepoAndLink() {
        assertEquals(Triple("me", "app", 12), parseIssueReference("12", "me", "app"))
        assertEquals(Triple("me", "app", 12), parseIssueReference("#12", "me", "app"))
        assertEquals(
            Triple("other", "lib", 5),
            parseIssueReference("other/lib#5", "me", "app")
        )
        assertEquals(
            Triple("other", "lib", 5),
            parseIssueReference("https://github.com/other/lib/issues/5", "me", "app")
        )
        // Pull requests and junk cannot be sub-issues.
        assertNull(parseIssueReference("https://github.com/other/lib/pull/5", "me", "app"))
        assertNull(parseIssueReference("not an issue", "me", "app"))
        assertNull(parseIssueReference("0", "me", "app"))
        assertNull(parseIssueReference("", "me", "app"))
    }
}
