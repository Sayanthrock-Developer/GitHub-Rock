package com.sayanthrock.githubrock.feature.automatch

import android.content.Context
import com.sayanthrock.githubrock.data.local.TrackedAppDao
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Orchestrates scan -> match -> link.
 * A match is linked automatically only when [AutoMatchMatcher.isAutoLinkable]
 * is certain on every signal (exact package + signer match + manifest hint
 * or verified index, and no competing candidate for the same package).
 * Everything else waits for explicit user confirm/reject. Both paths write
 * through the existing GitHubAppUpdateRepository.addRepository +
 * setInstalledVersion (dedupe there is by owner/repository; we additionally
 * dedupe by package here).
 */
@Singleton
class AutoMatchRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val dao: TrackedAppDao,
    private val updates: GitHubAppUpdateRepository
) {
    // Coordinator may replace with the verified-index provider from Features 1-6.
    var indexProvider: VerifiedIndexProvider = FdroidIndexProvider(context)

    private val prefs get() = context.getSharedPreferences("automatch", Context.MODE_PRIVATE)

    /** Candidates still needing review, plus labels auto-linked this scan. */
    data class ScanResult(
        val candidates: List<MatchCandidate>,
        val autoLinked: List<String> = emptyList()
    )

    suspend fun scanAndMatch(onProgress: (lookedAt: Int, phase: String) -> Unit = { _, _ -> }): ScanResult = withContext(Dispatchers.IO) {
        onProgress(0, "Importing matches…")
        val installed = InstalledAppScanner(context).scan { count -> onProgress(count, "Importing matches…") }
        onProgress(installed.size, "Matching installed apps…")
        val index = runCatching { indexProvider.entries() }.getOrDefault(emptyList())
        val tracked = dao.observeAll().first()
        val matched = AutoMatchMatcher.match(
            installed = installed,
            index = index,
            trackedPackageNames = tracked.mapNotNull { it.packageName }.toSet(),
            trackedRepoUrls = tracked.map { it.sourceUrl }.toSet(),
            rejectedKeys = rejectedKeys()
        )
        // Auto-link only unambiguous, certain matches. If two candidates
        // compete for one package, both stay in review.
        val byPackage = matched.groupBy { it.installed.packageName.lowercase() }
        val autoLinked = mutableListOf<String>()
        val linkedPackages = mutableSetOf<String>()
        for (candidate in matched) {
            val pkg = candidate.installed.packageName.lowercase()
            if (pkg in linkedPackages) continue
            if (byPackage[pkg].orEmpty().size != 1) continue
            if (!AutoMatchMatcher.isAutoLinkable(candidate)) continue
            val ok = runCatching { confirm(candidate) }.isSuccess
            if (ok) { autoLinked += candidate.installed.label; linkedPackages += pkg }
        }
        ScanResult(
            candidates = matched.filterNot {
                it.installed.packageName.lowercase() in linkedPackages
            },
            autoLinked = autoLinked
        )
    }

    /** Adds a user-confirmed candidate to Tracked Apps. Returns status message. */
    suspend fun confirm(candidate: MatchCandidate): String {
        val repoUrl = candidate.entry.sourceRepoUrl
            ?: return "This match has no upstream repository to track."
        if (candidate.alreadyTracked) return "Already in Tracked Apps."
        val tracked = dao.observeAll().first()
        if (tracked.any { it.packageName.equals(candidate.installed.packageName, true) })
            return "Already in Tracked Apps."
        val app = updates.addRepository(repoUrl)
        updates.setInstalledVersion(app.id, candidate.installed.packageName,
            candidate.installed.versionName)
        runCatching { updates.checkForUpdate(app.id) }
        return "Added ${candidate.installed.label} to Tracked Apps."
    }

    fun reject(candidate: MatchCandidate) {
        prefs.edit().putStringSet(KEY_REJECTED, rejectedKeys() + candidate.key).apply()
    }

    fun clearRejected() = prefs.edit().remove(KEY_REJECTED).apply()

    private fun rejectedKeys(): Set<String> =
        prefs.getStringSet(KEY_REJECTED, emptySet())?.toSet() ?: emptySet()

    private companion object { const val KEY_REJECTED = "rejected_match_keys" }
}
