package com.sayanthrock.githubrock.core.util

import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Source archive downloads (repository branch and release tag), matching the
 * behaviour users expect from GitHub: one tap queues the archive in the
 * in-app Downloads list, where it shows real progress and can be paused,
 * resumed, cancelled and removed like every other download.
 *
 * The API archive endpoints answer with a redirect to a signed address on a
 * storage host. The signed address carries its own authorization, so the
 * account token must only go to the API host itself; the download stack
 * already strips credentials on redirect hops that leave the token hosts.
 */
object SourceArchiveDownload {

    enum class Format(val apiPath: String, val extension: String, val label: String) {
        ZIP("zipball", "zip", "Download ZIP"),
        TAR_GZ("tarball", "tar.gz", "Download tar.gz")
    }

    /** API URL for a branch or tag source archive. */
    fun archiveUrl(owner: String, repo: String, ref: String, format: Format): String {
        val safeOwner = encodeSegment(owner.trim())
        val safeRepo = encodeSegment(repo.trim())
        val safeRef = ref.trim().split('/').joinToString("/") { encodeSegment(it) }
        return "https://api.github.com/repos/$safeOwner/$safeRepo/${format.apiPath}/$safeRef"
    }

    /** File name such as `GitHub-Rock-main.zip`; never blank, no path separators. */
    fun fileName(repo: String, ref: String, format: Format): String {
        val safeRepo = sanitize(repo).ifBlank { "repository" }
        val safeRef = sanitize(ref).ifBlank { "source" }
        return "$safeRepo-$safeRef.${format.extension}"
    }

    private fun sanitize(value: String): String =
        value.trim().replace(Regex("[^A-Za-z0-9._-]+"), "-").trim('-', '.')

    private fun encodeSegment(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name()).replace("+", "%20")
}
