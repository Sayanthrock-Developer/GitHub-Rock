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
    val installerPackage: String? = null,
    /** Source-repository URL the app itself declares in manifest meta-data. */
    val manifestRepoUrl: String? = null,
    /** Meta-data key the hint came from, shown as evidence. */
    val manifestHintKey: String? = null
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

/** Reads a source-repository hint an app declares about itself in its
 * manifest meta-data. Only values that parse as host/owner/repo on a known
 * forge (or under a clearly source-related key) count; anything else in
 * meta-data is ignored, never guessed at. Pure and unit-tested. */
object ManifestHint {
    private val forgeHosts = setOf("github.com", "codeberg.org", "gitlab.com")
    private val hintWords = listOf("github", "source", "repository", "repo", "upstream", "vcs")

    /** Returns (key, normalised repo URL) for the first usable hint. */
    fun extract(metaData: Map<String, String>): Pair<String, String>? {
        for ((key, value) in metaData) {
            val parsed = AutoMatchMatcher.parseRepoUrl(value) ?: continue
            val keyLooksLikeHint = hintWords.any { key.lowercase().contains(it) }
            if (!keyLooksLikeHint && parsed.first !in forgeHosts) continue
            val url = "https://${parsed.first}/${parsed.second}/${parsed.third}"
            return key to url
        }
        return null
    }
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
            } else if (!app.manifestRepoUrl.isNullOrBlank()) {
                // Not in any index, but the app itself declares its source
                // repository in its manifest. Suggest that, for review.
                out += candidate(app, VerifiedIndexEntry(
                    packageName = app.packageName, appName = app.label,
                    sourceRepoUrl = app.manifestRepoUrl, source = IndexSource.MANUAL
                ), exactPackage = true, trackedPackageNames, trackedRepoUrls)
            } else {
                // Possible matches only: same normalised app name, different package.
                // Kept at LOW confidence and clearly labelled; never auto-trusted.
                val norm = normalize(app.label)
                if (norm.length >= 3) {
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
        val signerMismatch = app.signerSha256 != null && entry.signerSha256 != null && !signerMatch
        if (signerMatch) { score += 0.10f; evidence += "Signing certificate matches the index" }
        else if (signerMismatch) {
            // A different signing key means a different build than the index
            // describes. Never present that as high confidence and never
            // auto-link it; the user reviews it explicitly.
            score -= 0.25f
            evidence += "Signing certificate differs from the index (different build/signing key) — review before linking"
        }
        val hint = app.manifestRepoUrl
        if (!hint.isNullOrBlank()) {
            if (entry.sourceRepoUrl != null &&
                hint.trimEnd('/').equals(entry.sourceRepoUrl.trimEnd('/'), ignoreCase = true)) {
                score += 0.15f
                evidence += "App manifest declares this source repository" +
                    (app.manifestHintKey?.let { " ($it)" } ?: "")
            } else {
                evidence += "App manifest declares a different source repository: $hint"
            }
        }
        if (entry.appName != null && normalize(entry.appName) == normalize(app.label)) {
            score += 0.05f; evidence += "App name matches (${entry.appName})"
        }
        score = score.coerceIn(0f, 1f)
        val confidence = when {
            signerMismatch -> MatchConfidence.MEDIUM
            exactPackage && score >= 0.85f -> MatchConfidence.HIGH
            exactPackage && score >= 0.60f -> MatchConfidence.MEDIUM
            else -> MatchConfidence.LOW
        }
        val tracked = app.packageName.lowercase() in trackedPkgs.map { it.lowercase() }.toSet() ||
            (entry.sourceRepoUrl != null &&
                entry.sourceRepoUrl.trimEnd('/').lowercase() in trackedRepos.map { it.trimEnd('/').lowercase() }.toSet())
        return MatchCandidate(app, entry, confidence, score, evidence, tracked)
    }

    /**
     * Strict auto-link rule: only a match that is certain on every signal
     * may be linked without asking — exact package, the installed signing
     * certificate equals the index certificate, a real repository, and
     * either the app's own manifest hint points at that same repository or
     * the entry comes from the verified index. Signer mismatch, name-only
     * matches and index-only guesses always stay in review.
     */
    fun isAutoLinkable(candidate: MatchCandidate): Boolean {
        if (candidate.alreadyTracked) return false
        val app = candidate.installed; val entry = candidate.entry
        if (!app.packageName.equals(entry.packageName, ignoreCase = true)) return false
        val repo = entry.sourceRepoUrl?.takeIf { it.isNotBlank() } ?: return false
        val signerMatch = app.signerSha256 != null && entry.signerSha256 != null &&
            app.signerSha256.equals(entry.signerSha256.replace(":", ""), ignoreCase = true)
        if (!signerMatch) return false
        val hintMatches = !app.manifestRepoUrl.isNullOrBlank() &&
            app.manifestRepoUrl.trimEnd('/').equals(repo.trimEnd('/'), ignoreCase = true)
        return hintMatches || entry.source == IndexSource.VERIFIED_INDEX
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
