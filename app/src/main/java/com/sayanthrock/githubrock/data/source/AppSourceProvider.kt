package com.sayanthrock.githubrock.data.source

import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.core.util.ReleaseAssetClassifier
import com.sayanthrock.githubrock.core.util.ReleasePlatform
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.longOrNull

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
    FDROID,
    IZZYONDROID,
    DIRECT_APK,
    UNSUPPORTED
}

data class SourceRelease(
    val version: String?,
    val releaseUrl: String,
    val apkUrl: String?,
    val notes: String? = null,
    val apkName: String? = null,
    val apkSize: Long? = null,
    /** e.g. "sha256:<hex>" when the source publishes a file hash. */
    val digest: String? = null,
    val publishedAt: String? = null
)

interface AppSourceProvider {
    val kind: AppSourceKind
    fun supports(url: HttpUrl): Boolean
    fun normalize(url: HttpUrl): String
    suspend fun latestRelease(
        sourceUrl: String,
        client: OkHttpClient,
        assetPattern: String? = null
    ): SourceRelease
}

object AppSourceProviders {
    private val providers: List<AppSourceProvider> = listOf(
        GitHubReleaseSource,
        GitLabReleaseSource,
        CodebergReleaseSource,
        FdroidSource,
        IzzyOnDroidSource,
        DirectApkSource
    )

    fun detect(rawUrl: String): AppSourceKind {
        val url = parseHttpsUrl(rawUrl) ?: return AppSourceKind.UNSUPPORTED
        return providers.firstOrNull { it.supports(url) }?.kind
            ?: AppSourceKind.UNSUPPORTED
    }

    fun normalize(rawUrl: String): String? {
        val url = parseHttpsUrl(rawUrl) ?: return null
        return providers.firstOrNull { it.supports(url) }?.normalize(url)
    }

    fun provider(rawUrl: String): AppSourceProvider? {
        val url = parseHttpsUrl(rawUrl) ?: return null
        return providers.firstOrNull { it.supports(url) }
    }

    /** Package name for F-Droid / IzzyOnDroid package-page URLs, else null. */
    fun packageName(rawUrl: String): String? {
        val url = parseHttpsUrl(rawUrl) ?: return null
        return fdroidPackageName(url) ?: izzyPackageName(url)
    }

    private fun parseHttpsUrl(raw: String): HttpUrl? {
        val candidate = raw.trim().let { if ("://" in it) it else "https://$it" }
        return candidate.toHttpUrlOrNull()?.takeIf { it.isHttps }
    }
}

private suspend fun requestJson(client: OkHttpClient, endpoint: String): JSONObject =
    withContext(Dispatchers.IO) {
        val url = endpoint.toHttpUrl()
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
            runCatching { JSONObject(body) }.getOrElse {
                throw IllegalStateException("The source returned invalid JSON.")
            }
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

/** Same filter semantics as the update repository: substring or * wildcard. */
internal fun matchesSourceAssetPattern(name: String, pattern: String?): Boolean {
    val filter = pattern?.trim().orEmpty()
    if (filter.isEmpty()) return true
    if (!filter.contains('*')) return name.contains(filter, ignoreCase = true)
    val regex = filter.split('*').joinToString(".*") { Regex.escape(it) }
    return Regex(regex, RegexOption.IGNORE_CASE).matches(name)
}

/** Pick the device-appropriate APK among (name,url) pairs, honouring the filter. */
internal fun pickSourceApk(
    candidates: List<Pair<String, String>>,
    assetPattern: String?
): Pair<String, String>? {
    val filtered = candidates.filter { matchesSourceAssetPattern(it.first, assetPattern) }
    if (filtered.isEmpty()) return null
    val assets = filtered.mapIndexed { index, (name, url) ->
        ReleaseAsset(id = index.toLong(), name = name, size = 0L,
            downloadUrl = url, browserDownloadUrl = url)
    }
    val abis = runCatching { android.os.Build.SUPPORTED_ABIS?.toList().orEmpty() }
        .getOrDefault(emptyList())
    val chosen = ReleaseAssetClassifier.preferredAsset(assets, ReleasePlatform.Android, abis)
        ?: return filtered.first()
    return filtered[chosen.id.toInt()]
}

private object GitHubReleaseSource : AppSourceProvider {
    override val kind = AppSourceKind.GITHUB_RELEASES
    override fun supports(url: HttpUrl) =
        url.host.equals("github.com", true) && url.pathSegments.size >= 2
    override fun normalize(url: HttpUrl) =
        "https://github.com/${url.pathSegments[0]}/${url.pathSegments[1].removeSuffix(".git")}"

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient, assetPattern: String?): SourceRelease {
        val normalized = normalize(sourceUrl.toHttpUrl())
        val parts = normalized.toHttpUrl().pathSegments
        val json = requestJson(client, "https://api.github.com/repos/${parts[0]}/${parts[1]}/releases/latest")
        val tag = json.firstString("tag_name", "name")
        val html = json.firstString("html_url") ?: normalized
        return SourceRelease(tag, html, json.apkLinksFromAssets().firstOrNull(), json.firstString("body"))
    }
}

