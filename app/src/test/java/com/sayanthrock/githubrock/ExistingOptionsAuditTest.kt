package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.network.RemoteImagePolicy
import com.sayanthrock.githubrock.data.settings.RemoteImageAnimation
import com.sayanthrock.githubrock.data.settings.RemoteImageCategory
import com.sayanthrock.githubrock.data.settings.RemoteImageNetworkPolicy
import com.sayanthrock.githubrock.data.settings.RemoteImageOverride
import com.sayanthrock.githubrock.data.settings.RemoteImageQuality
import com.sayanthrock.githubrock.data.settings.RemoteImageSettings
import com.sayanthrock.githubrock.data.settings.RemoteImageSize
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Existing-options audit: remote-image settings must really block loads. */
class ExistingOptionsAuditTest {

    private fun url(value: String) = value.toHttpUrl()

    @Test fun imageUrlsAreCategorised() {
        assertEquals(
            RemoteImageCategory.Avatars,
            RemoteImagePolicy.categoryFor(url("https://avatars.githubusercontent.com/u/1?v=4")),
        )
        assertEquals(
            RemoteImageCategory.RepositoryArtwork,
            RemoteImagePolicy.categoryFor(url("https://opengraph.githubassets.com/1/owner/repo")),
        )
        assertEquals(
            RemoteImageCategory.ProfileRepository,
            RemoteImagePolicy.categoryFor(url("https://example.com/banner.png")),
        )
    }

    @Test fun showRemoteImagesOffBlocksEveryCategory() {
        val off = RemoteImageSettings(allEnabled = false)
        assertTrue(RemoteImagePolicy.shouldBlock(off, url("https://avatars.githubusercontent.com/u/1"), true))
        assertTrue(RemoteImagePolicy.shouldBlock(off, url("https://opengraph.githubassets.com/1/o/r"), true))
        assertTrue(RemoteImagePolicy.shouldBlock(off, url("https://example.com/readme.png"), true))
    }

    @Test fun categoryOverrideCanReEnableOneCategory() {
        val settings = RemoteImageSettings(
            allEnabled = false,
            avatarOverride = RemoteImageOverride.Enabled,
        )
        assertFalse(RemoteImagePolicy.shouldBlock(settings, url("https://avatars.githubusercontent.com/u/1"), true))
        assertTrue(RemoteImagePolicy.shouldBlock(settings, url("https://example.com/readme.png"), true))
    }

    @Test fun wifiOnlyBlocksMeteredNetwork() {
        val settings = RemoteImageSettings(networkPolicy = RemoteImageNetworkPolicy.WifiOnly)
        assertTrue(RemoteImagePolicy.shouldBlock(settings, url("https://example.com/a.png"), false))
        assertFalse(RemoteImagePolicy.shouldBlock(settings, url("https://example.com/a.png"), true))
    }

    @Test fun animationBlockStopsGifsOnly() {
        val settings = RemoteImageSettings(animation = RemoteImageAnimation.Block)
        assertTrue(RemoteImagePolicy.shouldBlock(settings, url("https://example.com/a.gif"), true))
        assertFalse(RemoteImagePolicy.shouldBlock(settings, url("https://example.com/a.png"), true))
    }

    @Test fun avatarSizeCombinesSizeAndQuality() {
        assertEquals(128, RemoteImagePolicy.effectiveAvatarSizePx(RemoteImageSettings()))
        assertEquals(
            64,
            RemoteImagePolicy.effectiveAvatarSizePx(
                RemoteImageSettings(size = RemoteImageSize.Small),
            ),
        )
        assertEquals(
            32,
            RemoteImagePolicy.effectiveAvatarSizePx(
                RemoteImageSettings(
                    size = RemoteImageSize.Small,
                    quality = RemoteImageQuality.Low,
                ),
            ),
        )
        assertEquals(
            64,
            RemoteImagePolicy.effectiveAvatarSizePx(
                RemoteImageSettings(quality = RemoteImageQuality.Low),
            ),
        )
        assertEquals(
            256,
            RemoteImagePolicy.effectiveAvatarSizePx(
                RemoteImageSettings(quality = RemoteImageQuality.High),
            ),
        )
        assertEquals(
            512,
            RemoteImagePolicy.effectiveAvatarSizePx(
                RemoteImageSettings(
                    size = RemoteImageSize.Large,
                    quality = RemoteImageQuality.High,
                ),
            ),
        )
    }

    @Test fun avatarUrlSizeIsSetAndOtherParametersKept() {
        val rewritten = RemoteImagePolicy.rewriteAvatarUrl(
            RemoteImageSettings(),
            url("https://avatars.githubusercontent.com/u/1?v=4&s=460"),
        )
        assertEquals("128", rewritten.queryParameter("s"))
        assertEquals("4", rewritten.queryParameter("v"))

        val added = RemoteImagePolicy.rewriteAvatarUrl(
            RemoteImageSettings(
                size = RemoteImageSize.Large,
                quality = RemoteImageQuality.High,
            ),
            url("https://avatars.example.com/u/1?v=4"),
        )
        assertEquals("512", added.queryParameter("s"))
        assertEquals("4", added.queryParameter("v"))
    }

    @Test fun nonAvatarUrlsAreUnchanged() {
        val banner = url("https://example.com/banner.png?s=999")
        assertEquals(banner, RemoteImagePolicy.rewriteAvatarUrl(RemoteImageSettings(), banner))
        val artwork = url("https://opengraph.githubassets.com/1/owner/repo")
        assertEquals(artwork, RemoteImagePolicy.rewriteAvatarUrl(RemoteImageSettings(), artwork))
    }

    @Test fun defaultsAllowImages() {
        assertFalse(
            RemoteImagePolicy.shouldBlock(
                RemoteImageSettings(),
                url("https://avatars.githubusercontent.com/u/1"),
                false,
            ),
        )
    }
}
