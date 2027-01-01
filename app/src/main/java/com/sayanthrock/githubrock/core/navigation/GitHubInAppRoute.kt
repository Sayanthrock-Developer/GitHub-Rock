package com.sayanthrock.githubrock.core.navigation

import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Maps a github.com URL to a native GitHub-Rock navigation route when the
 * app already has a real screen for it, so options stay inside the
 * application instead of leaving for the website. Returns null for pages
 * GitHub only serves on the web (account security, billing, Codespaces,
 * Copilot, Marketplace installs, app installations, ...); those keep
 * opening on GitHub web honestly instead of pretending to be native.
 */
fun gitHubInAppRoute(rawUrl: String): String? {
    val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return null
    if (!uri.scheme.equals("https", ignoreCase = true)) return null
    val host = uri.host?.lowercase() ?: return null
    if (host != "github.com" && host != "www.github.com") return null
    if (uri.userInfo != null) return null

    val segments = uri.path.orEmpty().split('/').filter(String::isNotBlank)
        .map { runCatching { URLDecoder.decode(it, Charsets.UTF_8.name()) }.getOrDefault(it) }
    val query = parseQuery(uri.rawQuery)

    if (segments.isEmpty()) return "home"

    when (segments.first().lowercase()) {
        "notifications" -> return "notifications"
        "explore", "trending" -> return "explore"
        "topics" -> return segments.getOrNull(1)?.let { "search?query=${encode("topic:$it")}" } ?: "explore"
        "search" -> {
            val q = query["q"].orEmpty()
            return if (q.isBlank()) "search?query=" else "search?query=${encode(q)}"
        }
        "pulls" -> return "search?query=${encode("is:pr")}"
        "issues" -> return "search?query=${encode("is:issue")}"
        "orgs" -> {
            val login = segments.getOrNull(1)?.let(::normalizedGitHubLogin) ?: return null
            return when (segments.getOrNull(2)?.lowercase()) {
                null, "repositories" -> NativeProfileDestination(login, NativeProfileSection.Repositories).route
                else -> null
            }
        }
        // GitHub-only web pages: no native screen, keep the honest web route.
        "settings", "login", "signup", "codespaces", "copilot", "marketplace",
        "sponsors", "enterprise", "pricing", "security", "advisories",
        "education", "features", "about", "contact", "new", "stars",
        "discussions", "collections", "apps", "account", "organizations" -> return null
    }

    // Profile URLs (also covers ?tab=repositories/followers/following).
    if (segments.size == 1) {
        return nativeProfileDestination(rawUrl)?.route
    }
    if (segments.size == 2 && segments[1].lowercase() in setOf("followers", "following")) {
        return nativeProfileDestination(rawUrl)?.route
    }

    val owner = normalizedGitHubLogin(segments[0]) ?: return null
    val repo = segments[1].takeIf { Regex("[A-Za-z0-9_.-]+").matches(it) } ?: return null
    val base = "repo/${encode(owner)}/${encode(repo)}"
    if (segments.size == 2) return base

    return when (segments[2].lowercase()) {
        "issues" -> segments.getOrNull(3)?.takeIf { it.all(Char::isDigit) }
            ?.let { "$base/issues/$it" } ?: "$base/issues"
        "pull" -> segments.getOrNull(3)?.takeIf { it.all(Char::isDigit) }
            ?.let { "$base/pulls/$it" } ?: "$base/pulls"
        "pulls" -> "$base/pulls"
        "releases" -> if (segments.getOrNull(3)?.lowercase() == "tag" && segments.size >= 5) {
            "release/${encode(owner)}/${encode(repo)}/${encode(segments.drop(4).joinToString("/"))}"
        } else "$base/releases"
        "actions" -> if (segments.getOrNull(3)?.lowercase() == "runs") {
            segments.getOrNull(4)?.takeIf { it.all(Char::isDigit) }
                ?.let { "build-details/${encode(owner)}/${encode(repo)}/$it" } ?: "$base/actions"
        } else "$base/actions"
        "discussions" -> segments.getOrNull(3)?.takeIf { it.all(Char::isDigit) }
            ?.let { "$base/discussions/$it" } ?: "$base/discussions"
        "commits", "commit" -> "$base/commits"
        "blob", "tree" -> "$base/code"
        "graphs" -> if (segments.getOrNull(3)?.lowercase() == "traffic") "$base/insights" else null
        "settings" -> if (segments.getOrNull(3)?.lowercase() == "access") "$base/collaborators" else null
        else -> null
    }
}

private fun parseQuery(rawQuery: String?): Map<String, String> =
    rawQuery.orEmpty().split('&').mapNotNull { pair ->
        val parts = pair.split('=', limit = 2)
        if (parts.size != 2) null else parts[0].lowercase() to
            runCatching { URLDecoder.decode(parts[1], Charsets.UTF_8.name()) }.getOrDefault(parts[1])
    }.toMap()

private fun encode(value: String): String =
    URLEncoder.encode(value, Charsets.UTF_8.name()).replace("+", "%20")