private object GitLabReleaseSource : AppSourceProvider {
    override val kind = AppSourceKind.GITLAB_RELEASES
    override fun supports(url: HttpUrl) =
        url.host.equals("gitlab.com", true) && url.pathSegments.size >= 2
    override fun normalize(url: HttpUrl) =
        "https://${url.host}/${url.encodedPathSegments.takeWhile { it != "-" }.joinToString("/")}".trimEnd('/')

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient, assetPattern: String?): SourceRelease {
        val normalized = normalize(sourceUrl.toHttpUrl())
        val project = normalized.toHttpUrl().encodedPath.trim('/')
        val encoded = URLEncoder.encode(project, StandardCharsets.UTF_8.name())
        val json = requestJson(client, "https://gitlab.com/api/v4/projects/$encoded/releases/permalink/latest")
        val assets = json.optJSONObject("assets")?.optJSONArray("links")
        val candidates = assets?.let { array ->
            (0 until array.length()).mapNotNull { index ->
                val item = array.optJSONObject(index) ?: return@mapNotNull null
                val url = item.firstString("direct_asset_url", "url") ?: return@mapNotNull null
                val name = item.firstString("name", "filename")
                    ?: url.substringBefore('?').substringAfterLast('/')
                if (!name.endsWith(".apk", true) &&
                    !url.substringBefore('?').endsWith(".apk", true)) return@mapNotNull null
                name to url
            }
        }.orEmpty()
        val picked = pickSourceApk(candidates, assetPattern)
        val apk = picked?.second
        val tag = json.firstString("tag_name")
        return SourceRelease(
            tag,
            "$normalized/-/releases/tag/${tag.orEmpty()}",
            apk,
            json.firstString("description"),
            apkName = picked?.first
        )
    }
}

private object CodebergReleaseSource : AppSourceProvider {
    override val kind = AppSourceKind.FORGEJO_RELEASES
    override fun supports(url: HttpUrl) =
        url.host.equals("codeberg.org", true) && url.pathSegments.size >= 2
    override fun normalize(url: HttpUrl) =
        "https://codeberg.org/${url.pathSegments[0]}/${url.pathSegments[1].removeSuffix(".git")}"

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient, assetPattern: String?): SourceRelease {
        val normalized = normalize(sourceUrl.toHttpUrl())
        val parts = normalized.toHttpUrl().pathSegments
        val json = requestJson(client, "https://codeberg.org/api/v1/repos/${parts[0]}/${parts[1]}/releases/latest")
        val apk = json.apkLinksFromAssets().firstOrNull()
        return SourceRelease(
            json.firstString("tag_name", "name"),
            json.firstString("html_url") ?: normalized,
            apk,
            json.firstString("body", "note")
        )
    }
}


private val packageNamePattern =
    Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+$")

private fun validPackageName(candidate: String?): String? =
    candidate?.takeIf { packageNamePattern.matches(it) }

/** https://f-droid.org/packages/<pkg>/ or https://f-droid.org/<lang>/packages/<pkg>/ */
private fun fdroidPackageName(url: HttpUrl): String? {
    if (!url.host.equals("f-droid.org", true)) return null
    val segments = url.pathSegments.filter(String::isNotBlank)
    val index = segments.indexOf("packages")
    if (index < 0 || index + 1 >= segments.size) return null
    return validPackageName(segments[index + 1])
}

