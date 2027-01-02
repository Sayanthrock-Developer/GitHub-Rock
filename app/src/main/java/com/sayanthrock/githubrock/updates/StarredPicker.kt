package com.sayanthrock.githubrock.updates

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Release
import java.util.Locale

/**
 * Starred-repository picker helpers (komi-style behaviour, own code).
 *
 * The picker lists every starred repository and lets the user choose which
 * ones become tracked apps, instead of blindly adding the first page.
 * Whether the latest release ships an APK is only known after a real
 * release lookup, so badges start [ApkBadge.UNKNOWN] and are resolved in
 * small bounded batches — checking hundreds of starred repositories at
 * once would burn the shared GitHub rate limit.
 */
enum class ApkBadge { UNKNOWN, HAS_APK, NO_APK, NO_RELEASE, FAILED }

enum class StarredPickerFilter { ALL, APK_ONLY, NOT_TRACKED }

data class StarredPickerItem(
    val repository: GitHubRepositoryModel,
    val alreadyTracked: Boolean,
    val badge: ApkBadge = ApkBadge.UNKNOWN,
    /** Latest release tag once a badge check (or tracking) proved it. */
    val latestTag: String? = null
) {
    val fullName: String get() = repository.fullName
}

object StarredPicker {
    /** Release lookups per badge-check tap; keeps rate-limit use honest. */
    const val BADGE_BATCH_SIZE = 30

    /** Parallel release lookups inside one batch. */
    const val BADGE_CONCURRENCY = 4

    fun key(owner: String, repository: String): String =
        "${owner.trim().lowercase(Locale.ROOT)}/${repository.trim().lowercase(Locale.ROOT)}"

    fun key(fullName: String): String = fullName.trim().lowercase(Locale.ROOT)

    /**
     * Build picker rows from the full starred list. Already-tracked rows
     * reuse what tracking already proved (latest APK URL / a completed
     * check) so no extra API call is spent on them.
     */
    fun items(
        starred: List<GitHubRepositoryModel>,
        tracked: Map<String, TrackedBadgeHint>
    ): List<StarredPickerItem> = starred.map { repository ->
        val hint = tracked[key(repository.fullName)]
        StarredPickerItem(
            repository = repository,
            alreadyTracked = hint != null,
            badge = when {
                hint == null -> ApkBadge.UNKNOWN
                hint.hasApk -> ApkBadge.HAS_APK
                hint.checked -> ApkBadge.NO_APK
                else -> ApkBadge.UNKNOWN
            },
            latestTag = hint?.latestTag
        )
    }

    /** What an already-tracked app row proves about its latest release. */
    data class TrackedBadgeHint(
        val hasApk: Boolean,
        val checked: Boolean,
        val latestTag: String? = null
    )

    fun filter(
        items: List<StarredPickerItem>,
        query: String,
        filter: StarredPickerFilter
    ): List<StarredPickerItem> {
        val needle = query.trim().lowercase(Locale.ROOT)
        return items.filter { item ->
            val matchesQuery = needle.isEmpty() ||
                item.fullName.lowercase(Locale.ROOT).contains(needle) ||
                item.repository.description.orEmpty().lowercase(Locale.ROOT).contains(needle) ||
                item.repository.language.orEmpty().lowercase(Locale.ROOT).contains(needle) ||
                item.repository.topics.any { it.lowercase(Locale.ROOT).contains(needle) }
            matchesQuery && when (filter) {
                StarredPickerFilter.ALL -> true
                StarredPickerFilter.APK_ONLY -> item.badge == ApkBadge.HAS_APK
                StarredPickerFilter.NOT_TRACKED -> !item.alreadyTracked
            }
        }
    }

    /**
     * Next rows whose badge still needs a release lookup: the rows the
     * user is looking at first, then the rest, capped at one batch.
     * Already-tracked rows with a proven badge are never re-checked.
     */
    fun nextBadgeChecks(
        items: List<StarredPickerItem>,
        visibleIds: List<Long>,
        limit: Int = BADGE_BATCH_SIZE
    ): List<StarredPickerItem> {
        val unknown = items.filter { it.badge == ApkBadge.UNKNOWN || it.badge == ApkBadge.FAILED }
        val visibleOrder = visibleIds.withIndex().associate { (index, id) -> id to index }
        return unknown
            .sortedBy { visibleOrder[it.repository.id] ?: Int.MAX_VALUE }
            .take(limit.coerceAtLeast(0))
    }

    fun badgeFor(release: Release): ApkBadge =
        if (release.assets.any { it.name.endsWith(".apk", ignoreCase = true) }) {
            ApkBadge.HAS_APK
        } else {
            ApkBadge.NO_APK
        }

    /** Toggle one row; already-tracked rows can never be selected. */
    fun toggle(selected: Set<Long>, item: StarredPickerItem): Set<Long> = when {
        item.alreadyTracked -> selected - item.repository.id
        item.repository.id in selected -> selected - item.repository.id
        else -> selected + item.repository.id
    }

    /** Select every selectable row currently visible (search/filter aware). */
    fun selectVisible(selected: Set<Long>, visible: List<StarredPickerItem>): Set<Long> =
        selected + visible.filterNot { it.alreadyTracked }.map { it.repository.id }
}
