package com.sayanthrock.githubrock.core.util

import java.net.URI

/**
 * Resolves links and images found in README / Markdown documentation.
 *
 * External web links stay external, relative repository links resolve against
 * the repository default branch, and relative images resolve against raw
 * repository content. Unsafe schemes (javascript:, file:, intent:, ...)
 * never resolve.
 */
object ReadmeUrlResolver {
    fun resolve(
        rawUrl: String,
        owner: String?,
        repository: String?,
        defaultBranch: String?,
        image: Boolean = false
    ): String? {
        var url = rawUrl.trim()
            .removePrefix("<").removeSuffix(">")
            .replace("&amp;", "&", ignoreCase = true)
            .trim()
        if (url.isBlank()) return null
        // Markdown link titles: [text](url "title") / ![alt](url 'title')
        url = url.substringBefore(" \"").substringBefore(" '").trim()
        if (url.isBlank()) return null

        val lower = url.lowercase()
        when {
            lower.startsWith("javascript:") || lower.startsWith("vbscript:") ||
                lower.startsWith("file:") || lower.startsWith("intent:") ||
                lower.startsWith("content:") -> return null
            lower.startsWith("data:") -> return if (image && lower.startsWith("data:image/")) url else null
            lower.startsWith("mailto:") -> return if (image) null else url
            lower.startsWith("https://") -> return url.takeIf { isSafeHttps(it) }
            lower.startsWith("http://") -> {
                val upgraded = "https://" + url.substringAfter("://")
                return upgraded.takeIf { isSafeHttps(it) }
            }
            url.startsWith("//") -> return ("https:$url").takeIf { isSafeHttps(it) }
        }

        val safeOwner = owner?.takeIf { it.isNotBlank() } ?: return null
        val safeRepo = repository?.takeIf { it.isNotBlank() } ?: return null
        val branch = defaultBranch?.takeIf { it.isNotBlank() } ?: "main"

        if (url.startsWith("#")) {
            // In-page anchor: open the repository README section on GitHub.
            return "https://github.com/$safeOwner/$safeRepo$url"
        }
        if (url.startsWith("/")) {
            // Absolute path on github.com (or raw content for images).
            val host = if (image) "https://raw.githubusercontent.com" else "https://github.com"
            return host + encodePath(url)
        }

        val base = if (image) {
            "https://raw.githubusercontent.com/$safeOwner/$safeRepo/$branch/"
        } else {
            "https://github.com/$safeOwner/$safeRepo/blob/$branch/"
        }
        val encoded = encodePath(url.removePrefix("./"))
        return runCatching { URI(base).resolve(encoded).normalize().toString() }
            .getOrNull()
            ?.takeIf { isSafeHttps(it) }
    }

    private fun isSafeHttps(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        return uri.scheme.equals("https", ignoreCase = true) &&
            !uri.host.isNullOrBlank() && uri.userInfo == null
    }

    private fun encodePath(path: String): String = path
        .replace(" ", "%20")
        .replace("(", "%28")
        .replace(")", "%29")
        .replace("[", "%5B")
        .replace("]", "%5D")
        .replace("<", "%3C")
        .replace(">", "%3E")
        .replace("\"", "%22")
}
