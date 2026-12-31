package com.sayanthrock.githubrock.updates

import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository

/**
 * Aurora Store equivalents for GitHub Rock's forge app-update surface.
 * No Aurora code is used; these are small, honest helpers over real data.
 */
object ExodusPrivacy {
    private val packagePattern = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")

    /**
     * Latest Exodus Privacy report page for a package, or null when the
     * package name is missing/invalid. Exodus may have no report for the
     * package; the page itself says so, and GitHub Rock never invents
     * tracker data.
     */
    fun reportUrl(packageName: String?): String? {
        val pkg = packageName?.trim().orEmpty()
        if (!packagePattern.matches(pkg)) return null
        return "https://reports.exodus-privacy.eu.org/en/reports/$pkg/latest/"
    }
}

/** One real older (or current) release the user can download. */
/** How a release tag compares with the installed version name. */
enum class VersionRelation { DOWNGRADE, SAME, NEWER, UNKNOWN }

data class OlderVersionOption(
    val tag: String,
    val publishedAt: String?,
    val prerelease: Boolean,
    val releaseUrl: String?,
    val assetId: Long?,
    val assetName: String,
    val assetSize: Long,
    val assetDigest: String?,
    val apkUrl: String,
    /** True when this version is not newer than the installed one. */
    val isDowngradeOrSame: Boolean,
    /**
     * Tag-vs-installedVersionName comparison only. Release assets carry no
     * versionCode, so the real versionCode is verified after download.
     */
    val relation: VersionRelation = VersionRelation.UNKNOWN
)

object OlderVersions {
    /**
     * Downloadable versions from real releases: drafts and releases with
     * no matching APK asset are omitted. The per-app APK file filter is
     * honoured, exactly as for update downloads.
     */
    fun options(releases: List<Release>, app: TrackedAppEntity): List<OlderVersionOption> =
        releases.filter { !it.draft }.mapNotNull { release ->
            val asset = GitHubAppUpdateRepository.selectApkAsset(release.assets, app.assetPattern, pinnedVariant = app.pinnedAssetVariant)
                ?: return@mapNotNull null
            val apkUrl = asset.browserDownloadUrl?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val tag = release.tagName.ifBlank { release.name.orEmpty() }
            if (tag.isBlank()) return@mapNotNull null
            OlderVersionOption(
                tag = tag,
                publishedAt = release.publishedAt,
                prerelease = release.prerelease,
                releaseUrl = release.htmlUrl,
                assetId = asset.id.takeIf { it != 0L },
                assetName = asset.name,
                assetSize = asset.size,
                assetDigest = asset.digest,
                apkUrl = apkUrl,
                isDowngradeOrSame = !app.installedVersionName.isNullOrBlank() &&
                    !GitHubAppUpdateRepository.isNewerVersion(tag, app.installedVersionName),
                relation = relation(tag, app.installedVersionName)
            )
        }

    /**
     * Deliberate-downgrade choices: only releases strictly older than the
     * installed version (by tag comparison). Same/newer/unknown releases
     * are never offered as a downgrade.
     */
    fun downgradeOptions(releases: List<Release>, app: TrackedAppEntity): List<OlderVersionOption> =
        options(releases, app).filter { it.relation == VersionRelation.DOWNGRADE }

    fun relation(tag: String, installedVersionName: String?): VersionRelation {
        val installed = installedVersionName?.trim().orEmpty()
        if (installed.isBlank()) return VersionRelation.UNKNOWN
        if (GitHubAppUpdateRepository.isNewerVersion(tag, installed)) return VersionRelation.NEWER
        if (GitHubAppUpdateRepository.isNewerVersion(installed, tag)) return VersionRelation.DOWNGRADE
        val normalise = { v: String -> v.trim().removePrefix("v").removePrefix("V") }
        return if (normalise(tag).equals(normalise(installed), ignoreCase = true)) {
            VersionRelation.SAME
        } else VersionRelation.UNKNOWN
    }
}
