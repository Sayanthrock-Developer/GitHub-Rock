package com.sayanthrock.githubrock.core.network

import com.sayanthrock.githubrock.BuildConfig
import com.sayanthrock.githubrock.core.download.DownloadTokenPolicy
import com.sayanthrock.githubrock.core.download.ForgeDownloadTag
import com.sayanthrock.githubrock.core.security.TokenStore
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class AuthInterceptor @Inject constructor(
    private val tokenStore: TokenStore
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        // Guest browsing must be truly unauthenticated: a saved account
        // stays stored for one-tap return, but its token and organization
        // context must not ride along on Guest requests.
        val guestMode = tokenStore.guestMode()
        val organization = if (guestMode) null else tokenStore.activeOrganization()
            ?.trim()
            ?.removePrefix("@")
            ?.takeIf { it.matches(Regex("^[A-Za-z0-9_.-]+$")) }

        val gitHubHost = isGitHubHost(original.url.host)
        val scopedUrl = if (gitHubHost && organization != null && original.url.encodedPath == "/user/repos") {
            original.url.newBuilder()
                .encodedPath("/orgs/$organization/repos")
                .build()
        } else {
            original.url
        }

        val request = original.newBuilder()
            .url(scopedUrl)
            // Preserve endpoint-specific media types. DownloadWorker requests
            // application/octet-stream; replacing it with GitHub's JSON media
            // type can make binary download endpoints return metadata instead.
            .apply {
                // GitHub media type / API version only for GitHub hosts; forge,
                // mirror and storage hosts keep their own (or no) headers.
                if (gitHubHost && original.header("Accept") == null) {
                    header("Accept", "application/vnd.github+json")
                }
                if (gitHubHost) {
                    // Preserve an endpoint-specific API version (for example
                    // Copilot code review settings need 2026-03-10).
                    if (original.header("X-GitHub-Api-Version") == null) {
                        header("X-GitHub-API-Version", BuildConfig.GITHUB_API_VERSION)
                    }
                } else {
                    removeHeader("X-GitHub-API-Version")
                }
                // Never send the GitHub token to forge/mirror/storage hosts: it can
                // make those downloads fail and would leak the credential. Strip
                // any pre-set Authorization there too, with one exception: a
                // forge PAT that DownloadWorker tagged for this exact host
                // (private Forgejo/Gitea assets need it, Komi #1275). A Bearer
                // header, an untagged header, or a cross-host redirect hop is
                // always stripped. HTTPS only for every credential.
                val forgeTag = original.tag(ForgeDownloadTag::class.java)
                val preserveForgeToken = DownloadTokenPolicy.shouldPreserveForgeToken(
                    taggedHost = forgeTag?.credentialHost,
                    requestHost = original.url.host,
                    requestPort = original.url.port,
                    isHttps = original.url.isHttps,
                    authorization = original.header("Authorization")
                )
                if (shouldAttachGitHubToken(original.url.host, original.url.isHttps, guestMode)) {
                    tokenStore.read()?.accessToken?.takeIf(String::isNotBlank)?.let {
                        header("Authorization", "Bearer $it")
                    }
                } else if (!preserveForgeToken) {
                    // Non-GitHub host, or plaintext GitHub URL: no credential.
                    removeHeader("Authorization")
                }
            }
            .build()
        return chain.proceed(request)
    }
}

internal fun isGitHubHost(host: String): Boolean {
    val normalized = host.lowercase()
    return normalized == "github.com" || normalized == "api.github.com" ||
        normalized.endsWith(".github.com") || normalized.endsWith(".githubusercontent.com")
}

/**
 * Hosts that may receive the user access token. Deliberately narrower than
 * [isGitHubHost]: signed download hosts (objects/release-assets
 * githubusercontent.com) already carry their own signature and must not
 * also receive the credential, and arbitrary *.github.com subdomains are
 * not API endpoints. Private raw/gist content hosts are included because
 * they serve authenticated content directly.
 */
internal fun isGitHubTokenHost(host: String): Boolean =
    host.lowercase().removeSuffix(".") in setOf(
        "api.github.com", "github.com", "uploads.github.com",
        "codeload.github.com", "raw.githubusercontent.com",
        "gist.githubusercontent.com", "media.githubusercontent.com"
    )

/** Token attaches only to token hosts, over HTTPS, and never in Guest mode. */
internal fun shouldAttachGitHubToken(host: String, isHttps: Boolean, guestMode: Boolean): Boolean =
    !guestMode && isHttps && isGitHubTokenHost(host)
