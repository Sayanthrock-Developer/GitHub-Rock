package com.sayanthrock.githubrock.core.download

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadMirrorTest {
    private val original = "https://github.com/owner/repo/releases/download/v1.2.3/app-v1.2.3.apk"
    private val enabled = DownloadMirrorSettings(enabled = true, prefix = "https://mirror.example.com/")

    @Test fun disabledByDefaultAndNoMirrorUrl() {
        assertFalse(DownloadMirrorSettings().enabled)
        assertNull(DownloadMirror.buildMirrorUrl(original, DownloadMirrorSettings()))
        assertEquals(listOf(original), DownloadMirror.candidateUrls(original, DownloadMirrorSettings()))
    }

    @Test fun prefixAppendsOriginalAndPreservesFileName() {
        val built = DownloadMirror.buildMirrorUrl(original, enabled)
        assertEquals("https://mirror.example.com/$original", built)
        assertTrue(built!!.endsWith("/app-v1.2.3.apk"))
        // Original is always tried first; mirror is only the fallback.
        assertEquals(listOf(original, built), DownloadMirror.candidateUrls(original, enabled))
    }

    @Test fun placeholderForm() {
        val settings = DownloadMirrorSettings(true, "https://mirror.example.com/proxy/{url}")
        assertEquals("https://mirror.example.com/proxy/$original", DownloadMirror.buildMirrorUrl(original, settings))
    }

    @Test fun rejectsUnsafePrefixes() {
        listOf(
            "http://mirror.example.com/",
            "ftp://mirror.example.com/",
            "https://user:pass@mirror.example.com/",
            "https://mirror.example.com/#fragment",
            "https://mirror.example.com/?token=1",
            "https://localhost/",
            "https://127.0.0.1/",
            "https://192.168.1.10/",
            "https://10.0.0.5/",
            "https://mirror/",
            "not a url",
            ""
        ).forEach { assertNotNull(it, DownloadMirror.validatePrefix(it)) }
        assertNull(DownloadMirror.validatePrefix("https://mirror.example.com/"))
    }

    @Test fun rejectsNonHttpsOrCredentialedOriginalAndSameHostMirror() {
        assertNull(DownloadMirror.buildMirrorUrl("http://github.com/a/b/app.apk", enabled))
        assertNull(DownloadMirror.buildMirrorUrl("https://user@github.com/a/b/app.apk", enabled))
        val sameHost = DownloadMirrorSettings(true, "https://github.com/proxy/")
        assertNull(DownloadMirror.buildMirrorUrl(original, sameHost))
    }

    @Test fun sourceLabelShowsMirrorAndVerificationState() {
        val mirror = DownloadMirror.buildMirrorUrl(original, enabled)
        val unverified = DownloadMirror.sourceLabel(original, mirror, null, null)
        assertTrue(unverified.contains("github.com"))
        assertTrue(unverified.contains("mirror.example.com"))
        assertTrue(unverified.contains("unverified"))
        val verified = DownloadMirror.sourceLabel(original, mirror, "abc123", null)
        assertTrue(verified.contains("SHA-256 verified"))
        assertEquals("Source: github.com", DownloadMirror.sourceLabel(original, null, null, null))
    }

    @Test fun tokenOnlyForGitHubHosts() {
        assertTrue(DownloadTokenPolicy.maySendGitHubToken("api.github.com"))
        assertTrue(DownloadTokenPolicy.maySendGitHubToken("objects.githubusercontent.com"))
        // Mirrors, forges and look-alike hosts never receive the token.
        listOf("mirror.example.com", "codeberg.org", "github.com.evil.example", "evilgithub.com", null)
            .forEach { assertTrue(it.toString(), DownloadTokenPolicy.shouldStripCredentials(it)) }
    }

    @Test fun unsafeRedirectsBlocked() {
        assertTrue(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "/releases/download/v1/app.apk"))
        assertTrue(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "https://objects.githubusercontent.com/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "http://mirror.example.com/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "https://user@mirror.example.com/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "https://127.0.0.1/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "//192.168.0.1/app.apk"))
    }
}
