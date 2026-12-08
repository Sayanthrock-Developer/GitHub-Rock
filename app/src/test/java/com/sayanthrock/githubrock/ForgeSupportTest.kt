package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.forge.ForgeHosts
import com.sayanthrock.githubrock.core.forge.ForgeUrlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ForgeSupportTest {
    @Test fun parsesCodebergUrl() {
        val ref = ForgeUrlParser.parse("https://codeberg.org/owner/app")
        assertEquals("codeberg.org", ref?.host)
        assertEquals("owner", ref?.owner)
        assertEquals("app", ref?.repository)
        assertEquals("https://codeberg.org/owner/app", ref?.sourceUrl)
        assertEquals("https://codeberg.org/api/v1", ref?.apiBase)
    }

    @Test fun parsesSelfHostedUrlOnlyWhenHostRegistered() {
        assertNull(ForgeUrlParser.parse("https://git.example.com/owner/app"))
        val ref = ForgeUrlParser.parse("https://git.example.com/owner/app.git", setOf("git.example.com"))
        assertEquals("git.example.com", ref?.host)
        assertEquals("app", ref?.repository)
    }

    @Test fun rejectsGitHubAndInvalidUrls() {
        assertNull(ForgeUrlParser.parse("https://github.com/owner/app"))
        assertNull(ForgeUrlParser.parse("https://codeberg.org/owner"))
        assertNull(ForgeUrlParser.parse("not a url"))
        assertNull(ForgeUrlParser.parse(""))
    }

    @Test fun normalizesHosts() {
        assertEquals("git.example.com", ForgeHosts.normalizeHost("https://git.example.com/"))
        assertEquals("git.example.com", ForgeHosts.normalizeHost("git.example.com"))
        assertNull(ForgeHosts.normalizeHost(""))
        assertNull(ForgeHosts.normalizeHost(null))
    }
}
