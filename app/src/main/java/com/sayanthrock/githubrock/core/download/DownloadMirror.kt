package com.sayanthrock.githubrock.core.download

import java.net.InetAddress
import java.net.URI

/** User-configured download mirror. Disabled by default; never a silent default. */
data class DownloadMirrorSettings(
    val enabled: Boolean = false,
    val prefix: String = ""
) {
    val isUsable: Boolean get() = enabled && DownloadMirror.validatePrefix(prefix) == null
}

object DownloadMirror {
    const val URL_PLACEHOLDER = "{url}"

    /**
     * Public gh-proxy demo instance from the hunshcn/gh-proxy README. Its format is
     * simply this prefix followed by the full original GitHub URL, for example
     * `https://gh.api.99988866.xyz/https://github.com/owner/repo/releases/download/v1/app.apk`.
     * The README says the demo is a public service under heavy load and asks heavy
     * users to self-deploy, so this is only an opt-in preset: the mirror stays off
     * by default and a self-hosted gh-proxy can be entered as a custom prefix.
     */
    const val GH_PROXY_PRESET_PREFIX = "https://gh.api.99988866.xyz/"
    const val GH_PROXY_PROJECT_URL = "https://github.com/hunshcn/gh-proxy"

    /** ghfast.top: prefix + full original GitHub URL, e.g. https://ghfast.top/https://github.com/... */
    const val GHFAST_PRESET_PREFIX = "https://ghfast.top/"

    /** Public gh-proxy-go instance named in moeyy01/gh-proxy-go README; same prefix format. */
    const val GH_PROXY_GO_PRESET_PREFIX = "https://github.moeyy.xyz/"
    const val GH_PROXY_GO_PROJECT_URL = "https://github.com/moeyy01/gh-proxy-go"

    val publicPresetPrefixes = listOf(GH_PROXY_PRESET_PREFIX, GHFAST_PRESET_PREFIX, GH_PROXY_GO_PRESET_PREFIX)

    /** Hosts gh-proxy can accelerate (release/archive/raw/gist files). */
    private val ghProxyOriginHosts = setOf(
        "github.com", "raw.githubusercontent.com", "gist.githubusercontent.com",
        "codeload.github.com", "objects.githubusercontent.com",
        "release-assets.githubusercontent.com", "github-releases.githubusercontent.com"
    )

    fun isGhProxyPreset(prefix: String): Boolean = isPublicPreset(prefix)

    fun isPublicPreset(prefix: String): Boolean =
        publicPresetPrefixes.any { prefix.trim().trimEnd('/').equals(it.trimEnd('/'), ignoreCase = true) }

    /** Returns a user-readable error, or null when [rawPrefix] is safe to store/use. */
    fun validatePrefix(rawPrefix: String): String? {
        val prefix = rawPrefix.trim()
        if (prefix.isEmpty()) return "Enter a mirror prefix, for example https://mirror.example.com/"
        if (prefix.any { it.isWhitespace() || it.isISOControl() }) return "Mirror prefix must not contain spaces."
        if ('#' in prefix) return "Mirror prefix must not contain a fragment (#)."
        // A query would let the prefix smuggle parameters around the original URL.
        if ('?' in prefix.substringBefore(URL_PLACEHOLDER)) return "Mirror prefix must not contain a query (?)."
        val probe = prefix.replace(URL_PLACEHOLDER, "https://github.com/owner/repo/releases/download/v1/app.apk")
        val uri = runCatching { URI(probe) }.getOrNull() ?: return "Mirror prefix is not a valid URL."
        if (!uri.scheme.equals("https", ignoreCase = true)) return "Mirror must use https:// (http and other schemes are not allowed)."
        if (uri.userInfo != null) return "Mirror prefix must not contain credentials (user@host)."
        val host = uri.host?.lowercase() ?: return "Mirror prefix must contain a host name."
        if (host == "localhost" || host.endsWith(".local") || isPrivateOrLoopback(host)) {
            return "Mirror host must be a public host, not localhost or a private network address."
        }
        if (!host.contains('.')) return "Mirror host must be a full host name, for example mirror.example.com."
        return null
    }

