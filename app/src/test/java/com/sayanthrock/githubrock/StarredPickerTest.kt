package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.updates.ApkBadge
import com.sayanthrock.githubrock.updates.StarredPicker
import com.sayanthrock.githubrock.updates.StarredPickerFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Starred picker: APK badge, search/filter, bounded badge batches, selection. */
class StarredPickerTest {
    private fun repo(
        id: Long,
        fullName: String,
        description: String? = null,
        language: String? = null,
        topics: List<String> = emptyList()
    ) = GitHubRepositoryModel(
        id = id,
        name = fullName.substringAfter('/'),
        fullName = fullName,
        owner = Owner(login = fullName.substringBefore('/')),
        description = description,
        htmlUrl = "https://github.com/$fullName",
        language = language,
        topics = topics
    )

    private fun asset(name: String) = ReleaseAsset(
        id = 1,
        name = name,
        size = 1_000L,
        downloadUrl = "https://api.github.com/assets/1",
        browserDownloadUrl = "https://github.com/o/r/releases/download/$name"
    )

    @Test
    fun badgeOnlyWhenLatestReleaseReallyHasApk() {
        assertEquals(
            ApkBadge.HAS_APK,
            StarredPicker.badgeFor(
                Release(id = 1, tagName = "v1", assets = listOf(asset("app.APK")))
            )
        )
        assertEquals(
            ApkBadge.NO_APK,
            StarredPicker.badgeFor(
                Release(id = 2, tagName = "v1", assets = listOf(asset("app.zip")))
            )
        )
        assertEquals(
            ApkBadge.NO_APK,
            StarredPicker.badgeFor(Release(id = 3, tagName = "v1"))
        )
    }

    @Test
    fun trackedRowsReuseProvenBadgeAndCannotBeSelected() {
        val items = StarredPicker.items(
            starred = listOf(repo(1, "Owner/App"), repo(2, "owner/lib"), repo(3, "owner/new")),
            tracked = mapOf(
                StarredPicker.key("owner", "app") to
                    StarredPicker.TrackedBadgeHint(hasApk = true, checked = true, latestTag = "v2"),
                StarredPicker.key("owner/lib") to
                    StarredPicker.TrackedBadgeHint(hasApk = false, checked = true)
            )
        )
        assertTrue(items[0].alreadyTracked)
        assertEquals(ApkBadge.HAS_APK, items[0].badge)
        assertEquals("v2", items[0].latestTag)
        assertEquals(ApkBadge.NO_APK, items[1].badge)
        assertFalse(items[2].alreadyTracked)
        assertEquals(ApkBadge.UNKNOWN, items[2].badge)
        // Tracked rows never enter the selection, even via select-shown.
        assertEquals(emptySet<Long>(), StarredPicker.toggle(emptySet(), items[0]))
        assertEquals(setOf(3L), StarredPicker.selectVisible(emptySet(), items))
        assertEquals(setOf(3L), StarredPicker.toggle(emptySet(), items[2]))
        assertEquals(emptySet<Long>(), StarredPicker.toggle(setOf(3L), items[2]))
    }

    @Test
    fun searchAndFiltersMatchNameDescriptionLanguageTopicsAndBadge() {
        val items = StarredPicker.items(
            starred = listOf(
                repo(1, "a/player", description = "Music app", language = "Kotlin"),
                repo(2, "b/reader", topics = listOf("android", "books")),
                repo(3, "c/tool", language = "Rust")
            ),
            tracked = mapOf(
                StarredPicker.key("c/tool") to
                    StarredPicker.TrackedBadgeHint(hasApk = true, checked = true)
            )
        ).map { if (it.repository.id == 1L) it.copy(badge = ApkBadge.HAS_APK) else it }

        assertEquals(
            listOf(1L),
            StarredPicker.filter(items, "music", StarredPickerFilter.ALL).map { it.repository.id }
        )
        assertEquals(
            listOf(2L),
            StarredPicker.filter(items, "books", StarredPickerFilter.ALL).map { it.repository.id }
        )
        assertEquals(
            listOf(1L, 3L),
            StarredPicker.filter(items, "", StarredPickerFilter.APK_ONLY).map { it.repository.id }
        )
        assertEquals(
            listOf(1L, 2L),
            StarredPicker.filter(items, "", StarredPickerFilter.NOT_TRACKED).map { it.repository.id }
        )
        assertTrue(StarredPicker.filter(items, "missing", StarredPickerFilter.ALL).isEmpty())
    }

    @Test
    fun badgeChecksAreBoundedAndVisibleRowsGoFirst() {
        val items = StarredPicker.items(
            starred = (1L..100L).map { repo(it, "o/r$it") },
            tracked = emptyMap()
        )
        val batch = StarredPicker.nextBadgeChecks(items, visibleIds = listOf(90L, 91L))
        assertEquals(StarredPicker.BADGE_BATCH_SIZE, batch.size)
        assertEquals(listOf(90L, 91L), batch.take(2).map { it.repository.id })

        // Proven badges are never re-checked; failed ones may be retried.
        val settled = items.map {
            when (it.repository.id) {
                1L -> it.copy(badge = ApkBadge.HAS_APK)
                2L -> it.copy(badge = ApkBadge.NO_RELEASE)
                3L -> it.copy(badge = ApkBadge.FAILED)
                else -> it.copy(badge = ApkBadge.NO_APK)
            }
        }
        assertEquals(
            listOf(3L),
            StarredPicker.nextBadgeChecks(settled, emptyList()).map { it.repository.id }
        )
    }
}
