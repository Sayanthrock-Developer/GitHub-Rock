package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.feed.CollectionCategory
import com.sayanthrock.githubrock.data.feed.CollectionsEnvelope
import com.sayanthrock.githubrock.data.feed.filterCollections
import java.io.File
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The published feed (cached-data/) and the bundled snapshot (assets/) must
 * both parse into the exact envelope the Curated Collections shelf loads,
 * with real entries in every category and no sample data.
 */
class CuratedCollectionsFeedTest {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private fun load(path: String): CollectionsEnvelope {
        // Unit tests run with the app module as working directory; fall back
        // to the repository root so the test also works from there.
        val file = listOf(File(path), File("app/$path"), File("../$path"))
            .firstOrNull { it.isFile }
            ?: error("Feed file not found: $path")
        return json.decodeFromString(file.readText())
    }

    @Test fun publishedAndBundledFeedsLoadRealEntries() {
        val published = load("../cached-data/collections/collections.json")
        val bundled = load("src/main/assets/collections/collections.json")
        assertEquals(published.entries.size, bundled.entries.size)
        assertTrue("feed must not be empty", published.entries.isNotEmpty())
        assertEquals(published.totalCount, published.entries.size)

        // The shelf's own filter keeps every entry: all categories valid,
        // all repositories available, no duplicates.
        val visible = filterCollections(published.entries, null)
        assertEquals(published.entries.size, visible.size)
        assertEquals(
            CollectionCategory.entries.map { it.id }.toSet(),
            visible.map { it.categoryId }.toSet(),
        )
        assertTrue(visible.all { it.repository.fullName.contains('/') })
        assertTrue(visible.none { it.repository.htmlUrl.contains("example.") })
        assertTrue(visible.all { it.note?.isNotBlank() == true })
    }
}
