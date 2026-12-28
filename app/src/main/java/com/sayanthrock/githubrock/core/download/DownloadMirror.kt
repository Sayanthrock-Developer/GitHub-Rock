package com.sayanthrock.githubrock.core.download

import java.net.InetAddress
import java.net.URI

/**
 * Persisted Download Mirror selection. Direct GitHub is the default; a mirror is
 * only ever used after the user picks one on the Download Mirror screen.
 * [enabled]/[prefix] are the pre-screen legacy fields, kept so existing installs
 * migrate: a legacy enabled prefix becomes that preset (or Custom) selection.
 */
data class DownloadMirrorSettings(
    val enabled: Boolean = false,
    val prefix: String = "",
    /** One of [DownloadMirror] selection ids; blank = derive from legacy fields. */
    val selectionId: String = "",
    val customPrefix: String = "",
    /** Fastest mirror id found by the last real Pick-fastest probe, if any. */
    val fastestId: String? = null
) {
    val effectiveSelectionId: String
        get() = when {
            selectionId.isNotBlank() -> selectionId
            !enabled || prefix.isBlank() -> DownloadMirror.DIRECT_ID
            else -> DownloadMirror.presetForPrefix(prefix)?.id ?: DownloadMirror.CUSTOM_ID
        }
    val effectiveCustomPrefix: String get() = customPrefix.ifBlank { prefix }
    /** Prefix downloads should use now, or null for Direct GitHub. */
    val resolvedPrefix: String?
        get() = when (val id = effectiveSelectionId) {
            DownloadMirror.DIRECT_ID -> null
            DownloadMirror.PICK_FASTEST_ID -> when (fastestId) {
                null, DownloadMirror.DIRECT_ID -> null
                DownloadMirror.CUSTOM_ID -> effectiveCustomPrefix.takeIf { DownloadMirror.validatePrefix(it) == null }
                else -> DownloadMirror.presetById(fastestId)?.prefix
            }
            DownloadMirror.CUSTOM_ID -> effectiveCustomPrefix.takeIf { DownloadMirror.validatePrefix(it) == null }
            else -> DownloadMirror.presetById(id)?.prefix
        }
    val isUsable: Boolean get() = resolvedPrefix != null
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

    const val DIRECT_ID = "direct"
    const val PICK_FASTEST_ID = "pick_fastest"
    const val CUSTOM_ID = "custom"

    /**
     * Community mirrors shown on the Download Mirror screen. All except jsDelivr
     * are gh-proxy-style prefix proxies: `<prefix>` + full original GitHub URL
     * (ghfast.top, github.moeyy.xyz, gh-proxy.com and gh.api.99988866.xyz are
     * documented/observed in that form; ghps.cc is listed by the user and probed
     * honestly — if it does not answer in that form it shows as down).
     * fastly.jsdelivr.net is a CDN for repository files
     * (`/gh/<owner>/<repo>@<version>/<file>`), not a release-asset prefix proxy,
     * so it is probed for reachability but never used to rewrite release assets.
     */
    data class MirrorPreset(val id: String, val label: String, val prefix: String?, val releaseAssets: Boolean = true)
    val communityPresets: List<MirrorPreset> = listOf(
        MirrorPreset("ghfast_top", "ghfast.top", "https://ghfast.top/"),
        MirrorPreset("github_moeyy_xyz", "github.moeyy.xyz", "https://github.moeyy.xyz/"),
        MirrorPreset("gh_proxy_com", "gh-proxy.com", "https://gh-proxy.com/"),
        MirrorPreset("ghps_cc", "ghps.cc", "https://ghps.cc/"),
        MirrorPreset("gh_api_99988866_xyz", "gh.api.99988866.xyz", GH_PROXY_PRESET_PREFIX),
        MirrorPreset("fastly_jsdelivr_net", "fastly.jsdelivr.net", null, releaseAssets = false)
    )
    fun presetById(id: String?): MirrorPreset? = communityPresets.firstOrNull { it.id == id }
    fun presetForPrefix(prefix: String): MirrorPreset? = communityPresets.firstOrNull {
        it.prefix != null && prefix.trim().trimEnd('/').equals(it.prefix.trimEnd('/'), ignoreCase = true)
    }

    /** Hosts gh-proxy can accelerate (release/archive/raw/gist files). */
    private val ghProxyOriginHosts = setOf(
        "github.com", "raw.githubusercontent.com", "gist.githubusercontent.com",
        "codeload.github.com", "objects.githubusercontent.com",
        "release-assets.githubusercontent.com", "github-releases.githubusercontent.com"
    )

    fun isGhProxyPreset(prefix: String): Boolean =
        prefix.trim().trimEnd('/').equals(GH_PROXY_PRESET_PREFIX.trimEnd('/'), ignoreCase = true)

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
        val prefix = settings.resolvedPrefix?.trim() ?: return null
        val original = originalUrl.trim()
        val uri = runCatching { URI(original) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true) || uri.host.isNullOrBlank()) return null
        if (uri.userInfo != null || uri.fragment != null) return null
        // Signed URLs (query string) are never sent to a mirror: the signature
        // would leak to a third party and proxies may strip it anyway.
        if (uri.rawQuery != null) return null
        // Raw path: percent-encoded file names must stay encoded end to end.
        val fileName = uri.rawPath?.substringAfterLast('/')?.takeIf(String::isNotBlank) ?: return null
        // Preset mirrors are gh-proxy-style and only accelerate GitHub files;
        // never route forge/other hosts through them (a custom self-hosted
        // prefix is the user's own choice and keeps the generic behaviour).
        val isPreset = presetForPrefix(prefix) != null
        if (isPreset && uri.host.lowercase() !in ghProxyOriginHosts) return null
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
        if (!builtUri.rawPath.orEmpty().endsWith("/$fileName")) return null
        return built
    }

    /**
     * Candidate order: the selected mirror first (that is what selecting it
     * means), original GitHub URL as fallback when the mirror fails.
     * Direct selection = original only.
     */
    fun candidateUrls(originalUrl: String, settings: DownloadMirrorSettings): List<String> =
        listOfNotNull(buildMirrorUrl(originalUrl, settings), originalUrl.trim().takeIf(String::isNotBlank)).distinct()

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
        return "Mirror: $mirrorHost · Original: $originHost fallback ($verification)"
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
 * Request tag set only by DownloadWorker after an exact-host forge credential
 * lookup. Interceptors preserve a forge `token …` header only while the
 * request (including every redirect hop) stays on that exact host over HTTPS.
 */
