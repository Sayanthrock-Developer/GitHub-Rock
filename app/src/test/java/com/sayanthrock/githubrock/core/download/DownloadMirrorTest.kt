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
        // Selected mirror first; original is the fallback.
        assertEquals(listOf(built, original), DownloadMirror.candidateUrls(original, enabled))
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
        assertTrue(DownloadTokenPolicy.maySendGitHubToken("raw.githubusercontent.com"))
        assertFalse(DownloadTokenPolicy.maySendGitHubToken("objects.githubusercontent.com"))
        assertFalse(DownloadTokenPolicy.maySendGitHubToken("release-assets.githubusercontent.com"))
        // Mirrors, forges and look-alike hosts never receive the token.
        listOf("mirror.example.com", "codeberg.org", "github.com.evil.example", "evilgithub.com", null)
            .forEach { assertTrue(it.toString(), DownloadTokenPolicy.shouldStripCredentials(it)) }
    }

    @Test fun ghProxyPresetBuildsReadmeFormatAndStaysOptIn() {
        // Still off by default: the preset alone never enables mirroring.
        assertNull(DownloadMirror.buildMirrorUrl(original, DownloadMirrorSettings(prefix = DownloadMirror.GH_PROXY_PRESET_PREFIX)))
        assertNull(DownloadMirror.validatePrefix(DownloadMirror.GH_PROXY_PRESET_PREFIX))
        assertTrue(DownloadMirror.isGhProxyPreset(DownloadMirror.GH_PROXY_PRESET_PREFIX))
        assertTrue(DownloadMirror.isGhProxyPreset("https://gh.api.99988866.xyz"))
        val settings = DownloadMirrorSettings(true, DownloadMirror.GH_PROXY_PRESET_PREFIX)
        val built = DownloadMirror.buildMirrorUrl(original, settings)
        assertEquals("https://gh.api.99988866.xyz/$original", built)
        assertEquals(listOf(built, original), DownloadMirror.candidateUrls(original, settings))
        // Token is never sent to the proxy host, and source stays honest.
        assertTrue(DownloadTokenPolicy.shouldStripCredentials("gh.api.99988866.xyz"))
        assertTrue(DownloadMirror.sourceLabel(original, built, null, null).contains("unverified"))
        assertTrue(DownloadMirror.sourceLabel(original, built, null, null).contains("fallback"))
        assertTrue(DownloadMirror.sourceLabel(original, built, "abc123", null).contains("SHA-256 verified"))
    }

    @Test fun ghProxyPresetOnlyForGitHubHosts() {
        val settings = DownloadMirrorSettings(true, DownloadMirror.GH_PROXY_PRESET_PREFIX)
        assertNull(DownloadMirror.buildMirrorUrl("https://codeberg.org/owner/repo/releases/download/v1/app.apk", settings))
        assertNotNull(DownloadMirror.buildMirrorUrl("https://raw.githubusercontent.com/owner/repo/main/app.apk", settings))
        // A custom self-hosted prefix keeps generic behaviour for other hosts.
        assertNotNull(DownloadMirror.buildMirrorUrl("https://codeberg.org/owner/repo/releases/download/v1/app.apk", enabled))
    }

    @Test fun unsafeRedirectsBlocked() {
        assertTrue(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "/releases/download/v1/app.apk"))
        assertTrue(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "https://objects.githubusercontent.com/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "http://mirror.example.com/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "https://user@mirror.example.com/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "https://127.0.0.1/app.apk"))
        assertFalse(MirrorSafeDownloadInterceptor.isSafeRedirect(original, "//192.168.0.1/app.apk"))
    }

    @Test fun selectionPresetsAndLegacyMigration() {
        assertEquals(DownloadMirror.DIRECT_ID, DownloadMirrorSettings().effectiveSelectionId)
        assertNull(DownloadMirrorSettings().resolvedPrefix)
        // Legacy enabled gh-proxy prefix migrates to its preset selection.
        val legacy = DownloadMirrorSettings(true, DownloadMirror.GH_PROXY_PRESET_PREFIX)
        assertEquals("gh_api_99988866_xyz", legacy.effectiveSelectionId)
        assertEquals(DownloadMirror.GH_PROXY_PRESET_PREFIX, legacy.resolvedPrefix)
        val legacyCustom = DownloadMirrorSettings(true, "https://mirror.example.com/")
        assertEquals(DownloadMirror.CUSTOM_ID, legacyCustom.effectiveSelectionId)
        assertEquals("https://mirror.example.com/", legacyCustom.resolvedPrefix)
        // Every listed community mirror is present, in screenshot order.
        assertEquals(
            listOf("ghfast.top", "github.moeyy.xyz", "gh-proxy.com", "ghps.cc",
                "gh.api.99988866.xyz", "fastly.jsdelivr.net"),
            DownloadMirror.communityPresets.map { it.label }
        )
        val ghfast = DownloadMirrorSettings(selectionId = "ghfast_top")
        assertEquals("https://ghfast.top/$original", DownloadMirror.buildMirrorUrl(original, ghfast))
        // Presets never route non-GitHub hosts; jsDelivr never rewrites assets.
        assertNull(DownloadMirror.buildMirrorUrl(
            "https://codeberg.org/owner/repo/releases/download/v1/app.apk", ghfast))
        assertNull(DownloadMirrorSettings(selectionId = "fastly_jsdelivr_net").resolvedPrefix)
    }

    @Test fun pickFastestUsesPersistedFastest() {
        val pick = DownloadMirrorSettings(
            selectionId = DownloadMirror.PICK_FASTEST_ID, fastestId = "gh_proxy_com")
        assertEquals("https://gh-proxy.com/", pick.resolvedPrefix)
        assertNull(DownloadMirrorSettings(
            selectionId = DownloadMirror.PICK_FASTEST_ID,
            fastestId = DownloadMirror.DIRECT_ID).resolvedPrefix)
        assertNull(DownloadMirrorSettings(
            selectionId = DownloadMirror.PICK_FASTEST_ID).resolvedPrefix)
    }

    @Test fun signedQueryAndEncodedNames() {
        // Signed URLs are never leaked to a mirror.
        assertNull(DownloadMirror.buildMirrorUrl("$original?sig=secret", enabled))
        // Percent-encoded names stay encoded and still mirror.
        val encoded = "https://github.com/owner/repo/releases/download/v1/my%20app.apk"
        assertEquals("https://mirror.example.com/$encoded",
            DownloadMirror.buildMirrorUrl(encoded, enabled))
    }

    @Test fun probeUrlsAndFastestParsing() {
        assertEquals(MirrorProbe.PROBE_ORIGINAL_URL,
            MirrorProbe.probeUrl(DownloadMirror.DIRECT_ID, ""))
        assertEquals("https://ghfast.top/" + MirrorProbe.PROBE_ORIGINAL_URL,
            MirrorProbe.probeUrl("ghfast_top", ""))
        assertEquals("https://mirror.example.com/" + MirrorProbe.PROBE_ORIGINAL_URL,
            MirrorProbe.probeUrl(DownloadMirror.CUSTOM_ID, "https://mirror.example.com/"))
        assertNull(MirrorProbe.probeUrl(DownloadMirror.CUSTOM_ID, "http://mirror.example.com/"))
        val results = listOf(
            MirrorProbeResult(DownloadMirror.DIRECT_ID, 57),
            MirrorProbeResult("ghfast_top", null),
            MirrorProbeResult("gh_proxy_com", 70),
            MirrorProbeResult("fastly_jsdelivr_net", 40)
        )
        // jsDelivr is fastest but cannot serve release assets, so Direct wins.
        assertEquals(DownloadMirror.DIRECT_ID, MirrorProbe.fastestId(results))
        assertEquals("(down)", MirrorProbeResult("ghfast_top", null).label(false))
        assertTrue(MirrorProbeResult("gh_proxy_com", 70).label(true).contains("fastest"))
        assertNull(
            MirrorProbe.fastestId(
                listOf(
                    MirrorProbeResult(DownloadMirror.DIRECT_ID, null),
                    MirrorProbeResult("ghfast_top", null),
                    MirrorProbeResult("fastly_jsdelivr_net", 25)
                )
            )
        )
    }
}
