package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.parseCodespaces
import com.sayanthrock.githubrock.data.repository.parseDiscussionNodes
import com.sayanthrock.githubrock.data.repository.parsePackages
import com.sayanthrock.githubrock.data.repository.parseProjectNodes
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubCommunityTest {

    @Test
    fun discussionsParse() {
        val data = Json.parseToJsonElement(
            """
            {"repository":{"hasDiscussionsEnabled":true,"discussions":{"nodes":[
              {"title":"Hello","url":"https://github.com/o/r/discussions/1",
               "updatedAt":"2026-12-19T00:00:00Z","category":{"name":"General"},
               "author":{"login":"someone"},"comments":{"totalCount":3}}]}}}
            """.trimIndent()
        ).jsonObject
        val (enabled, items) = parseDiscussionNodes(data)
        assertEquals(true, enabled)
        assertEquals("Hello", items.single().title)
        assertTrue(items.single().subtitle!!.contains("3 comments"))
    }

    @Test
    fun projectsPackagesCodespacesParse() {
        val data = Json.parseToJsonElement(
            """
            {"repository":{"projectsV2":{"nodes":[
              {"title":"Roadmap","url":"https://github.com/orgs/o/projects/1",
               "closed":false,"updatedAt":"2026-12-19T00:00:00Z",
               "shortDescription":"Plan"}]}}}
            """.trimIndent()
        ).jsonObject
        assertEquals("Roadmap", parseProjectNodes(data).single().title)

        val packages = Json.parseToJsonElement(
            """[{"name":"lib","package_type":"npm","visibility":"public",
                 "html_url":"https://github.com/o/packages/lib",
                 "updated_at":"2026-12-19T00:00:00Z"}]"""
        ).jsonArray.map { it.jsonObject }
        assertEquals("lib", parsePackages(packages).single().title)

        val codespaces = Json.parseToJsonElement(
            """
            {"total_count":1,"codespaces":[
              {"name":"cs1","display_name":"My space","state":"Available",
               "web_url":"https://example.github.dev",
               "repository":{"full_name":"o/r"},
               "last_used_at":"2026-12-19T00:00:00Z"}]}
            """.trimIndent()
        ).jsonObject
        assertEquals("My space", parseCodespaces(codespaces).single().title)
    }
}
