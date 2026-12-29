package com.sayanthrock.githubrock.data.feed

import com.sayanthrock.githubrock.core.model.GitHubRepositoryModel
import java.time.Instant
import kotlin.math.log10

/**
 * GitHub Rock's own "For you" smart feed.
 *
 * Original design and code for this app. The only borrowed thing is the
 * general idea that a feed can be built from repositories the user saved
 * and searched for; no third-party code, UI, assets or text are used.
 *
 * Everything here is pure and on-device: signals come from bookmarks,
 * favourites, tracked apps and repository search history already stored
 * on the phone, and ranking happens locally over candidates fetched from
 * GitHub search. Nothing about the user's interests is uploaded anywhere.
 */

/** On-device signals the feed is allowed to use. */
data class SmartFeedSignals(
    /** Bookmarked + favourited + tracked repository full names. */
    val savedFullNames: Set<String> = emptySet(),
    /** Details for a bounded sample of [savedFullNames], when available. */
    val savedRepositories: List<GitHubRepositoryModel> = emptyList(),
    /** Recent repository search terms, newest first. */
    val searchTerms: List<String> = emptyList(),
) {
    val hasSignals: Boolean
        get() = savedFullNames.isNotEmpty() || searchTerms.any { it.isNotBlank() }
}

/** Interests derived locally from [SmartFeedSignals]. */
data class SmartFeedInterests(
    val topics: Map<String, Int> = emptyMap(),
    val languages: Map<String, Int> = emptyMap(),
    val owners: Map<String, Int> = emptyMap(),
    val searchTerms: List<String> = emptyList(),
    /** Topic/language/owner -> a saved repository that explains it. */
    val topicSeed: Map<String, String> = emptyMap(),
    val languageSeed: Map<String, String> = emptyMap(),
    val ownerSeed: Map<String, String> = emptyMap(),
) {
    val isEmpty: Boolean
        get() = topics.isEmpty() && languages.isEmpty() && owners.isEmpty() &&
            searchTerms.isEmpty()
}

data class SmartFeedQuery(val query: String, val reason: String)

data class SmartFeedItem(
    val repository: GitHubRepositoryModel,
    val score: Double,
    val reasons: List<String>,
)

private val QUALIFIER_TOKEN = Regex("""^[A-Za-z][A-Za-z0-9_-]*:.*$""")
private val SAFE_TOPIC = Regex("""^[A-Za-z0-9][A-Za-z0-9-]*$""")

/**
 * Plain search words only. Qualifier tokens the user may have typed
 * (for example `is:private` or `language:kotlin`) are dropped so a saved
 * search can never widen the feed beyond public repositories or break
 * the generated query.
 */
fun smartFeedSearchWords(term: String): List<String> =
    term.replace('"', ' ').split(Regex("""\s+"""))
        .map { it.trim() }
        .filter { it.length >= 2 && !QUALIFIER_TOKEN.matches(it) }
        .take(4)

