package com.sayanthrock.githubrock.ui.screens

import java.time.LocalDate

/** Trending window shown in Explore, mirroring GitHub's Today / week / month. */
enum class TrendingPeriod(val label: String, val days: Long, val starsLabel: String) {
    Today("Today", 1, "today"),
    ThisWeek("This week", 7, "this week"),
    ThisMonth("This month", 30, "this month"),
}

/**
 * Activity categories from the Filter Activity sheet. Each maps to real
 * GitHub received-events types; there is no public "announcement" or
 * "recommendation" event type, so those use the closest real events
 * (repository made public / member added, and forks/stars by people you
 * follow) instead of inventing activity.
 */
enum class ActivityFilter(val label: String, val eventTypes: Set<String>) {
    Announcements("Announcements", setOf("PublicEvent", "MemberEvent", "SponsorshipEvent")),
    Releases("Releases", setOf("ReleaseEvent")),
    Stars("Stars", setOf("WatchEvent")),
    Repositories("Repositories", setOf("CreateEvent", "ForkEvent", "PublicEvent")),
    Follows("Follows", setOf("FollowEvent")),
    Recommendations("Recommendations", setOf("ForkEvent", "WatchEvent")),
}

fun activityMatches(eventType: String, selected: Set<ActivityFilter>): Boolean =
    selected.any { eventType in it.eventTypes }

/** A programming language with its GitHub linguist colour. */
data class ExploreLanguage(val name: String, val colorHex: Long)

val ExploreLanguages: List<ExploreLanguage> = listOf(
    ExploreLanguage("C++", 0xFFF34B7D),
    ExploreLanguage("HTML", 0xFFE34C26),
    ExploreLanguage("Java", 0xFFB07219),
    ExploreLanguage("JavaScript", 0xFFF1E05A),
    ExploreLanguage("Kotlin", 0xFFA97BFF),
    ExploreLanguage("Python", 0xFF3572A5),
    ExploreLanguage("TypeScript", 0xFF3178C6),
    ExploreLanguage("1C Enterprise", 0xFF814CCC),
    ExploreLanguage("C", 0xFF555555),
    ExploreLanguage("C#", 0xFF178600),
    ExploreLanguage("CSS", 0xFF663399),
    ExploreLanguage("Dart", 0xFF00B4AB),
    ExploreLanguage("Go", 0xFF00ADD8),
    ExploreLanguage("PHP", 0xFF4F5D95),
    ExploreLanguage("Ruby", 0xFF701516),
    ExploreLanguage("Rust", 0xFFDEA584),
    ExploreLanguage("Shell", 0xFF89E051),
    ExploreLanguage("Swift", 0xFFF05138),
    ExploreLanguage("Vue", 0xFF41B883),
    ExploreLanguage("Jupyter Notebook", 0xFFDA5B0B),
)

fun exploreLanguageColor(name: String?): Long? =
    ExploreLanguages.firstOrNull { it.name.equals(name, ignoreCase = true) }?.colorHex

/**
 * Best-effort spoken-language check. GitHub search has no spoken-language
 * qualifier (only the website trending page does), so "English" keeps
 * repositories whose name/description are written mostly in Latin letters.
 * The UI labels this honestly as a best-effort filter.
 */
fun isLikelyEnglish(name: String, description: String?): Boolean {
    val text = "$name ${description.orEmpty()}"
    val letters = text.filter { it.isLetter() }
    if (letters.isEmpty()) return true
    val latin = letters.count { it in 'a'..'z' || it in 'A'..'Z' }
    return latin.toDouble() / letters.length >= 0.8
}

/** Number of Explore filters currently narrowing the list, for the badge. */
fun exploreActiveFilterCount(
    period: TrendingPeriod,
    language: String?,
    englishOnly: Boolean,
    hideArchived: Boolean,
    hideForks: Boolean,
    categorySelected: Boolean,
): Int = listOf(
    period != TrendingPeriod.Today,
    !language.isNullOrBlank(),
    englishOnly,
    hideArchived,
    hideForks,
    categorySelected,
).count { it }

/**
 * Real GitHub search query for an Explore mode. Trending uses pushed-in-window
 * plus a star floor (the search API has no true trending endpoint, so period
 * star counts are never fabricated; cards show total stars instead).
 */
fun exploreQuery(
    mode: ExploreViewModel.ExploreMode,
    userQuery: String,
    period: TrendingPeriod,
    today: LocalDate = LocalDate.now(),
): String {
    if (userQuery.isNotBlank()) return userQuery
    return when (mode) {
        ExploreViewModel.ExploreMode.Trending ->
            "stars:>1000 pushed:>${today.minusDays(period.days)}"
        ExploreViewModel.ExploreMode.Popular -> "stars:>500"
        ExploreViewModel.ExploreMode.New -> "created:>${today.minusDays(30)}"
    }
}
