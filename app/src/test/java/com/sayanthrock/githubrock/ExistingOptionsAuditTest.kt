package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.network.RemoteImagePolicy
import com.sayanthrock.githubrock.data.settings.RemoteImageAnimation
import com.sayanthrock.githubrock.data.settings.RemoteImageCategory
import com.sayanthrock.githubrock.data.settings.RemoteImageNetworkPolicy
import com.sayanthrock.githubrock.data.settings.RemoteImageOverride
import com.sayanthrock.githubrock.data.settings.RemoteImageSettings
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
