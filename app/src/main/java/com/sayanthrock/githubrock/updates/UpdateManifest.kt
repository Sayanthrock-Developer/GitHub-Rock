package com.sayanthrock.githubrock.updates

import java.net.URI
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Shared-IP update-check fallback helpers.
 *
 * Anonymous GitHub REST quota is shared per public IP, so a rate-limited
 * API check must not look like "up to date". When the API is rate-limited
 * (or there is no token), GitHub Rock can read a small release manifest
 * through the direct latest-release download route, which does not spend
 * anonymous REST quota, and fall back to the releases Atom feed.
 *
 * Manifest convention (documented in docs/UPDATE_MANIFEST.md): a release
 * may attach `github-rock-update.json` (or `<repository>-update.json`)
 * with {"version": "...", "asset": "app.apk", "size": 123, "sha256": "..."}.
 * No article or third-party code is copied.
 */
@Serializable
data class UpdateManifest(
    val version: String,
    val asset: String,
    val size: Long,
    val sha256: String
)

enum class UpdateCheckOutcome { UpdateAvailable, UpToDate, CheckFailed }

object UpdateManifests {
    private val json = Json { ignoreUnknownKeys = true }
    private val sha256Pattern = Regex("[0-9a-fA-F]{64}")
    private val safeAssetPattern = Regex("[A-Za-z0-9][A-Za-z0-9._+\\-]*\\.apk", RegexOption.IGNORE_CASE)

    /** Manifest file names tried, in order. Predictable names only. */
    fun manifestNames(repository: String): List<String> =
        listOf("github-rock-update.json", "$repository-update.json").distinct()

    fun latestDownloadUrl(owner: String, repo: String, fileName: String): String =
        "https://github.com/$owner/$repo/releases/latest/download/$fileName"

    fun releasesAtomUrl(owner: String, repo: String): String =
        "https://github.com/$owner/$repo/releases.atom"

    /**
     * Parse and validate a manifest. Truncated/mismatched digests, unsafe
     * asset names and non-positive sizes are rejected, never trusted.
     */
    fun parse(body: String): UpdateManifest? {
        val manifest = runCatching { json.decodeFromString<UpdateManifest>(body) }.getOrNull()
            ?: return null
        if (manifest.version.isBlank()) return null
        if (!safeAssetPattern.matches(manifest.asset)) return null
        if (manifest.size <= 0) return null
        if (!sha256Pattern.matches(manifest.sha256.trim())) return null
        return manifest.copy(sha256 = manifest.sha256.trim().lowercase())
    }

    /** Only permitted HTTPS GitHub download hosts may be followed. */
    fun isPermittedRedirect(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        if (uri.userInfo != null) return false
        return uri.host?.lowercase() in setOf(
            "github.com",
            "objects.githubusercontent.com",
            "release-assets.githubusercontent.com"
        )
    }

    /** Rate-limit evidence: 429, or 403 that actually names the limit. */
    fun isRateLimited(statusCode: Int, bodyOrMessage: String?, remainingHeader: String?): Boolean {
        if (statusCode == 429) return true
        if (statusCode != 403) return false
        if (remainingHeader?.trim() == "0") return true
        val text = bodyOrMessage.orEmpty().lowercase()
        return "rate limit" in text || "too many requests" in text
    }

    /**
     * Latest release tag from a releases Atom feed, or null. The feed lists
     * prereleases too; on the stable channel they are skipped so a beta is
     * never recorded as the latest stable release.
     */
    fun latestTagFromAtom(feed: String, includePrereleases: Boolean = true): String? {
        for (entry in feed.split("<entry>").drop(1)) {
            val href = Regex("""href="([^"]+/releases/tag/([^"]+))"""").find(entry) ?: continue
            val tag = href.groupValues[2].substringBefore('"').trim()
                .takeIf(String::isNotBlank)
                ?.let { runCatching { java.net.URLDecoder.decode(it, "UTF-8") }.getOrDefault(it) }
                ?: continue
            if (!includePrereleases && isPrereleaseTag(tag)) continue
            return tag
        }
        return null
    }

    /** Semver-style prerelease suffix: -alpha, -beta.1, -rc2, -preview, -dev… */
    fun isPrereleaseTag(tag: String): Boolean =
        Regex(
            "(?i)[-._](alpha|beta|rc|preview|pre|dev|nightly|snapshot|canary|unstable)([0-9._-]|$)"
        ).containsMatchIn(tag.trim())

    /** Failed checks stay distinct from a successful up-to-date check. */
    fun outcome(updateAvailable: Boolean?, checkFailed: Boolean): UpdateCheckOutcome = when {
        checkFailed -> UpdateCheckOutcome.CheckFailed
        updateAvailable == true -> UpdateCheckOutcome.UpdateAvailable
        else -> UpdateCheckOutcome.UpToDate
    }

    /** Rate-limit reset time in IST, when GitHub provides it. */
    fun resetLabelIst(resetEpochSeconds: Long?): String? {
        if (resetEpochSeconds == null || resetEpochSeconds <= 0) return null
        return runCatching {
            java.time.format.DateTimeFormatter
                .ofPattern("dd MMM yyyy · h:mm a 'IST'", java.util.Locale.ENGLISH)
                .withZone(java.time.ZoneId.of("Asia/Kolkata"))
                .format(java.time.Instant.ofEpochSecond(resetEpochSeconds))
        }.getOrNull()
    }
}
