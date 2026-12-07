package com.sayanthrock.githubrock.data.repository

import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.network.GitHubRestApi
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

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
    private val trackedApps: TrackedAppDao
) {
    suspend fun addRepository(sourceUrl: String): TrackedAppEntity {
        val parsed = parseGitHubRepository(sourceUrl)
            ?: throw IllegalArgumentException("Enter a valid public GitHub repository URL.")
        val existing = trackedApps.findBySource(parsed.first, parsed.second)
        if (existing != null) return existing
        val created = TrackedAppEntity(
            sourceUrl = "https://github.com/${parsed.first}/${parsed.second}",
            owner = parsed.first,
            repository = parsed.second
        )
        val id = trackedApps.upsert(created)
        return created.copy(id = id)
    }

    suspend fun checkForUpdate(id: Long): AppReleaseCheck {
        val app = trackedApps.findById(id) ?: throw IllegalArgumentException("Tracked app no longer exists.")
        val release = api.latestRelease(app.owner, app.repository)
        if (release.draft || release.prerelease) {
            throw IllegalStateException("The latest public release is a draft or prerelease.")
        }
        val apk = release.assets
            .filter { it.name.endsWith(".apk", ignoreCase = true) }
            .maxByOrNull { it.size }
            ?.browserDownloadUrl
        val version = release.tagName.ifBlank { release.name.orEmpty() }
        val releaseUrl = "https://github.com/${app.owner}/${app.repository}/releases/tag/${release.tagName}"
        trackedApps.updateRelease(
            id = app.id,
            version = version,
            releaseUrl = releaseUrl,
            apkUrl = apk,
            notes = release.body,
            checkedAt = System.currentTimeMillis()
        )
        val refreshed = app.copy(
            latestVersionName = version,
            latestReleaseUrl = releaseUrl,
            latestApkUrl = apk,
            releaseNotes = release.body,
            lastCheckedAt = System.currentTimeMillis()
        )
        return AppReleaseCheck(
            trackedApp = refreshed,
            release = release,
            apkUrl = apk,
            updateAvailable = isNewerVersion(version, app.installedVersionName)
        )
    }

    suspend fun setInstalledVersion(id: Long, packageName: String, versionName: String?) =
        trackedApps.updateInstalledVersion(id, packageName, versionName, null)

    suspend fun remove(id: Long) = trackedApps.delete(id)

    companion object {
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
            val latestParts = numericVersion(latest) ?: return false
            val installedParts = numericVersion(installed) ?: return false
            val length = maxOf(latestParts.size, installedParts.size)
            for (index in 0 until length) {
                val left = latestParts.getOrElse(index) { 0L }
                val right = installedParts.getOrElse(index) { 0L }
                if (left != right) return left > right
            }
            return false
        }

        private fun numericVersion(value: String): List<Long>? {
            val normalized = value.trim().removePrefix("v").removePrefix("V")
            val core = normalized.substringBefore('-').substringBefore('+')
            if (core.isBlank() || !core.matches(Regex("\\d+(\\.\\d+)*"))) return null
            return core.split('.').map { it.toLongOrNull() ?: return null }
        }
    }
}
