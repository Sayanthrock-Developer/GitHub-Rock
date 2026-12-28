package com.sayanthrock.githubrock.core.network

import com.sayanthrock.githubrock.data.settings.RemoteImageAnimation
import com.sayanthrock.githubrock.data.settings.RemoteImageCategory
import com.sayanthrock.githubrock.data.settings.RemoteImageNetworkPolicy
import com.sayanthrock.githubrock.data.settings.RemoteImageSettings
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
}

/**
 * OkHttp interceptor for the Coil image client. Blocked requests fail
 * locally with [IOException] so Compose shows its placeholder/initials
 * instead of fetching the image.
 */
class RemoteImageInterceptor(
    private val settings: () -> RemoteImageSettings?,
    private val onUnmeteredNetwork: () -> Boolean,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        // Settings not read yet: fail closed rather than fetch under default values.
        val current = settings()
            ?: throw IOException("Remote image blocked until your GitHub Rock image settings load")
        if (RemoteImagePolicy.shouldBlock(current, request.url, onUnmeteredNetwork())) {
            throw IOException("Remote image blocked by your GitHub Rock image settings")
        }
        val effective = if (current.cacheImages) {
            request
        } else {
            request.newBuilder().header("Cache-Control", "no-cache").build()
        }
        val response = chain.proceed(effective)
        return if (current.cacheImages) {
            response
        } else {
            response.newBuilder().header("Cache-Control", "no-store").build()
        }
    }
}