/** https://apt.izzysoft.de/fdroid/index/apk/<pkg> */
private fun izzyPackageName(url: HttpUrl): String? {
    if (!url.host.equals("apt.izzysoft.de", true)) return null
    val segments = url.pathSegments.filter(String::isNotBlank)
    if (segments.size < 4 || segments[0] != "fdroid" ||
        segments[1] != "index" || segments[2] != "apk"
    ) return null
    return validPackageName(segments[3])
}

/**
 * Parses one package out of an F-Droid-format repo index (index-v1.json).
 * The suggested version wins when listed; otherwise the highest versionCode.
 * The index file hash is carried through so the existing download pipeline
 * can verify the APK bytes, and the APK signer is still checked against the
 * installed/trusted certificate before install. Pure and unit-testable.
 */
fun parseFdroidRepoIndex(
    jsonText: String,
    packageName: String,
    repoBaseUrl: String,
    releaseUrl: String,
    sourceLabel: String,
    supportedAbis: List<String> = runCatching {
        android.os.Build.SUPPORTED_ABIS?.toList().orEmpty()
    }.getOrDefault(emptyList()),
    sdkInt: Int = runCatching { android.os.Build.VERSION.SDK_INT }.getOrDefault(0)
): SourceRelease? = runCatching {
    val root = Json.parseToJsonElement(jsonText) as? JsonObject ?: return null
    fun JsonObject?.str(key: String): String? =
        (this?.get(key) as? JsonPrimitive)?.contentOrNull?.takeIf { it.isNotBlank() }
    fun JsonObject?.long(key: String): Long? =
        (this?.get(key) as? JsonPrimitive)?.let { it.longOrNull ?: it.contentOrNull?.toLongOrNull() }
    val suggested = (root["apps"] as? JsonArray)
        ?.mapNotNull { it as? JsonObject }
        ?.firstOrNull { it.str("packageName") == packageName }
        .long("suggestedVersionCode")
    val entries = ((root["packages"] as? JsonObject)?.get(packageName) as? JsonArray)
        ?.mapNotNull { it as? JsonObject }
        ?.filter { entry ->
            val apk = entry.str("apkName")
            apk != null && apk.endsWith(".apk", true) && "/" !in apk && ".." !in apk
        }
        .orEmpty()
    if (entries.isEmpty()) return null
    // Respect device ABI (nativecode) and minSdkVersion: the suggested /
    // highest build may be for another architecture or a newer Android
    // and simply fail to install on this phone.
    val compatible = entries.filter { entry ->
        val native = (entry["nativecode"] as? JsonArray)
            ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
            .orEmpty()
        val abiOk = native.isEmpty() || supportedAbis.isEmpty() ||
            native.any { it in supportedAbis }
        val minSdk = entry.long("minSdkVersion") ?: 0L
        val sdkOk = sdkInt <= 0 || minSdk <= sdkInt
        abiOk && sdkOk
    }
    if (compatible.isEmpty()) return null
    val pool = compatible
    val chosen = pool.firstOrNull { it.long("versionCode") == suggested }
        ?: pool.maxByOrNull { it.long("versionCode") ?: Long.MIN_VALUE }
        ?: return null
    val apkName = chosen.str("apkName") ?: return null
    val hash = chosen.str("hash")?.lowercase()
    val digest = if (chosen.str("hashType").equals("sha256", true) &&
        hash != null && hash.length == 64 && hash.all { it in '0'..'9' || it in 'a'..'f' }
    ) "sha256:$hash" else null
    SourceRelease(
        version = chosen.str("versionName"),
        releaseUrl = releaseUrl,
        apkUrl = repoBaseUrl.trimEnd('/') + "/" + apkName,
        notes = "Latest $sourceLabel build for $packageName. " +
            "The APK hash from the repository index is verified during download, " +
            "and its signing certificate is checked before install.",
        apkName = apkName,
        apkSize = chosen.long("size")?.takeIf { it > 0 },
        digest = digest,
        publishedAt = chosen.long("added")?.takeIf { it > 0 }
            ?.let { java.time.Instant.ofEpochMilli(it).toString() }
    )
}.getOrNull()

/** In-memory repo-index cache so checking several apps from one repo
 *  downloads the (large) index once, not once per app. */
