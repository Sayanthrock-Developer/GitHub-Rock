package com.sayanthrock.githubrock.data.feed

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant

/**
 * Feature 4 — Installable Apps Only.
 *
 * Data comes from the GitHub-Rock backend API when configured, otherwise the
 * verified JSON feeds published in Sayanthrock-Developer/GitHub-Rock-backend-data
 * under `cached-data/`, otherwise the last good payload cached on device.
 * Installability is derived ONLY from actual release assets: a repository is
 * Android-installable iff its latest verified release carries a real Android
 * `.apk` asset (Alpine `.apk` packages excluded). Windows/macOS/Linux assets
 * never make an entry Android-installable.
 */

enum class AppPlatform(val label: String) {
    Android("Android APK"), Windows("Windows"), MacOs("macOS"), Linux("Linux")
}

enum class InstallableFilter(val label: String) {
    InstallableOnly("Installable Apps Only"),
    AndroidApk("Android APK"),
    Windows("Windows"),
    MacOs("macOS"),
    Linux("Linux"),
    AllPlatforms("All Platforms"),
    OpenSource("Open Source"),
    RecentlyUpdated("Recently Updated"),
    Popular("Popular"),
}

@Serializable
data class FeedAsset(
    val name: String,
    @SerialName("browser_download_url") val browserDownloadUrl: String = "",
    val size: Long = 0,
    @SerialName("download_count") val downloadCount: Long = 0,
    /** Platform asserted by the backend pipeline; re-derived locally, never trusted alone. */
    val platform: String? = null,
)

@Serializable
data class FeedRelease(
    @SerialName("tag_name") val tagName: String = "",
    val name: String? = null,
    @SerialName("published_at") val publishedAt: String? = null,
    val prerelease: Boolean = false,
    val draft: Boolean = false,
    @SerialName("html_url") val htmlUrl: String = "",
    val assets: List<FeedAsset> = emptyList(),
)

@Serializable
data class FeedLicense(@SerialName("spdx_id") val spdxId: String? = null, val name: String? = null)

@Serializable
data class FeedRepository(
    val id: Long = 0,
    val name: String,
    @SerialName("full_name") val fullName: String,
    val owner: Owner = Owner(""),
    val description: String? = null,
    @SerialName("html_url") val htmlUrl: String = "",
    val language: String? = null,
    @SerialName("stargazers_count") val stars: Int = 0,
    @SerialName("forks_count") val forks: Int = 0,
    @SerialName("updated_at") val updatedAt: String = "",
    @SerialName("pushed_at") val pushedAt: String? = null,
    val topics: List<String> = emptyList(),
    val license: FeedLicense? = null,
    val archived: Boolean = false,
    val disabled: Boolean = false,
    /** Latest verified release; null when the repo has none / it is unavailable. */
    @SerialName("latest_release") val latestRelease: FeedRelease? = null,
    /** Platforms asserted by backend; intersected with locally derived ones. */
    val platforms: List<String> = emptyList(),
    @SerialName("package_name") val packageName: String? = null,
    @SerialName("min_android_version") val minAndroidVersion: String? = null,
    @SerialName("target_android_version") val targetAndroidVersion: String? = null,
) {
    val ownerLogin: String get() = owner.login.ifBlank { fullName.substringBefore('/', "") }
    val available: Boolean get() = !archived && !disabled && fullName.contains('/')
    val isOpenSource: Boolean
        get() = license?.spdxId?.let { it.isNotBlank() && !it.equals("NOASSERTION", true) } == true

    /** Platforms proven by actual assets in the latest verified release. */
    val assetPlatforms: Set<AppPlatform>
        get() = latestRelease?.takeUnless { it.draft }?.assets.orEmpty()
            .mapNotNull { classifyAsset(it.name) }.toSet()

    /** Android-installable only with a real Android APK asset. Nothing else counts. */
    val androidInstallable: Boolean get() = available && AppPlatform.Android in assetPlatforms
    val installable: Boolean get() = available && assetPlatforms.isNotEmpty()
    fun assetsFor(platform: AppPlatform): List<FeedAsset> =
        latestRelease?.assets.orEmpty().filter { classifyAsset(it.name) == platform }
    val androidApk: FeedAsset? get() = assetsFor(AppPlatform.Android).maxByOrNull { it.size }

    fun toRepositoryModel(): GitHubRepositoryModel = GitHubRepositoryModel(
        id = if (id != 0L) id else fullName.hashCode().toLong(),
        name = name, fullName = fullName, owner = Owner(ownerLogin, owner.avatarUrl),
        description = description, htmlUrl = htmlUrl.ifBlank { "https://github.com/$fullName" },
        language = language, stars = stars, forks = forks,
        updatedAt = updatedAt.ifBlank { pushedAt.orEmpty() }, topics = topics,
    )
}

