package com.sayanthrock.githubrock.core.forge

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import java.net.HttpURLConnection
import java.net.URI
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Codeberg / Forgejo / Gitea support.
 *
 * Codeberg runs Forgejo, and Forgejo/Gitea expose a compatible REST API under
 * `https://{host}/api/v1`. This client maps forge responses onto the app's
 * existing repository/release models so details, install (APK download),
 * update checks and search reuse the same UI as GitHub sources.
 */
object ForgeHosts {
    /** Well-known public Forgejo/Gitea instances that work without setup. */
    val known: Set<String> = setOf("codeberg.org", "gitea.com", "gitea.io", "forgejo.org")

    /** Normalises user input such as `https://git.example.com/` to `git.example.com`. */
    fun normalizeHost(raw: String?): String? {
        val value = raw?.trim()?.lowercase()?.removeSuffix("/") ?: return null
        if (value.isBlank()) return null
        val host = runCatching {
            val uri = URI(if ("://" in value) value else "https://$value")
            val port = if (uri.port > 0) ":${uri.port}" else ""
            (uri.host ?: return null) + port
        }.getOrNull() ?: return null
        return host.takeIf { it.contains('.') && !it.contains(' ') && !it.contains('/') }
    }

    fun isKnown(host: String): Boolean = host.lowercase() in known

    fun isForgeHost(host: String, selfHostedHosts: Collection<String>): Boolean {
        val normalized = normalizeHost(host) ?: return false
        return isKnown(normalized) || selfHostedHosts.any { normalizeHost(it) == normalized }
    }
}

data class ForgeRepositoryRef(
    val host: String,
    val owner: String,
    val repository: String
) {
    val sourceUrl: String get() = "https://$host/$owner/$repository"
    val apiBase: String get() = "https://$host/api/v1"
    fun releaseUrl(tag: String): String = "$sourceUrl/releases/tag/$tag"
}

object ForgeUrlParser {
    /**
     * Parses a repository URL from a known forge or a user-registered
     * self-hosted host. Returns null for GitHub and unknown hosts so callers
     * can fall back to their existing handling.
     */
    fun parse(raw: String, selfHostedHosts: Collection<String> = emptyList()): ForgeRepositoryRef? {
        val value = raw.trim()
        if (value.isBlank()) return null
        val uri = runCatching { URI(if ("://" in value) value else "https://$value") }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = ForgeHosts.normalizeHost(
            (uri.host ?: return null) + if (uri.port > 0) ":${uri.port}" else ""
        ) ?: return null
        if (host == "github.com" || !ForgeHosts.isForgeHost(host, selfHostedHosts)) return null
        val parts = uri.path.trim('/').split('/').filter(String::isNotBlank)
        if (parts.size < 2) return null
        val owner = parts[0]
        val repository = parts[1].removeSuffix(".git")
        if (!owner.matches(Regex("[A-Za-z0-9_.-]{1,64}")) ||
            !repository.matches(Regex("[A-Za-z0-9_.-]{1,100}"))
        ) return null
        return ForgeRepositoryRef(host, owner, repository)
    }
}

/** Minimal Forgejo/Gitea REST client using only platform APIs. */
class ForgeApiClient {
    suspend fun repository(ref: ForgeRepositoryRef): GitHubRepositoryModel =
        parseRepository(getJson("${ref.apiBase}/repos/${ref.owner}/${ref.repository}"), ref.host)

    suspend fun releases(ref: ForgeRepositoryRef, limit: Int = 30): List<Release> {
        val array = getJsonArray("${ref.apiBase}/repos/${ref.owner}/${ref.repository}/releases?limit=$limit")
        return buildList {
            for (index in 0 until array.length()) {
                array.optJSONObject(index)?.let { add(parseRelease(it)) }
            }
        }
    }

    /** Latest stable (non-draft, non-prerelease) release, or null when none exists. */
    suspend fun latestStableRelease(ref: ForgeRepositoryRef): Release? =
        releases(ref).firstOrNull { !it.draft && !it.prerelease }

    suspend fun search(host: String, query: String, limit: Int = 20): List<GitHubRepositoryModel> {
        val normalized = ForgeHosts.normalizeHost(host) ?: return emptyList()
        val encoded = URLEncoder.encode(query, "UTF-8")
        val root = getJson("https://$normalized/api/v1/repos/search?q=$encoded&limit=$limit")
        val data = root.optJSONArray("data") ?: JSONArray()
        return buildList {
            for (index in 0 until data.length()) {
                data.optJSONObject(index)?.let { add(parseRepository(it, normalized)) }
            }
        }
    }

    private fun parseRepository(json: JSONObject, host: String): GitHubRepositoryModel {
        val ownerJson = json.optJSONObject("owner")
        val owner = ownerJson?.optString("login").orEmpty()
        val name = json.optString("name")
        val topics = json.optJSONArray("topics")?.let { array ->
            buildList { for (i in 0 until array.length()) array.optString(i).takeIf(String::isNotBlank)?.let(::add) }
        }.orEmpty()
        return GitHubRepositoryModel(
            id = json.optLong("id"),
            name = name,
            fullName = json.optString("full_name").ifBlank { "$owner/$name" },
            owner = Owner(owner, ownerJson?.optString("avatar_url").orEmpty()),
            description = json.optString("description").takeIf(String::isNotBlank),
            private = json.optBoolean("private"),
            fork = json.optBoolean("fork"),
            htmlUrl = json.optString("html_url").ifBlank { "https://$host/$owner/$name" },
            cloneUrl = json.optString("clone_url"),
            defaultBranch = json.optString("default_branch").ifBlank { "main" },
            language = json.optString("language").takeIf(String::isNotBlank),
            stars = json.optInt("stars_count"),
            forks = json.optInt("forks_count"),
            openIssues = json.optInt("open_issues_count"),
            updatedAt = json.optString("updated_at"),
            topics = topics
        )
    }

    private fun parseRelease(json: JSONObject): Release {
        val assets = json.optJSONArray("assets")?.let { array ->
            buildList {
                for (i in 0 until array.length()) {
                    val asset = array.optJSONObject(i) ?: continue
                    val download = asset.optString("browser_download_url")
                    add(
                        ReleaseAsset(
                            id = asset.optLong("id"),
                            name = asset.optString("name"),
                            size = asset.optLong("size"),
                            downloadUrl = download,
                            browserDownloadUrl = download.takeIf(String::isNotBlank)
                        )
                    )
                }
            }
        }.orEmpty()
        return Release(
            id = json.optLong("id"),
            tagName = json.optString("tag_name"),
            name = json.optString("name").takeIf(String::isNotBlank),
            body = json.optString("body").takeIf(String::isNotBlank),
            draft = json.optBoolean("draft"),
            prerelease = json.optBoolean("prerelease"),
            publishedAt = json.optString("published_at").takeIf(String::isNotBlank),
            assets = assets
        )
    }

    private suspend fun getJson(url: String): JSONObject = JSONObject(getText(url))

    private suspend fun getJsonArray(url: String): JSONArray = JSONArray(getText(url))

    private suspend fun getText(url: String): String = withContext(Dispatchers.IO) {
        val connection = (URI(url).toURL().openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "GitHub-Rock")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("Forge request failed (HTTP $code) for $url")
            }
            body
        } finally {
            connection.disconnect()
        }
    }
}
