package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.data.feed.AppPlatform
import com.sayanthrock.githubrock.data.feed.CollectionCategory
import com.sayanthrock.githubrock.data.feed.CollectionEntry
import com.sayanthrock.githubrock.data.feed.CollectionsEnvelope
import com.sayanthrock.githubrock.data.feed.FeedAsset
import com.sayanthrock.githubrock.data.feed.FeedEnvelope
import com.sayanthrock.githubrock.data.feed.FeedLicense
import com.sayanthrock.githubrock.data.feed.FeedRelease
import com.sayanthrock.githubrock.data.feed.FeedRepository
import com.sayanthrock.githubrock.data.feed.InstallableFilter
import com.sayanthrock.githubrock.data.feed.classifyAsset
import com.sayanthrock.githubrock.data.feed.dedupeFeed
import com.sayanthrock.githubrock.data.feed.filterCollections
import com.sayanthrock.githubrock.data.feed.filterFeed
import com.sayanthrock.githubrock.data.feed.paginateFeed
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallableFeedTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun repo(
        fullName: String, stars: Int = 0, assets: List<String> = emptyList(),
        license: String? = "Apache-2.0", archived: Boolean = false,
    ) = FeedRepository(
        name = fullName.substringAfter('/'), fullName = fullName,
        owner = Owner(fullName.substringBefore('/')), stars = stars, archived = archived,
        license = license?.let { FeedLicense(it) },
        latestRelease = if (assets.isEmpty()) null else FeedRelease(
            tagName = "v1.0", publishedAt = "2026-01-01T00:00:00Z",
            assets = assets.map { FeedAsset(it, "https://example.invalid/$it", 10) },
        ),
    )

    @Test fun classifiesRealInstallersOnly() {
        assertEquals(AppPlatform.Android, classifyAsset("app-release.apk"))
        assertEquals(AppPlatform.Windows, classifyAsset("setup.exe"))
        assertEquals(AppPlatform.Windows, classifyAsset("setup.msi"))
        assertEquals(AppPlatform.MacOs, classifyAsset("app.dmg"))
        assertEquals(AppPlatform.Linux, classifyAsset("app.AppImage"))
        assertEquals(AppPlatform.Linux, classifyAsset("app.pkg.tar.zst"))
        assertNull(classifyAsset("app-alpine-x86_64.apk"))
        assertNull(classifyAsset("app.aab"))
        assertNull(classifyAsset("checksums.sha256"))
        assertNull(classifyAsset("source.zip"))
    }

    @Test fun nonAndroidAssetsNeverMakeAndroidInstallable() {
        val windowsOnly = repo("a/win", assets = listOf("setup.exe"))
        assertTrue(windowsOnly.installable)
        assertFalse(windowsOnly.androidInstallable)
        assertNull(windowsOnly.androidApk)
        assertTrue(repo("a/droid", assets = listOf("app.apk")).androidInstallable)
        assertFalse(repo("a/none").installable) // missing release
        assertFalse(repo("a/gone", assets = listOf("app.apk"), archived = true).installable)
    }

    @Test fun filtersAndSorting() {
        val repos = listOf(
            repo("a/win", stars = 500, assets = listOf("setup.exe")),
            repo("a/droid", stars = 100, assets = listOf("app.apk")),
            repo("a/none", stars = 999),
            repo("a/closed", stars = 50, assets = listOf("app.apk"), license = null),
        )
        assertEquals(listOf("a/droid", "a/closed"),
            filterFeed(repos, InstallableFilter.AndroidApk).map { it.fullName }.sorted())
        assertEquals(listOf("a/win"), filterFeed(repos, InstallableFilter.Windows).map { it.fullName })
        assertEquals(4, filterFeed(repos, InstallableFilter.AllPlatforms).size)
        assertEquals(listOf("a/win", "a/droid"),
            filterFeed(repos, InstallableFilter.OpenSource).map { it.fullName }.sorted())
        assertEquals("a/win", filterFeed(repos, InstallableFilter.Popular).first().fullName)
        assertTrue(filterFeed(repos, InstallableFilter.InstallableOnly).none { it.fullName == "a/none" })
    }

    @Test fun dedupeKeepsReleaseEntryAndPagination() {
        val deduped = dedupeFeed(listOf(repo("A/App"), repo("a/app", assets = listOf("app.apk"))))
        assertEquals(1, deduped.size)
        assertTrue(deduped.single().androidInstallable)
        val many = (1..45).map { repo("a/app$it", assets = listOf("app.apk")) }
        assertEquals(20, paginateFeed(many, 1).items.size)
        assertFalse(paginateFeed(many, 1).endReached)
        assertEquals(45, paginateFeed(many, 3).items.size)
        assertTrue(paginateFeed(many, 3).endReached)
    }

    @Test fun parsesFeedAndCollectionsEnvelopes() {
        val feed = json.decodeFromString<FeedEnvelope>(
            """{"category":"installable","lastUpdated":"2026-01-01T00:00:00Z","totalCount":1,
               "repositories":[{"name":"app","full_name":"a/app","owner":{"login":"a"},
               "latest_release":{"tag_name":"v2","assets":[{"name":"app.apk",
               "browser_download_url":"https://example.invalid/app.apk","size":5}]}}]}""",
        )
        assertTrue(feed.repositories.single().androidInstallable)
        val collections = json.decodeFromString<CollectionsEnvelope>(
            """{"entries":[{"category":"browsers","repository":{"name":"app","full_name":"a/app",
               "owner":{"login":"a"}}}]}""",
        )
        assertEquals(CollectionCategory.Browsers, collections.entries.single().category)
        assertEquals(10, CollectionCategory.entries.size)
    }

    @Test fun collectionFilteringSearchAndInstallable() {
        val entries = listOf(
            CollectionEntry(repo("a/browser", assets = listOf("app.apk")), "browsers"),
            CollectionEntry(repo("a/player", assets = listOf("setup.exe")), "media-players"),
            CollectionEntry(repo("a/browser", assets = listOf("app.apk")), "browsers"), // dupe
        )
        assertEquals(1, filterCollections(entries, CollectionCategory.Browsers).size)
        assertEquals(1, filterCollections(entries, null, installableOnly = true).size)
        assertEquals(1, filterCollections(entries, null, query = "player").size)
    }
}