/** Envelope used by backend-data cached-data JSON and (mirrored) the backend API. */
@Serializable
data class FeedEnvelope(
    val category: String = "",
    val platform: String? = null,
    @SerialName("lastUpdated") val lastUpdated: String? = null,
    @SerialName("totalCount") val totalCount: Int = 0,
    val repositories: List<FeedRepository> = emptyList(),
    val page: Int? = null,
    @SerialName("next_page") val nextPage: Int? = null,
)

/**
 * Classify a release asset by filename. Returns null for source archives,
 * checksums, signatures and anything not a real platform installer.
 * Alpine Linux `.apk` packages are explicitly NOT Android APKs.
 */
fun classifyAsset(rawName: String): AppPlatform? {
    val name = rawName.lowercase()
    if (name.endsWith(".sha256") || name.endsWith(".sha512") || name.endsWith(".md5") ||
        name.endsWith(".sig") || name.endsWith(".asc") || name.endsWith(".pem") ||
        name.endsWith("-sources.jar") || name.contains("source") && name.endsWith(".zip")
    ) return null
    return when {
        name.endsWith(".apk") ->
            if (name.contains("alpine") || name.contains("-r") && name.contains("x86_64") && !name.contains("android")) null
            else AppPlatform.Android
        name.endsWith(".aab") -> null // Play bundle: not directly installable
        name.endsWith(".exe") || name.endsWith(".msi") || name.endsWith(".msix") -> AppPlatform.Windows
        name.endsWith(".dmg") || name.endsWith(".pkg") && !name.endsWith(".pkg.tar.zst") &&
            !name.endsWith(".pkg.tar.xz") -> AppPlatform.MacOs
        name.endsWith(".appimage") || name.endsWith(".deb") || name.endsWith(".rpm") ||
            name.endsWith(".pkg.tar.zst") || name.endsWith(".pkg.tar.xz") ||
            name.endsWith(".flatpak") || name.endsWith(".snap") -> AppPlatform.Linux
        else -> null
    }
}

/** Dedupe by full_name (case-insensitive), keeping the entry with a release / most stars. */
fun dedupeFeed(repositories: List<FeedRepository>): List<FeedRepository> {
    val byKey = LinkedHashMap<String, FeedRepository>()
    for (repo in repositories) {
        if (!repo.available) continue
        val key = repo.fullName.lowercase()
        val existing = byKey[key]
        byKey[key] = when {
            existing == null -> repo
            existing.latestRelease == null && repo.latestRelease != null -> repo
            repo.stars > existing.stars -> repo
            else -> existing
        }
    }
    return byKey.values.toList()
}

fun filterFeed(
    repositories: List<FeedRepository>,
    filter: InstallableFilter,
    query: String = "",
    now: Instant = Instant.now(),
): List<FeedRepository> {
    val q = query.trim().lowercase()
    val searched = if (q.isBlank()) repositories else repositories.filter {
        q in it.fullName.lowercase() || q in it.name.lowercase() ||
            q in it.description.orEmpty().lowercase() || it.topics.any { t -> q in t.lowercase() }
    }
    val filtered = when (filter) {
        InstallableFilter.InstallableOnly -> searched.filter { it.installable }
        InstallableFilter.AndroidApk -> searched.filter { it.androidInstallable }
        InstallableFilter.Windows -> searched.filter { AppPlatform.Windows in it.assetPlatforms }
        InstallableFilter.MacOs -> searched.filter { AppPlatform.MacOs in it.assetPlatforms }
        InstallableFilter.Linux -> searched.filter { AppPlatform.Linux in it.assetPlatforms }
        InstallableFilter.AllPlatforms -> searched.filter { it.available }
        InstallableFilter.OpenSource -> searched.filter { it.isOpenSource && it.installable }
        InstallableFilter.RecentlyUpdated, InstallableFilter.Popular -> searched.filter { it.installable }
    }
    return when (filter) {
        InstallableFilter.Popular -> filtered.sortedByDescending { it.stars }
        InstallableFilter.RecentlyUpdated -> filtered.sortedByDescending { updatedInstant(it) ?: Instant.EPOCH }
        else -> filtered.sortedWith(
            compareByDescending<FeedRepository> { it.androidInstallable }
                .thenByDescending { it.stars }
        )
    }.also { require(now != Instant.MIN) }
}

fun updatedInstant(repo: FeedRepository): Instant? =
    listOfNotNull(repo.latestRelease?.publishedAt, repo.pushedAt, repo.updatedAt.takeIf { it.isNotBlank() })
        .firstNotNullOfOrNull { runCatching { Instant.parse(it) }.getOrNull() }

/** Client-side pagination over the deduped/filtered list. Page is 1-based. */
data class FeedPage(val items: List<FeedRepository>, val page: Int, val endReached: Boolean)

fun paginateFeed(all: List<FeedRepository>, page: Int, pageSize: Int = 20): FeedPage {
    require(page >= 1 && pageSize > 0)
    val end = (page * pageSize).coerceAtMost(all.size)
    return FeedPage(all.subList(0, end), page, end >= all.size)
}
