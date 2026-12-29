package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import com.sayanthrock.githubrock.core.model.Owner
import com.sayanthrock.githubrock.data.feed.SmartFeedSignals
import com.sayanthrock.githubrock.data.feed.deriveSmartFeedInterests
import com.sayanthrock.githubrock.data.feed.rankSmartFeed
import com.sayanthrock.githubrock.data.feed.smartFeedQueries
import com.sayanthrock.githubrock.data.feed.smartFeedSearchWords
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartFeedTest {
    private fun repo(
        fullName: String,
        stars: Int = 100,
        language: String? = "Kotlin",
        topics: List<String> = listOf("android"),
        description: String? = "An Android app",
        archived: Boolean = false,
        private: Boolean = false,
    ) = GitHubRepositoryModel(
        id = fullName.hashCode().toLong(),
        name = fullName.substringAfter('/'),
        fullName = fullName,
        owner = Owner(fullName.substringBefore('/')),
        description = description,
        htmlUrl = "https://github.com/$fullName",
        language = language,
        stars = stars,
        forks = 10,
        updatedAt = "2026-12-20T00:00:00Z",
        topics = topics,
        archived = archived,
        private = private,
    )

    private val signals = SmartFeedSignals(
        savedFullNames = setOf("acme/saved-app", "acme/tracked-app"),
        savedRepositories = listOf(
            repo("acme/saved-app", topics = listOf("android", "compose")),
            repo("acme/tracked-app", topics = listOf("android")),
        ),
        searchTerms = listOf("offline music player"),
    )

    @Test fun interestsComeFromSavedAndSearchedSignals() {
        val interests = deriveSmartFeedInterests(signals)
        assertEquals(2, interests.topics["android"])
        assertEquals(1, interests.topics["compose"])
        assertEquals(2, interests.languages["kotlin"])
        assertEquals(2, interests.owners["acme"])
        assertEquals("acme/saved-app", interests.topicSeed["android"])
        assertEquals(listOf("offline music player"), interests.searchTerms)
        assertFalse(interests.isEmpty)
    }

    @Test fun noSignalsMeansNoInterestsAndNoQueries() {
        val interests = deriveSmartFeedInterests(SmartFeedSignals())
        assertTrue(interests.isEmpty)
        assertTrue(smartFeedQueries(interests).isEmpty())
        assertFalse(SmartFeedSignals().hasSignals)
    }

    @Test fun queriesAreBoundedAndPinnedToPublicRepositories() {
        val queries = smartFeedQueries(deriveSmartFeedInterests(signals))
        assertTrue(queries.size in 1..4)
        assertTrue(queries.all { "is:public" in it.query && "archived:false" in it.query })
        assertTrue(queries.any { it.query.startsWith("topic:android") })
        assertTrue(queries.any { "offline music player" in it.query })
    }

    @Test fun savedSearchQualifiersCannotWidenTheFeed() {
        assertEquals(
            listOf("music", "player"),
            smartFeedSearchWords("is:private language:kotlin \"music player\""),
        )
        val interests = deriveSmartFeedInterests(
            SmartFeedSignals(searchTerms = listOf("is:private music"))
        )
        val queries = smartFeedQueries(interests)
        assertTrue(queries.none { "is:private" in it.query })
        assertTrue(queries.all { "is:public" in it.query })
    }

    @Test fun rankingExcludesSavedArchivedPrivateAndExplainsMatches() {
        val interests = deriveSmartFeedInterests(signals)
        val items = rankSmartFeed(
            candidates = listOf(
                repo("acme/saved-app", stars = 9999),
                repo("other/old-app", archived = true),
                repo("other/secret-app", private = true),
                repo("other/compose-ui", stars = 500, topics = listOf("android", "compose")),
                repo("other/music-box", stars = 50, language = "Rust", topics = listOf("music"),
                    description = "Offline music player for everyone"),
                repo("other/unrelated", stars = 99999, language = "Go", topics = listOf("database"),
                    description = "A database engine"),
            ),
            interests = interests,
            excludedFullNames = signals.savedFullNames,
            now = Instant.parse("2026-12-28T00:00:00Z"),
        )
        val names = items.map { it.repository.fullName }
        assertFalse("acme/saved-app" in names)
        assertFalse("other/old-app" in names)
        assertFalse("other/secret-app" in names)
        assertFalse("other/unrelated" in names)
        assertEquals("other/compose-ui", names.first())
        assertTrue(items.first().reasons.any { "acme/saved-app" in it })
        val music = items.first { it.repository.fullName == "other/music-box" }
        assertTrue(music.reasons.any { "offline music player" in it })
    }

    @Test fun rankingDedupesAndRespectsLimit() {
        val interests = deriveSmartFeedInterests(signals)
        val candidates = (1..40).map { index ->
            repo("owner$index/app$index", stars = index)
        } + repo("owner1/app1", stars = 1)
        val items = rankSmartFeed(
            candidates = candidates,
            interests = interests,
            excludedFullNames = emptySet(),
            limit = 10,
            now = Instant.parse("2026-12-28T00:00:00Z"),
        )
        assertEquals(10, items.size)
        assertEquals(items.size, items.map { it.repository.fullName.lowercase() }.distinct().size)
    }
}
