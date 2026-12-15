package com.sayanthrock.githubrock.feature.automatch

/** Feature 7: Auto-Match installed apps to verified upstream repositories.
 * Nothing here auto-trusts a match: a candidate only becomes a Tracked App
 * after the user explicitly confirms it in the UI. */

data class InstalledAppInfo(
    val label: String,
    val packageName: String,
    val versionName: String?,
    val versionCode: Long?,
    val isSystemApp: Boolean,
    /** SHA-256 hex of first signing cert, when readable. */
    val signerSha256: String? = null,
    val installerPackage: String? = null
)

enum class IndexSource { VERIFIED_INDEX, FDROID, IZZYONDROID, MANUAL }

data class VerifiedIndexEntry(
    val packageName: String,
    val appName: String?,
    /** Canonical source repository URL, e.g. https://github.com/owner/repo */
    val sourceRepoUrl: String?,
    val source: IndexSource,
    val signerSha256: String? = null,
    val latestVersionName: String? = null
)

enum class MatchConfidence(val score: Float) {
    HIGH(0.95f), MEDIUM(0.70f), LOW(0.40f)
}

data class MatchCandidate(
    val installed: InstalledAppInfo,
    val entry: VerifiedIndexEntry,
    val confidence: MatchConfidence,
    val score: Float,
    /** Human-readable reasons shown to the user before they decide. */
    val evidence: List<String>,
    val alreadyTracked: Boolean = false
) {
    val key: String get() = "${installed.packageName}|${entry.sourceRepoUrl ?: entry.packageName}"
}

/** Pure matching logic (unit-tested). */
object AutoMatchMatcher {

    fun match(
        installed: List<InstalledAppInfo>,
        index: List<VerifiedIndexEntry>,
        trackedPackageNames: Set<String> = emptySet(),
        trackedRepoUrls: Set<String> = emptySet(),
        rejectedKeys: Set<String> = emptySet()
    ): List<MatchCandidate> {
        val byPackage = index.groupBy { it.packageName.lowercase() }
        val out = mutableListOf<MatchCandidate>()
        for (app in installed.filterNot { it.isSystemApp }) {
            val exact = byPackage[app.packageName.lowercase()].orEmpty()
            if (exact.isNotEmpty()) {
                exact.forEach { entry -> out += candidate(app, entry, exactPackage = true,
                    trackedPackageNames, trackedRepoUrls) }
            } else {
                // Possible matches only: same normalised app name, different package.
                // Kept at LOW confidence and clearly labelled; never auto-trusted.
                val norm = normalize(app.label)
                if (norm.length >= 4) {
                    index.filter { it.appName != null && normalize(it.appName) == norm }
                        .take(3)
                        .forEach { entry -> out += candidate(app, entry, exactPackage = false,
                            trackedPackageNames, trackedRepoUrls) }
                }
            }
        }
        return out
            .filterNot { it.key in rejectedKeys }
            .distinctBy { it.key }
            .sortedWith(compareByDescending<MatchCandidate> { it.score }
                .thenBy { it.installed.label.lowercase() })
    }

    private fun candidate(
        app: InstalledAppInfo, entry: VerifiedIndexEntry, exactPackage: Boolean,
        trackedPkgs: Set<String>, trackedRepos: Set<String>
    ): MatchCandidate {
        val evidence = mutableListOf<String>()
        var score = 0f
        if (exactPackage) { score += 0.60f; evidence += "Package name matches exactly (${app.packageName})" }
        else evidence += "App name matches, but package name differs (${entry.packageName})"
        when (entry.source) {
            IndexSource.VERIFIED_INDEX -> { score += 0.20f; evidence += "Listed in the verified app index" }
            IndexSource.FDROID -> { score += 0.15f; evidence += "Listed on F-Droid" }
            IndexSource.IZZYONDROID -> { score += 0.12f; evidence += "Listed on IzzyOnDroid" }
            IndexSource.MANUAL -> evidence += "Manually supplied index entry"
        }
        if (!entry.sourceRepoUrl.isNullOrBlank()) {
            score += 0.10f; evidence += "Upstream source repository: ${entry.sourceRepoUrl}"
        } else evidence += "No upstream source repository in index metadata"
        val signerMatch = app.signerSha256 != null && entry.signerSha256 != null &&
            app.signerSha256.equals(entry.signerSha256.replace(":", ""), ignoreCase = true)
        if (signerMatch) { score += 0.10f; evidence += "Signing certificate matches the index" }
        else if (app.signerSha256 != null && entry.signerSha256 != null)
            evidence += "Signing certificate differs from the index (different build/signing key)"
        if (entry.appName != null && normalize(entry.appName) == normalize(app.label)) {
            score += 0.05f; evidence += "App name matches (${entry.appName})"
        }
        score = score.coerceIn(0f, 1f)
        val confidence = when {
            exactPackage && score >= 0.85f -> MatchConfidence.HIGH
            exactPackage && score >= 0.60f -> MatchConfidence.MEDIUM
            else -> MatchConfidence.LOW
        }
        val tracked = app.packageName.lowercase() in trackedPkgs.map { it.lowercase() }.toSet() ||
            (entry.sourceRepoUrl != null &&
                entry.sourceRepoUrl.trimEnd('/').lowercase() in trackedRepos.map { it.trimEnd('/').lowercase() }.toSet())
        return MatchCandidate(app, entry, confidence, score, evidence, tracked)
    }

    fun normalize(name: String): String =
        name.lowercase().filter { it.isLetterOrDigit() }

    /** owner/repo (or host/owner/repo) parsed from a source URL, null if unusable. */
    fun parseRepoUrl(url: String?): Triple<String, String, String>? {
        if (url.isNullOrBlank()) return null
        val cleaned = url.trim().removeSuffix(".git").trimEnd('/')
        val parts = cleaned.substringAfter("://", cleaned).split('/').filter { it.isNotBlank() }
        if (parts.size < 3) return null
        return Triple(parts[0].lowercase(), parts[1], parts[2])
    }
}