data class ForgeDownloadTag(val credentialHost: String)

/**
 * Token isolation for downloads: GitHub credentials may only ever be sent to GitHub's
 * own API/download hosts. Every other host — mirrors, redirect targets — gets
 * Authorization/Cookie stripped before the request leaves the device. The one
 * exception is a forge PAT tagged for that exact host (private
 * Forgejo/Gitea/Codeberg release assets, Komi issue #1275).
 */
object DownloadTokenPolicy {
    // Signed asset hosts (objects/release-assets/github-releases
    // githubusercontent.com) are intentionally absent: their URLs already
    // carry a signature, so the user token must not be sent there too.
    private val githubHosts = setOf(
        "api.github.com", "github.com", "uploads.github.com",
        "codeload.github.com", "raw.githubusercontent.com",
        "gist.githubusercontent.com", "media.githubusercontent.com"
    )

    fun maySendGitHubToken(host: String?): Boolean {
        val normalized = host?.lowercase()?.removeSuffix(".") ?: return false
        return normalized in githubHosts
    }

    fun shouldStripCredentials(host: String?): Boolean = !maySendGitHubToken(host)

    /**
     * True only for a DownloadWorker-tagged forge PAT (`token …`, never a
     * GitHub `Bearer …`) still on its exact credential host[:port] over
     * HTTPS. A redirect to any other host, a port change, or plaintext
     * makes this false, so the header is stripped on that hop.
     */
    fun shouldPreserveForgeToken(
        taggedHost: String?,
        requestHost: String?,
        requestPort: Int,
        isHttps: Boolean,
        authorization: String?
    ): Boolean {
        if (!isHttps || taggedHost.isNullOrBlank() || requestHost.isNullOrBlank()) return false
        if (authorization == null || !authorization.startsWith("token ") ||
            authorization.removePrefix("token ").isBlank()
        ) return false
        val host = requestHost.lowercase().removeSuffix(".")
        if (maySendGitHubToken(host) || host == "github.com" ||
            host.endsWith(".github.com") || host.endsWith(".githubusercontent.com")
        ) return false
        val tagged = taggedHost.trim().lowercase().removeSuffix(".")
        // Default HTTPS port may be written either way; any other port must
        // match exactly, mirroring ForgeAuth.hostMatches.
        val request = if (requestPort == 443) host else "$host:$requestPort"
        val normalizedTagged = tagged.removeSuffix(":443")
        return normalizedTagged == request.removeSuffix(":443") &&
            (tagged == request || normalizedTagged == host && requestPort == 443)
    }
}
