package com.sayanthrock.githubrock.core.util

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Detects links that point at a downloadable file (release asset, source
 * archive, raw file, binary) so the app can fetch them itself through the
 * in-app download queue instead of handing them to a browser or a GitHub
 * release page. Ordinary web pages return false and keep opening externally
 * only when the user explicitly taps them.
 */
object InAppDownloadLinks {

    private val binaryExtensions = listOf(
        ".apk", ".aab", ".zip", ".tar.gz", ".tgz", ".tar.xz", ".tar.bz2", ".7z", ".rar",
        ".exe", ".msi", ".dmg", ".pkg", ".deb", ".rpm", ".appimage", ".iso", ".img",
        ".jar", ".war", ".pdf", ".epub"
    )

    fun isDirectDownloadUrl(rawUrl: String?): Boolean {
        val url = rawUrl?.trim().orEmpty()
        if (url.isEmpty()) return false
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return false
        val host = uri.host?.lowercase().orEmpty()
        val path = uri.path?.lowercase().orEmpty()
        if (host.isEmpty() || path.isEmpty()) return false

        // GitHub release assets and source archives.
        if (host == "github.com" && path.contains("/releases/download/")) return true
        if (host == "github.com" && path.contains("/archive/refs/")) return true
        if (host == "codeload.github.com") return true
        // Raw file hosts serve file bytes, not pages.
        if (host == "raw.githubusercontent.com") return true
        if (host == "objects.githubusercontent.com" || host == "release-assets.githubusercontent.com") return true
        // Forge release attachments (Codeberg / Gitea / Forgejo).
        if (path.contains("/releases/download/") || path.contains("/attachments/")) return true
        // Direct binary/archive file links anywhere.
        return binaryExtensions.any { path.endsWith(it) }
    }

    /** Best-effort file name for a download URL; never blank. */
    fun fileNameFor(rawUrl: String?, fallback: String = "download"): String {
        val url = rawUrl?.trim().orEmpty()
        val path = runCatching { URI(url).path }.getOrNull().orEmpty()
        val last = path.substringAfterLast('/').trim()
        val decoded = runCatching {
            URLDecoder.decode(last, StandardCharsets.UTF_8.name())
        }.getOrDefault(last)
        return decoded.takeIf { it.isNotBlank() && it.contains('.') } ?: fallback
    }
}
