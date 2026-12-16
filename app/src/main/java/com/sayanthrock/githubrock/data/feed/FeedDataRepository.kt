successfully downloaded text file (SHA: 36afc3ca6c7b70edeaad938424413b1e81589bcd)
package com.sayanthrock.githubrock.data.feed

import android.content.Context
import com.sayanthrock.githubrock.data.backend.BackendEndpointStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

enum class FeedSource { BackendApi, CachedDataFeed, OfflineCache, BundledFeed, Unavailable }

data class FeedResult(
    val repositories: List<FeedRepository>,
    val source: FeedSource,
    val lastUpdated: String? = null,
    val error: String? = null,
)

data class CollectionsResult(
    val entries: List<CollectionEntry>,
    val source: FeedSource,
    val lastUpdated: String? = null,
    val error: String? = null,
)

/**
 * Source order (Feature 4/5): backend API when configured -> verified
 * cached-data JSON -> last good on-device cache -> (collections only) the
 * bundled curated snapshot shipped in assets, so the shelf is never empty
 * just because the backend-data pipeline has not published yet.
 * A successful remote payload is written to the offline cache. Failures are
 * surfaced honestly; an empty/unavailable feed is never filled with fake data.
 */
@Singleton
class FeedDataRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val endpointStore: BackendEndpointStore,
) {
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS).readTimeout(20, TimeUnit.SECONDS).build()

    suspend fun installableFeed(): FeedResult = withContext(Dispatchers.IO) {
        var lastError: String? = null
        val urls = buildList {
            endpointStore.endpoint()?.let { add(it.trimEnd('/') + "/v1/feed" to FeedSource.BackendApi) }
            add(CACHED_DATA_BASE + "installable/feed.json" to FeedSource.CachedDataFeed)
        }
        for ((url, source) in urls) {
            runCatching { fetch(url) }
                .onSuccess { body ->
                    val envelope = parseFeed(body)
                    if (envelope != null) {
                        writeCache(INSTALLABLE_CACHE, body)
                        return@withContext FeedResult(
                            dedupeFeed(envelope.repositories), source, envelope.lastUpdated,
                        )
                    }
                    lastError = "Feed data could not be read."
                }
                .onFailure { lastError = it.message ?: "Feed unavailable." }
        }
        readCache(INSTALLABLE_CACHE)?.let { body ->
            parseFeed(body)?.let { envelope ->
                return@withContext FeedResult(
                    dedupeFeed(envelope.repositories), FeedSource.OfflineCache,
                    envelope.lastUpdated, lastError,
                )
            }
        }
        FeedResult(emptyList(), FeedSource.Unavailable, error = lastError ?: "No feed data available yet.")
    }

    suspend fun collections(): CollectionsResult = withContext(Dispatchers.IO) {
        var lastError: String? = null
        val urls = buildList {
            endpointStore.endpoint()?.let { add(it.trimEnd('/') + "/v1/collections" to FeedSource.BackendApi) }
            add(COLLECTIONS_DATA_BASE + "collections/collections.json" to FeedSource.CachedDataFeed)
        }
        for ((url, source) in urls) {
            runCatching { fetch(url) }
                .onSuccess { body ->
                    val envelope = runCatching { json.decodeFromString<CollectionsEnvelope>(body) }.getOrNull()
                    if (envelope != null) {
                        writeCache(COLLECTIONS_CACHE, body)
                        return@withContext CollectionsResult(
                            filterCollections(envelope.entries, null), source, envelope.lastUpdated,
                        )
                    }
                    lastError = "Collections data could not be read."
                }
                .onFailure { lastError = it.message ?: "Collections unavailable." }
        }
        readCache(COLLECTIONS_CACHE)?.let { body ->
            runCatching { json.decodeFromString<CollectionsEnvelope>(body) }.getOrNull()?.let { envelope ->
                return@withContext CollectionsResult(
                    filterCollections(envelope.entries, null), FeedSource.OfflineCache,
                    envelope.lastUpdated, lastError,
                )
            }
        }
        // Bundled curated snapshot: real entries verified against GitHub at
        // build time (see docs/CURATED_COLLECTIONS_FEED.md). Remote data
        // above always wins when it is reachable, so this only fills the
        // gap until the backend-data pipeline publishes collections.json.
        readBundledCollections()?.let { envelope ->
            return@withContext CollectionsResult(
                filterCollections(envelope.entries, null), FeedSource.BundledFeed,
                envelope.lastUpdated, lastError,
            )
        }
        CollectionsResult(emptyList(), FeedSource.Unavailable, error = lastError ?: "No collections data available yet.")
    }

    /** Envelope or bare repository list, both accepted; anything else -> null. */
    internal fun parseFeed(body: String): FeedEnvelope? =
        runCatching { json.decodeFromString<FeedEnvelope>(body) }.getOrNull()
            ?.takeIf { it.repositories.isNotEmpty() || body.contains("repositories") }
            ?: runCatching { json.decodeFromString<List<FeedRepository>>(body) }.getOrNull()
                ?.let { FeedEnvelope(totalCount = it.size, repositories = it) }

    private fun fetch(url: String): String {
        val request = Request.Builder().url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "GitHub-Rock")
            .build()
        client.newCall(request).execute().use { response ->
            check(response.isSuccessful) { "Feed request failed (HTTP ${response.code})." }
            return response.body?.string() ?: error("Empty feed response.")
        }
    }

    private fun readBundledCollections(): CollectionsEnvelope? = runCatching {
        val body = context.assets.open(BUNDLED_COLLECTIONS_ASSET)
            .bufferedReader().use { it.readText() }
        json.decodeFromString<CollectionsEnvelope>(body)
            .takeIf { it.entries.isNotEmpty() }
    }.getOrNull()

    private fun cacheFile(name: String) = File(context.filesDir, "feed-cache/$name")
    private fun writeCache(name: String, body: String) {
        runCatching { cacheFile(name).apply { parentFile?.mkdirs() }.writeText(body) }
    }
    private fun readCache(name: String): String? =
        runCatching { cacheFile(name).takeIf { it.isFile }?.readText() }.getOrNull()

    companion object {
        const val CACHED_DATA_BASE =
            "https://raw.githubusercontent.com/Sayanthrock-Developer/GitHub-Rock-backend-data/main/cached-data/"

        /**
         * Published curated-collections feed. It lives in this repository
         * (cached-data/collections/collections.json) so it is served as soon
         * as it lands on main, without waiting for a separate backend.
         */
        const val COLLECTIONS_DATA_BASE =
            "https://raw.githubusercontent.com/Sayanthrock-Developer/GitHub-Rock/main/cached-data/"
        const val BUNDLED_COLLECTIONS_ASSET = "collections/collections.json"
        private const val INSTALLABLE_CACHE = "installable-feed.json"
        private const val COLLECTIONS_CACHE = "collections.json"
    }
}

/** Local bookmarks for collection/feed entries, keyed by full_name. */
@Singleton
class BookmarkStore @Inject constructor(@ApplicationContext context: Context) {
    private val prefs = context.getSharedPreferences("github_rock_bookmarks", Context.MODE_PRIVATE)
    fun isBookmarked(fullName: String): Boolean = fullName.lowercase() in all()
    fun all(): Set<String> = prefs.getStringSet(KEY, emptySet()).orEmpty()
    fun toggle(fullName: String): Boolean {
        val key = fullName.lowercase()
        val next = all().toMutableSet()
        val added = if (key in next) { next.remove(key); false } else { next.add(key); true }
        prefs.edit().putStringSet(KEY, next).apply()
        return added
    }
    private companion object { const val KEY = "bookmarked_repositories" }
}
