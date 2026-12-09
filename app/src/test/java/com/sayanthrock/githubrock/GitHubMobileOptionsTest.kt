package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.parseProjects
import com.sayanthrock.githubrock.ui.screens.formatIst
import com.sayanthrock.githubrock.ui.screens.friendlyError
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubMobileOptionsTest {
    @Test fun formatIstConvertsUtcToIndianTime() {
        assertEquals("09 Dec 2026, 8:50 AM IST", formatIst("2026-12-09T03:20:00Z"))
        assertEquals("—", formatIst(""))
        assertEquals("not-a-date", formatIst("not-a-date"))
    }

    @Test fun parseProjectsReadsGraphQlNodes() {
        val data = Json.parseToJsonElement(
            """{"repository":{"projectsV2":{"nodes":[{"id":"PVT_1","title":"Roadmap","number":3},{"title":"Missing id"}]}}}"""
        ).jsonObject
        val projects = parseProjects(data)
        assertEquals(1, projects.size)
        assertEquals("Roadmap", projects.single().title)
        assertEquals(3, projects.single().number)
        assertTrue(parseProjects(null).isEmpty())
    }

    @Test fun friendlyErrorExplainsPermissionFailures() {
        assertTrue(friendlyError(RuntimeException("HTTP 403")).contains("permission"))
        assertTrue(friendlyError(RuntimeException("HTTP 404")).contains("could not find"))
    }
}
