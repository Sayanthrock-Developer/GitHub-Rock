package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.forge.ForgeApiClient
import com.sayanthrock.githubrock.core.forge.ForgeUrlParser
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.core.util.ReleaseAssetClassifier
import com.sayanthrock.githubrock.core.util.ReleasePlatform
import com.sayanthrock.githubrock.data.settings.AppPreferences
import kotlinx.coroutines.flow.first
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.source.AppSourceKind
import com.sayanthrock.githubrock.data.source.AppSourceProviders
import okhttp3.OkHttpClient
import javax.inject.Named
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class AppReleaseCheck(
    val trackedApp: TrackedAppEntity,
    val release: Release,
    val apkUrl: String?,
    val updateAvailable: Boolean
)

/**
 * First-party GitHub Releases source adapter for the multi-app updater.
 * Other providers can implement the same source contract without copying Obtainium code.
 */
@Singleton
class GitHubAppUpdateRepository @Inject constructor(
    private val api: GitHubRestApi,
    private val trackedApps: TrackedAppDao,
    private val preferences: AppPreferences,
    @Named("authClient") private val publicSourceClient: OkHttpClient,
    // AppModule-provided client: per-host forge PAT attached only on exact host match.
    private val forgeApi: ForgeApiClient
) {
    private val checkMutex = Mutex()
    suspend fun addRepository(sourceUrl: String): TrackedAppEntity {
        val selfHostedHosts = preferences.forgeHosts.first()
        val forge = ForgeUrlParser.parse(sourceUrl, selfHostedHosts)
        val gitLab = if (forge == null && AppSourceProviders.detect(sourceUrl) == AppSourceKind.GITLAB_RELEASES) {
            parseGitLabRepository(sourceUrl)
        } else null
        val parsed = forge?.let { it.owner to it.repository }
            ?: gitLab
            ?: parseGitHubRepository(sourceUrl)
            ?: throw IllegalArgumentException(
                "Enter a valid HTTPS GitHub, GitLab, Codeberg, Forgejo or Gitea repository URL. " +
                    "For a self-hosted forge, add its host under Tweaks > Network first."
            )
        val canonicalUrl = forge?.sourceUrl
            ?: gitLab?.let { AppSourceProviders.normalize(sourceUrl) }
            ?: "https://github.com/${parsed.first}/${parsed.second}"
        val existing = trackedApps.findBySource(parsed.first, parsed.second)
        if (existing != null && existing.sourceUrl.equals(canonicalUrl, ignoreCase = true)) return existing
        val created = TrackedAppEntity(
            sourceUrl = canonicalUrl,
            owner = parsed.first,
            repository = parsed.second
        )
        val id = trackedApps.upsert(created)
        return created.copy(id = id)
    }

    suspend fun checkForUpdate(id: Long): AppReleaseCheck = checkMutex.withLock {
        val app = trackedApps.findById(id) ?: throw IllegalArgumentException("Tracked app no longer exists.")
        val forge = ForgeUrlParser.parse(app.sourceUrl, preferences.forgeHosts.first())
        val release = when {
            forge != null -> forgeApi.latestStableRelease(forge)
                ?: throw IllegalStateException("No stable release found on ${forge.host}.")
            AppSourceProviders.detect(app.sourceUrl) == AppSourceKind.GITLAB_RELEASES -> {
                val provider = AppSourceProviders.provider(app.sourceUrl)
                    ?: throw IllegalStateException("GitLab release provider is unavailable.")
                val metadata = provider.latestRelease(app.sourceUrl, publicSourceClient)
                val apkAsset = metadata.apkUrl?.let { url ->
                    ReleaseAsset(
                        id = 0L,
                        name = url.substringBefore('?').substringAfterLast('/').ifBlank { "release.apk" },
                        size = 0L,
                        downloadUrl = url,
                        browserDownloadUrl = url
                    )
                }
                Release(
                    id = 0L,
                    tagName = metadata.version.orEmpty(),
                    name = metadata.version,
                    body = metadata.notes,
                    htmlUrl = metadata.releaseUrl,
                    assets = listOfNotNull(apkAsset)
                )
            }
            else -> api.latestRelease(app.owner, app.repository)
        }
        if (release.draft || release.prerelease) {
            throw IllegalStateException("The latest public release is a draft or prerelease.")
        }
        val apk = selectApkAsset(release.assets)?.browserDownloadUrl
        val version = release.tagName.ifBlank { release.name.orEmpty() }
        require(version.isNotBlank()) { "The source did not provide a release version." }
        val releaseUrl = release.htmlUrl
            ?: forge?.releaseUrl(release.tagName)
            ?: "https://github.com/${app.owner}/${app.repository}/releases/tag/${release.tagName}"
        val checkedAt = System.currentTimeMillis()
        trackedApps.updateRelease(app.id, version, releaseUrl, release.publishedAt, apk, release.body, checkedAt)
        val refreshed = app.copy(
            latestVersionName = version,
            latestReleaseUrl = releaseUrl,
            latestReleasePublishedAt = release.publishedAt,
            latestApkUrl = apk,
            releaseNotes = release.body,
            lastCheckedAt = checkedAt
        )
        AppReleaseCheck(refreshed, release, apk, isNewerVersion(version, app.installedVersionName))
    }

    suspend fun setInstalledVersion(
        id: Long,
        packageName: String,
        versionName: String?,
        versionCode: Long? = null
    ) = trackedApps.updateInstalledVersion(id, packageName, versionName, versionCode)

    suspend fun remove(id: Long) = trackedApps.delete(id)

    companion object {
        /** Accepts gitlab.com/group/subgroup/repo with optional release-page suffix. */
        fun parseGitLabRepository(raw: String): Pair<String, String>? = runCatching {
            val uri = URI(raw.trim().let { if ("://" in it) it else "https://$it" })
            if (!uri.scheme.equals("https", true) || !uri.host.equals("gitlab.com", true)) return null
            val parts = uri.path.trim('/').split('/').filter(String::isNotBlank)
                .takeWhile { it != "-" }
            if (parts.size < 2) return null
            val owner = parts.dropLast(1).joinToString("/")
            val repo = parts.last().removeSuffix(".git")
            if (owner.split('/').any { !it.matches(Regex("[A-Za-z0-9_.-]{1,64}")) } ||
                !repo.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) return null
            owner to repo
        }.getOrNull()

        /** Accepts github.com/owner/repo with optional .git suffix and trailing path. */
        fun parseGitHubRepository(raw: String): Pair<String, String>? = runCatching {
            val uri = URI(raw.trim().let { if ("://" in it) it else "https://$it" })
            if (!uri.scheme.equals("https", true) || !uri.host.equals("github.com", true)) return null
            val parts = uri.path.trim('/').split('/').filter(String::isNotBlank)
            if (parts.size < 2) return null
            val owner = parts[0]
            val repo = parts[1].removeSuffix(".git")
            if (!owner.matches(Regex("[A-Za-z0-9-]{1,39}")) ||
                !repo.matches(Regex("[A-Za-z0-9_.-]{1,100}"))) return null
            owner to repo
        }.getOrNull()

        /**
         * Compares common semantic version tags. Unknown/non-numeric tags are treated as
         * not newer rather than guessing and prompting users to install an arbitrary build.
         */
        fun isNewerVersion(latest: String?, installed: String?): Boolean {
            if (latest.isNullOrBlank() || installed.isNullOrBlank()) return false
            val latestVersion = parseVersion(latest) ?: return false
            val installedVersion = parseVersion(installed) ?: return false
            val length = maxOf(latestVersion.first.size, installedVersion.first.size)
            for (index in 0 until length) {
                val left = latestVersion.first.getOrElse(index) { 0L }
                val right = installedVersion.first.getOrElse(index) { 0L }
                if (left != right) return left > right
            }
            val latestPre = latestVersion.second
            val installedPre = installedVersion.second
            if (latestPre == null) return installedPre != null
            if (installedPre == null) return false
            val count = minOf(latestPre.size, installedPre.size)
            for (index in 0 until count) {
                val left = latestPre[index]
                val right = installedPre[index]
                if (left == right) continue
                val leftNumber = left.toLongOrNull()
                val rightNumber = right.toLongOrNull()
                return when {
                    leftNumber != null && rightNumber != null -> leftNumber > rightNumber
                    leftNumber != null -> false
                    rightNumber != null -> true
                    else -> left > right
                }
            }
            return latestPre.size > installedPre.size
        }

        /**
         * Pick the installable Android APK from a release: prefer the device
         * architecture/universal build (via the shared classifier) instead of
         * simply the largest file, and never pick Alpine/apk-tools packages.
         */
        fun selectApkAsset(assets: List<ReleaseAsset>): ReleaseAsset? {
            val apks = assets.filter { asset ->
                asset.name.endsWith(".apk", ignoreCase = true) &&
                    !asset.name.contains("alpine", ignoreCase = true) &&
                    !asset.name.contains("apk-tools", ignoreCase = true) &&
                    !asset.browserDownloadUrl.isNullOrBlank()
            }
            return ReleaseAssetClassifier.preferredAsset(apks, ReleasePlatform.Android)
                ?: apks.maxByOrNull { it.size }
        }

        private fun parseVersion(value: String): Pair<List<Long>, List<String>?>? {
            // Accept common tag shapes: v1.2.3, release-1.2.3, app-v1.2.3.
            val raw = value.trim()
            val versionStart = Regex("\\d+(\\.\\d+)+").find(raw)?.range?.first
            val normalized = (if (versionStart != null && versionStart > 0) raw.substring(versionStart) else raw)
                .removePrefix("v").removePrefix("V").substringBefore('+')
            val core = normalized.substringBefore('-')
            if (core.isBlank() || !core.matches(Regex("\\d+(\\.\\d+)*"))) return null
            val numbers = core.split('.').map { it.toLongOrNull() ?: return null }
            val pre = normalized.substringAfter('-', "").takeIf(String::isNotBlank)?.split('.')
            return numbers to pre
        }

        private fun numericVersion(value: String): List<Long>? {
            val normalized = value.trim().removePrefix("v").removePrefix("V")
            val core = normalized.substringBefore('-').substringBefore('+')
            if (core.isBlank() || !core.matches(Regex("\\d+(\\.\\d+)*"))) return null
            return core.split('.').map { it.toLongOrNull() ?: return null }
        }
    }
}