private object FdroidIndexCache {
    private data class Entry(val fetchedAt: Long, val text: String)
    private val cache = mutableMapOf<String, Entry>()
    private const val TTL_MS = 6 * 60 * 60 * 1000L

    suspend fun fetch(client: OkHttpClient, indexUrl: String): String =
        withContext(Dispatchers.IO) {
            synchronized(cache) {
                cache[indexUrl]?.takeIf {
                    System.currentTimeMillis() - it.fetchedAt < TTL_MS
                }?.let { return@withContext it.text }
            }
            val request = Request.Builder()
                .url(indexUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "GitHub-Rock-Android")
                .build()
            val text = client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException(
                        "Repository index request failed (HTTP ${response.code})."
                    )
                }
                response.body?.string().orEmpty()
            }
            require(text.isNotBlank()) { "The repository index was empty." }
            synchronized(cache) { cache[indexUrl] = Entry(System.currentTimeMillis(), text) }
            text
        }
}

private abstract class FdroidRepoSource(
    private val indexUrl: String,
    private val repoBaseUrl: String,
    private val sourceLabel: String
) : AppSourceProvider {
    protected abstract fun packageName(url: HttpUrl): String?
    protected abstract fun pageUrl(packageName: String): String

    override fun supports(url: HttpUrl) = packageName(url) != null
    override fun normalize(url: HttpUrl): String =
        pageUrl(requireNotNull(packageName(url)))

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient, assetPattern: String?): SourceRelease {
        val pkg = packageName(sourceUrl.toHttpUrl())
            ?: throw IllegalArgumentException("Not a $sourceLabel package page URL.")
        val index = FdroidIndexCache.fetch(client, indexUrl)
        return parseFdroidRepoIndex(index, pkg, repoBaseUrl, pageUrl(pkg), sourceLabel)
            ?: throw IllegalStateException(
                "$pkg was not found in the $sourceLabel repository index. " +
                    "It may have been removed or archived."
            )
    }
}

private object FdroidSource : FdroidRepoSource(
    indexUrl = "https://f-droid.org/repo/index-v1.json",
    repoBaseUrl = "https://f-droid.org/repo",
    sourceLabel = "F-Droid"
) {
    override val kind = AppSourceKind.FDROID
    override fun packageName(url: HttpUrl) = fdroidPackageName(url)
    override fun pageUrl(packageName: String) =
        "https://f-droid.org/packages/$packageName/"
}

private object IzzyOnDroidSource : FdroidRepoSource(
    indexUrl = "https://apt.izzysoft.de/fdroid/repo/index-v1.json",
    repoBaseUrl = "https://apt.izzysoft.de/fdroid/repo",
    sourceLabel = "IzzyOnDroid"
) {
    override val kind = AppSourceKind.IZZYONDROID
    override fun packageName(url: HttpUrl) = izzyPackageName(url)
    override fun pageUrl(packageName: String) =
        "https://apt.izzysoft.de/fdroid/index/apk/$packageName"
}

private object DirectApkSource : AppSourceProvider {
    override val kind = AppSourceKind.DIRECT_APK
    override fun supports(url: HttpUrl) = url.encodedPath.endsWith(".apk", true)
    override fun normalize(url: HttpUrl) = url.toString()

    override suspend fun latestRelease(sourceUrl: String, client: OkHttpClient, assetPattern: String?): SourceRelease {
        val url = sourceUrl.toHttpUrl()
        require(url.isHttps) { "APK links must use HTTPS." }
        val fileName = url.pathSegments.lastOrNull { it.isNotBlank() } ?: "app.apk"
        val stem = fileName.removeSuffix(".apk").removeSuffix(".APK")
        // A version-looking part of the file name (app-1.2.3.apk) is used as
        // the version label; otherwise the file name itself is shown and no
        // update is claimed from it. The APK is still signature-checked
        // against the installed/trusted certificate before install.
        val version = Regex("\\d+(?:\\.\\d+){1,3}").find(stem)?.value ?: stem
        return SourceRelease(
            version = version,
            releaseUrl = sourceUrl,
            apkUrl = sourceUrl,
            notes = "Direct APK link. No release notes or published hash are " +
                "available from this source; the signing certificate is " +
                "checked before install.",
            apkName = fileName
        )
    }
}
