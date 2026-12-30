package com.sayanthrock.githubrock.core.network

import com.sayanthrock.githubrock.data.settings.RemoteImageAnimation
import com.sayanthrock.githubrock.data.settings.RemoteImageCategory
import com.sayanthrock.githubrock.data.settings.RemoteImageNetworkPolicy
import com.sayanthrock.githubrock.data.settings.RemoteImageQuality
import com.sayanthrock.githubrock.data.settings.RemoteImageSettings
import com.sayanthrock.githubrock.data.settings.RemoteImageSize
import java.io.IOException
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Enforces the saved remote-image settings on every image request the app
 * makes through Coil, including avatars, repository artwork, profile
 * pictures and images inside README / issue / pull-request Markdown.
 *
 * Before this, "Show remote images" OFF only hid images on a few screens
 * (Home, Explore, repository artwork components); account switcher,
 * profile, logout sheet, repository hub/showcase and Markdown images still
 * loaded over the network, and the per-category / Wi-Fi-only / animation
 * settings were stored but never read by any image loader.
 */
object RemoteImagePolicy {

    /** Best-effort category for a remote image URL, from its host/path. */
    fun categoryFor(url: HttpUrl): RemoteImageCategory {
        val host = url.host.lowercase()
        val path = url.encodedPath.lowercase()
        return when {
            host == "avatars.githubusercontent.com" || host.startsWith("avatars.") ||
                path.contains("/avatars/") -> RemoteImageCategory.Avatars
            host == "opengraph.githubassets.com" ||
                host == "repository-images.githubusercontent.com" ||
                path.contains("opengraph") -> RemoteImageCategory.RepositoryArtwork
            else -> RemoteImageCategory.ProfileRepository
        }
    }

    /**
     * True when this request must not leave the device under [settings].
     * [onUnmeteredNetwork] is true on Wi-Fi/Ethernet (or unknown), false on
     * a metered/mobile connection.
     */
    fun shouldBlock(
        settings: RemoteImageSettings,
        url: HttpUrl,
        onUnmeteredNetwork: Boolean,
    ): Boolean {
        if (!settings.isEnabled(categoryFor(url))) return true
        if (settings.networkPolicy == RemoteImageNetworkPolicy.WifiOnly &&
            !onUnmeteredNetwork
        ) return true
        if (settings.animation == RemoteImageAnimation.Block &&
            url.encodedPath.lowercase().endsWith(".gif")
        ) return true
        return false
    }

    /**
     * Avatar pixel size the saved size + quality choices ask GitHub for:
     * size sets the base (Small 64, Medium 128, Large 256) and quality
     * scales it (Low half, Balanced unchanged, High double), capped to
     * 32..512 so a choice can neither blur to nothing nor fetch huge files.
     */
    fun effectiveAvatarSizePx(settings: RemoteImageSettings): Int {
        val base = when (settings.size) {
            RemoteImageSize.Small -> 64
            RemoteImageSize.Medium -> 128
            RemoteImageSize.Large -> 256
        }
        val scaled = when (settings.quality) {
            RemoteImageQuality.Low -> base / 2
            RemoteImageQuality.Balanced -> base
            RemoteImageQuality.High -> base * 2
        }
        return scaled.coerceIn(32, 512)
    }

    /**
     * Applies [effectiveAvatarSizePx] to GitHub avatar URLs through their
     * documented `s=` size parameter, replacing any existing value and
     * keeping other parameters (such as `v=`). Non-avatar hosts are
     * returned unchanged: no size parameter is invented for them, so
     * quality/size honestly affect GitHub avatars only.
     */
    fun rewriteAvatarUrl(settings: RemoteImageSettings, url: HttpUrl): HttpUrl {
        val host = url.host.lowercase()
        if (host != "avatars.githubusercontent.com" && !host.startsWith("avatars.")) {
            return url
        }
        return url.newBuilder()
            .setQueryParameter("s", effectiveAvatarSizePx(settings).toString())
            .build()
    }
}

/**
 * OkHttp interceptor for the Coil image client. Blocked requests fail
 * locally with [IOException] so Compose shows its placeholder/initials
 * instead of fetching the image.
 */
class RemoteImageInterceptor(
    private val settings: () -> RemoteImageSettings,
    private val onUnmeteredNetwork: () -> Boolean,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val current = settings()
        if (RemoteImagePolicy.shouldBlock(current, request.url, onUnmeteredNetwork())) {
            throw IOException("Remote image blocked by your GitHub Rock image settings")
        }
        val rewritten = RemoteImagePolicy.rewriteAvatarUrl(current, request.url)
        val sized = if (rewritten == request.url) {
            request
        } else {
            request.newBuilder().url(rewritten).build()
        }
        val effective = if (current.cacheImages) {
            sized
        } else {
            sized.newBuilder().header("Cache-Control", "no-cache").build()
        }
        val response = chain.proceed(effective)
        return if (current.cacheImages) {
            response
        } else {
            response.newBuilder().header("Cache-Control", "no-store").build()
        }
    }
}
