package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.repository.formatPagesTimeIst
import com.sayanthrock.githubrock.data.repository.pagesErrorMessage
import com.sayanthrock.githubrock.data.repository.parsePagesBuild
import com.sayanthrock.githubrock.data.repository.parsePagesSite
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GitHubPagesTest {

    @Test
    fun siteParsingReadsStatusSourceDomainAndHttps() {
        val site = parsePagesSite(
            Json.parseToJsonElement(
                """
                {"status":"built","html_url":"https://example.github.io/repo/",
                 "build_type":"legacy","source":{"branch":"main","path":"/docs"},
                 "cname":"example.com","https_enforced":true,"public":true,
                 "https_certificate":{"state":"approved"}}
                """.trimIndent()
            ).jsonObject
        )
        assertEquals("built", site.status)
        assertEquals("https://example.github.io/repo/", site.htmlUrl)
        assertEquals("main", site.sourceBranch)
        assertEquals("/docs", site.sourcePath)
        assertEquals("example.com", site.customDomain)
        assertEquals(true, site.httpsEnforced)
        assertEquals("approved", site.httpsCertificateState)
    }

    @Test
    fun buildParsingReadsErrorAndIstTime() {
        val build = parsePagesBuild(
            Json.parseToJsonElement(
                """
                {"id":9,"status":"errored","created_at":"2026-12-19T13:30:00Z",
                 "updated_at":"2026-12-19T13:31:00Z","commit":"abc",
                 "error":{"message":"Page build failed."}}
                """.trimIndent()
            ).jsonObject
        )
        assertEquals("errored", build.status)
        assertEquals("Page build failed.", build.errorMessage)
        assertEquals("19 Dec 2026 · 7:01 pm IST", formatPagesTimeIst(build.updatedAt))
    }

    @Test
    fun errorsAreHonest() {
        assertTrue(pagesErrorMessage(404, null).contains("No GitHub Pages site"))
        assertTrue(
            pagesErrorMessage(403, "Resource not accessible by integration")
                .contains("Pages write permission")
        )
        assertTrue(pagesErrorMessage(409, null).contains("already enabled"))
    }
}