    /**
     * Builds the mirror URL for [originalUrl], or null when mirroring must not be used.
     * Two forms: a prefix containing `{url}` (replaced with the full original URL), or a
     * plain prefix the full original URL is appended to (ghproxy-style). Either way the
     * original file name stays the last path segment, so the saved name is preserved.
     */
    fun buildMirrorUrl(originalUrl: String, settings: DownloadMirrorSettings): String? {
        if (!settings.isUsable) return null
        val original = originalUrl.trim()
        val uri = runCatching { URI(original) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return null
        if (uri.userInfo != null || uri.fragment != null) return null
        val fileName = uri.path?.substringAfterLast('/')?.takeIf(String::isNotBlank) ?: return null
        val prefix = settings.prefix.trim()
        // gh-proxy only accelerates GitHub files; never route forge/other hosts
        // through the public demo preset (a custom self-hosted prefix is the
        // user's own choice and keeps the generic behaviour).
        if (isPublicPreset(prefix) && uri.host.lowercase() !in ghProxyOriginHosts) return null
        val built = if (URL_PLACEHOLDER in prefix) {
            prefix.replace(URL_PLACEHOLDER, original)
        } else {
            prefix.trimEnd('/') + "/" + original
        }
        val builtUri = runCatching { URI(built) }.getOrNull() ?: return null
        if (!builtUri.scheme.equals("https", ignoreCase = true) || builtUri.userInfo != null) return null
        // Host-confusion guard: the mirror must actually be a different host than the
        // origin, otherwise the "fallback" is just the same failing/confused endpoint.
        if (builtUri.host.equals(uri.host, ignoreCase = true)) return null
        if (!builtUri.path.orEmpty().endsWith("/$fileName")) return null
        return built
    }

    /** Candidate order: original first, mirror only as fallback after primary failure. */
    fun candidateUrls(originalUrl: String, settings: DownloadMirrorSettings): List<String> =
        listOfNotNull(originalUrl.trim().takeIf(String::isNotBlank), buildMirrorUrl(originalUrl, settings)).distinct()

    /**
     * Label shown with the download so the source is never hidden. Mirror content is
     * explicitly unverified unless a SHA-256 (expected value or checksum file from the
     * original release) will be checked by DownloadWorker before install is offered.
     */
    fun sourceLabel(originalUrl: String, mirrorUrl: String?, expectedSha256: String?, checksumUrl: String?): String {
        val originHost = runCatching { URI(originalUrl).host }.getOrNull() ?: "original source"
        if (mirrorUrl == null) return "Source: $originHost"
        val mirrorHost = runCatching { URI(mirrorUrl).host }.getOrNull() ?: "mirror"
        val verification = if (!expectedSha256.isNullOrBlank() || !checksumUrl.isNullOrBlank()) {
            "SHA-256 verified before install"
        } else {
            "unverified mirror content — no SHA-256 available; review before installing"
        }
        return "Source: $originHost · Mirror fallback: $mirrorHost ($verification)"
    }

    fun isPrivateOrLoopback(host: String): Boolean {
        // Only literal IPs are classified here; DNS names are not resolved (no lookup on
        // the settings path, and resolution could be attacker-controlled anyway).
        val literal = host.removeSurrounding("[", "]")
        val isIpLiteral = literal.all { it.isDigit() || it == '.' } || ':' in literal
        if (!isIpLiteral) return false
        val address = runCatching { InetAddress.getByName(literal) }.getOrNull() ?: return true
        return address.isLoopbackAddress || address.isSiteLocalAddress ||
            address.isLinkLocalAddress || address.isAnyLocalAddress || address.isMulticastAddress
    }
}

/**
 * Token isolation for downloads: GitHub credentials may only ever be sent to GitHub's
 * own API/download hosts. Every other host — mirrors, forges, redirect targets — gets
 * Authorization/Cookie stripped before the request leaves the device.
 */
object DownloadTokenPolicy {
    private val githubHosts = setOf(
        "api.github.com", "github.com", "uploads.github.com",
        "objects.githubusercontent.com", "release-assets.githubusercontent.com",
        "github-releases.githubusercontent.com", "codeload.github.com"
    )

    fun maySendGitHubToken(host: String?): Boolean {
        val normalized = host?.lowercase()?.removeSuffix(".") ?: return false
        return normalized in githubHosts
    }

    fun shouldStripCredentials(host: String?): Boolean = !maySendGitHubToken(host)
}
