package com.sayanthrock.githubrock.core.download

import java.io.IOException
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Network interceptor for the download client (add with addNetworkInterceptor so it
 * also runs for every redirect hop, after AuthInterceptor has run):
 *  - strips Authorization/Cookie for any non-GitHub host, so a mirror (or a redirect
 *    to one) can never receive the user's GitHub token; the only exception is a
 *    DownloadWorker-tagged forge PAT still on its exact host over HTTPS (#1275),
 *    which is stripped again the moment a redirect leaves that host;
 *  - refuses unsafe redirects: non-https targets, embedded credentials, or
 *    loopback/private hosts (host-confusion / downgrade protection).
 */
class MirrorSafeDownloadInterceptor : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val preserveForgeToken = DownloadTokenPolicy.shouldPreserveForgeToken(
            taggedHost = original.tag(ForgeDownloadTag::class.java)?.credentialHost,
            requestHost = original.url.host,
            requestPort = original.url.port,
            isHttps = original.url.isHttps,
            authorization = original.header("Authorization")
        )
        val request = if (DownloadTokenPolicy.shouldStripCredentials(original.url.host)) {
            original.newBuilder()
                .apply { if (!preserveForgeToken) removeHeader("Authorization") }
                .removeHeader("Cookie").build()
        } else {
            original
        }
        val response = chain.proceed(request)
        if (response.isRedirect) {
            val location = response.header("Location")
            if (location != null && !isSafeRedirect(request.url.toString(), location)) {
                response.close()
                throw IOException("Blocked unsafe download redirect to $location")
            }
        }
        return response
    }

    companion object {
        fun isSafeRedirect(fromUrl: String, location: String): Boolean {
            // Relative redirects stay on the current (already validated) host.
            // Absolute targets must be https with no credentials and a public host.
            val isAbsolute = location.contains("://")
            if (!isAbsolute) return !location.startsWith("//") || isSafeAbsolute("//" + location.trimStart('/'))
            return isSafeAbsolute(location)
        }

        private fun isSafeAbsolute(url: String): Boolean {
            val uri = runCatching { java.net.URI(if (url.startsWith("//")) "https:$url" else url) }.getOrNull()
                ?: return false
            if (!uri.scheme.equals("https", ignoreCase = true)) return false
            if (uri.userInfo != null) return false
            val host = uri.host?.lowercase() ?: return false
            if (host == "localhost" || host.endsWith(".local")) return false
            return !DownloadMirror.isPrivateOrLoopback(host)
        }
    }
}