fun deriveSmartFeedInterests(signals: SmartFeedSignals): SmartFeedInterests {
    val topics = LinkedHashMap<String, Int>()
    val languages = LinkedHashMap<String, Int>()
    val owners = LinkedHashMap<String, Int>()
    val topicSeed = LinkedHashMap<String, String>()
    val languageSeed = LinkedHashMap<String, String>()
    val ownerSeed = LinkedHashMap<String, String>()

    for (repo in signals.savedRepositories) {
        for (topic in repo.topics) {
            val key = topic.trim().lowercase()
            if (!SAFE_TOPIC.matches(key)) continue
            topics[key] = (topics[key] ?: 0) + 1
            topicSeed.putIfAbsent(key, repo.fullName)
        }
        repo.language?.trim()?.takeIf { it.isNotBlank() }?.let { language ->
            val key = language.lowercase()
            languages[key] = (languages[key] ?: 0) + 1
            languageSeed.putIfAbsent(key, repo.fullName)
        }
        val owner = repo.owner.login.trim().lowercase()
        if (owner.isNotBlank()) {
            owners[owner] = (owners[owner] ?: 0) + 1
            ownerSeed.putIfAbsent(owner, repo.fullName)
        }
    }
    // Owners are known from saved full names even when details failed to load.
    for (fullName in signals.savedFullNames) {
        val owner = fullName.substringBefore('/', "").trim().lowercase()
        if (owner.isNotBlank() && owner !in owners) {
            owners[owner] = 1
            ownerSeed.putIfAbsent(owner, fullName)
        }
    }

    val terms = signals.searchTerms
        .map { it.trim() }
        .filter { smartFeedSearchWords(it).isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(5)

    return SmartFeedInterests(
        topics = topics, languages = languages, owners = owners,
        searchTerms = terms, topicSeed = topicSeed,
        languageSeed = languageSeed, ownerSeed = ownerSeed,
    )
}

/**
 * At most four bounded GitHub search queries: the two strongest topics,
 * the newest search term, then the strongest language (or owner). Every
 * query is pinned to public, non-archived repositories.
 */
fun smartFeedQueries(interests: SmartFeedInterests): List<SmartFeedQuery> {
    val queries = mutableListOf<SmartFeedQuery>()
    val guard = "is:public archived:false"

    interests.topics.entries.sortedByDescending { it.value }.take(2).forEach { (topic, _) ->
        val seed = interests.topicSeed[topic]
        queries += SmartFeedQuery(
            query = "topic:$topic $guard",
            reason = if (seed != null) "Because you saved $seed" else "Matches topic $topic",
        )
    }

    interests.searchTerms.firstOrNull()?.let { term ->
        val words = smartFeedSearchWords(term)
        if (words.isNotEmpty()) {
            queries += SmartFeedQuery(
                query = (words + guard).joinToString(" "),
                reason = "Matches your search \"$term\"",
            )
        }
    }

    val topLanguage = interests.languages.entries.maxByOrNull { it.value }?.key
    if (topLanguage != null && queries.size < 4) {
        val display = topLanguage.replaceFirstChar { it.uppercase() }
        queries += SmartFeedQuery(
            query = "language:${qualifierValue(topLanguage)} stars:>50 $guard",
            reason = "Written in $display, like repositories you saved",
        )
    } else if (queries.size < 4) {
        interests.owners.entries.maxByOrNull { it.value }?.key?.let { owner ->
            queries += SmartFeedQuery(
                query = "user:$owner $guard",
                reason = "More from $owner",
            )
        }
    }

    return queries.distinctBy { it.query.lowercase() }.take(4)
}

private fun qualifierValue(value: String): String {
    val safe = value.replace("\\", "").replace("\"", "")
    return if (safe.any(Char::isWhitespace)) "\"$safe\"" else safe
}

/**
 * Rank candidates locally. Already saved/tracked/hidden repositories,
 * private, archived and disabled ones are excluded; duplicates keep the
 * highest-starred copy. Reasons are honest: each one names the actual
 * signal that matched.
 */
fun rankSmartFeed(
    candidates: List<GitHubRepositoryModel>,
    interests: SmartFeedInterests,
    excludedFullNames: Set<String>,
    limit: Int = 30,
    now: Instant = Instant.now(),
): List<SmartFeedItem> {
    val excluded = excludedFullNames.map { it.lowercase() }.toSet()
    val deduped = LinkedHashMap<String, GitHubRepositoryModel>()
    for (repo in candidates) {
        if (repo.private || repo.archived || repo.disabled) continue
        val key = repo.fullName.lowercase()
        if (key in excluded || !key.contains('/')) continue
        val existing = deduped[key]
        if (existing == null || repo.stars > existing.stars) deduped[key] = repo
    }

    val searchWordSets = interests.searchTerms.map { term ->
        term to smartFeedSearchWords(term).map { it.lowercase() }
    }

    return deduped.values.map { repo ->
        var score = 0.0
        val reasons = mutableListOf<String>()

        val matchedTopics = repo.topics.map { it.lowercase() }
            .filter { it in interests.topics }
            .sortedByDescending { interests.topics[it] ?: 0 }
        matchedTopics.take(2).forEach { topic ->
            score += 30.0 * minOf(interests.topics[topic] ?: 1, 3)
            val seed = interests.topicSeed[topic]
            reasons += if (seed != null) {
                "Because you saved $seed · topic $topic"
            } else {
                "Matches topic $topic"
            }
        }

        val language = repo.language?.lowercase()
        if (language != null && language in interests.languages) {
            score += 20.0 * minOf(interests.languages[language] ?: 1, 3)
            reasons += "Written in ${repo.language}, like repositories you saved"
        }

        val owner = repo.owner.login.lowercase()
        if (owner in interests.owners) {
            score += 25.0
            reasons += "More from ${repo.owner.login}"
        }

        val searchableName = repo.name.lowercase()
        val searchableDescription = repo.description.orEmpty().lowercase()
        val searchableTopics = repo.topics.joinToString(" ") { it.lowercase() }
        for ((term, words) in searchWordSets) {
            var termScore = 0.0
            for (word in words) {
                if (word in searchableName) termScore += 15.0
                if (word in searchableTopics) termScore += 12.0
                if (word in searchableDescription) termScore += 8.0
            }
            if (termScore > 0) {
                score += termScore
                reasons += "Matches your search \"$term\""
            }
        }

        // Popularity and freshness only break ties between real matches;
        // they never create a recommendation on their own.
        score += log10(repo.stars.coerceAtLeast(0) + 1.0) * 5.0
        val updated = runCatching { Instant.parse(repo.updatedAt) }.getOrNull()
        if (updated != null) {
            val ageDays = (now.epochSecond - updated.epochSecond) / 86_400
            score += when {
                ageDays in 0..30 -> 10.0
                ageDays in 31..180 -> 5.0
                else -> 0.0
            }
        }

        SmartFeedItem(repo, score, reasons.distinct().take(2))
    }
        .filter { it.reasons.isNotEmpty() }
        .sortedWith(
            compareByDescending<SmartFeedItem> { it.score }
                .thenByDescending { it.repository.stars }
                .thenBy { it.repository.fullName.lowercase() }
        )
        .take(limit)
}
