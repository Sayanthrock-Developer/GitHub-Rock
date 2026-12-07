package com.sayanthrock.githubrock.data.source

import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/**
 * Native source adapters inspired by Obtainium's provider model.
 *
 * This file intentionally contains no Obtainium implementation code. Each adapter owns
 * URL recognition and release metadata extraction; APK installation remains in the
 * existing verified-download pipeline.
 */
enum class AppSourceKind {
    GITHUB_RELEASES,
    GITLAB_RELEASES,
    FORGEJO_RELEASES,
    DIRECT_APK,
    FDROID,
    UNSUPPORTED
}

data class SourceRelease(
    val version: String?,
    val releaseUrl: String,
    val apkUrl: String?,
    val notes: String? = null
)

interface AppSourceProvider {
    val kind: AppSourceKind
    fun supports(url: HttpUrl): Boolean
    fun normalize(url: HttpUrl): String
    suspend fun latestRelease(
        sourceUrl: String,
        client: OkHttpClient
    ): SourceRelease
}

object AppSourceProviders {
    private val providers: List<AppSourceProvider> = listOf(
        GitHubReleaseSource,
        GitLabReleaseSource,
        CodebergReleaseSource,
        DirectApkSource
    )

    fun detect(rawUrl: String): AppSourceKind {
        val url = parseHttpsUrl(rawUrl) ?: return AppSourceKind.UNSUPPORTED
        return providers.firstOrNull { it.supports(url) }?.kind
            ?: if (isFdroidUrl(url)) AppSourceKind.FDROID else AppSourceKind.UNSUPPORTED
    }

    fun normalize(rawUrl: String): String? {
        val url = parseHttpsUrl(rawUrl) ?: return null
        return providers.firstOrNull { it.supports(url) }?.normalize(url)
            ?: if (isFdroidUrl(url)) url.toString().trimEnd('/') else null
    }

    fun provider(rawUrl: String): AppSourceProvider? {
        val url = parseHttpsUrl(rawUrl) ?: return null
        return providers.firstOrNull { it.supports(url) }
    }

    private fun parseHttpsUrl(raw: String): HttpUrl? {
        val candidate = raw.trim().let { if ("://" in it) it else "https://$it" }
        return candidate.toHttpUrlOrNullCompat()
    }

    private fun isFdroidUrl(url: HttpUrl): Boolean =
        url.host.equals("f-droid.org", true) ||
            url.host.equals("www.f-droid.org", true) ||
            url.host.equals("repo.f-droid.org", true)
}

private fun String.toHttpUrlOrNullCompat(): HttpUrl? =
    runCatching { okhttp3.HttpUrl.get(this) }.getOrNull()

private fun requestJson(client: OkHttpClient, endpoint: String): JSONObject {
    val url = HttpUrl.get(endpoint)
    require(url.isHttps) { "Update providers must use HTTPS." }
    val request = Request.Builder()
        .url(url)
        .header("Accept", "application/json")
        .header("User-Agent", "GitHub-Rock-Android")
        .build()
    client.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
            throw IllegalStateException("Source request failed (HTTP ${response.code}).")
        }
        val body = response.body?.string().orEmpty()
        require(body.isNotBlank()) { "The source returned an empty response." }
        return JSONObject(body)
    }
}

private fun JSONObject.firstString(vararg keys: String): String? =
    keys.firstNotNullOfOrNull { key ->
        optString(key).takeIf { it.isNotBlank() && it != "null" }
    }

private fun JSONObject.apkLinksFromAssets(): List<String> {
    val assets = optJSONArray("assets") ?: optJSONArray("assets_links") ?: return emptyList()
    return (0 until assets.length()).mapNotNull { index ->
        val item = assets.optJSONObject(index) ?: return@mapNotNull null
        val name = item.firstString("name", "filename") ?: return@mapNotNull null
        if (!name.endsWith(".apk", ignoreCase = true)) return@mapNotNull null
        item.firstString("browser_download_url", "direct_asset_url", "url", "download_url")
    }
}

private object GitHubReleaseSource : AppSourceProvider {
    override val kind = AppSourceKind.GITHUB_RELEASES
    override fun supports(url: HttpUrl) = url.host.equals("github.com", true) && url.pathSegments.size >= 2
    override fun normalize(url: HttpUrl) = "https://github.com/${url.pathSegments[0]}/${url.pathSegments[1].removeSuffix(".git")}"

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient): SourceRelease {
        val normalized = normalize(HttpUrl.get(sourceUrl))
        val parts = HttpUrl.get(normalized).pathSegments
        val json = requestJson(client, "https://api.github.com/repos/${parts[0]}/${parts[1]}/releases/latest")
        val tag = json.firstString("tag_name", "name")
        val html = json.firstString("html_url") ?: normalized
        return SourceRelease(tag, html, json.apkLinksFromAssets().firstOrNull(), json.firstString("body"))
    }
}

private object GitLabReleaseSource : AppSourceProvider {
    override val kind = AppSourceKind.GITLAB_RELEASES
    override fun supports(url: HttpUrl) =
        (url.host.equals("gitlab.com", true) || url.host.endsWith(".gitlab.com")) &&
            url.pathSegments.size >= 2
    override fun normalize(url: HttpUrl) =
        "https://${url.host}/${url.encodedPathSegments.takeWhile { it != "-" }.joinToString("/")}".trimEnd('/')

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient): SourceRelease {
        val normalized = normalize(HttpUrl.get(sourceUrl))
        val project = HttpUrl.get(normalized).encodedPath.trim('/')
        val encoded = URLEncoder.encode(project, StandardCharsets.UTF_8.name())
        val json = requestJson(client, "https://gitlab.com/api/v4/projects/$encoded/releases/permalink/latest")
        val assets = json.optJSONObject("assets")?.optJSONArray("links")
        val apk = assets?.let { array ->
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.firstString("direct_asset_url", "url") }
                .firstOrNull { it.substringBefore('?').endsWith(".apk", true) }
        }
        return SourceRelease(json.firstString("tag_name", "name"), json.firstString("_links") ?: normalized, apk, json.firstString("description"))
    }
}

private object CodebergReleaseSource : AppSourceProvider {
    override val kind = AppSourceKind.FORGEJO_RELEASES
    override fun supports(url: HttpUrl) =
        url.host.equals("codeberg.org", true) && url.pathSegments.size >= 2
    override fun normalize(url: HttpUrl) =
        "https://codeberg.org/${url.pathSegments[0]}/${url.pathSegments[1].removeSuffix(".git")}"

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient): SourceRelease {
        val normalized = normalize(HttpUrl.get(sourceUrl))
        val parts = HttpUrl.get(normalized).pathSegments
        val json = requestJson(client, "https://codeberg.org/api/v1/repos/${parts[0]}/${parts[1]}/releases/latest")
        val apk = json.apkLinksFromAssets().firstOrNull()
        return SourceRelease(json.firstString("tag_name", "name"), json.firstString("html_url") ?: normalized, apk, json.firstString("body", "note"))
    }
}

private object DirectApkSource : AppSourceProvider {
    override val kind = AppSourceKind.DIRECT_APK
    override fun supports(url: HttpUrl) = url.encodedPath.substringBefore('?').endsWith(".apk", true)
    override fun normalize(url: HttpUrl) = url.toString()

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient): SourceRelease {
        val url = HttpUrl.get(sourceUrl)
        require(url.isHttps) { "APK links must use HTTPS." }
        return SourceRelease(null, sourceUrl, sourceUrl)
    }
}
