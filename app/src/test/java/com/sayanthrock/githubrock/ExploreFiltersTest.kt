package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.ActivityFilter
import com.sayanthrock.githubrock.ui.screens.ExploreLanguages
import com.sayanthrock.githubrock.ui.screens.ExploreViewModel
import com.sayanthrock.githubrock.ui.screens.TrendingPeriod
import com.sayanthrock.githubrock.ui.screens.activityMatches
import com.sayanthrock.githubrock.ui.screens.exploreActiveFilterCount
import com.sayanthrock.githubrock.ui.screens.exploreLanguageColor
import com.sayanthrock.githubrock.ui.screens.exploreQuery
import com.sayanthrock.githubrock.ui.screens.isLikelyEnglish
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExploreFiltersTest {
    private val today = LocalDate.of(2026, 12, 15)

    @Test fun trendingPeriodsUseRealPushedWindows() {
        assertEquals(
            "stars:>1000 pushed:>2026-12-14",
            exploreQuery(ExploreViewModel.ExploreMode.Trending, "", TrendingPeriod.Today, today),
        )
        assertEquals(
            "stars:>1000 pushed:>2026-12-08",
            exploreQuery(ExploreViewModel.ExploreMode.Trending, "", TrendingPeriod.ThisWeek, today),
        )
        assertEquals(
            "stars:>1000 pushed:>2026-11-15",
            exploreQuery(ExploreViewModel.ExploreMode.Trending, "", TrendingPeriod.ThisMonth, today),
        )
    }

    @Test fun userQueryWinsOverModeQuery() {
        assertEquals(
            "kotlin android",
            exploreQuery(ExploreViewModel.ExploreMode.Trending, "kotlin android", TrendingPeriod.ThisMonth, today),
        )
    }

    @Test fun activityFiltersMapToRealEventTypes() {
        assertTrue(activityMatches("ReleaseEvent", setOf(ActivityFilter.Releases)))
        assertTrue(activityMatches("WatchEvent", setOf(ActivityFilter.Stars)))
        assertTrue(activityMatches("FollowEvent", setOf(ActivityFilter.Follows)))
        assertFalse(activityMatches("ReleaseEvent", setOf(ActivityFilter.Stars)))
        assertFalse(activityMatches("PushEvent", ActivityFilter.entries.toSet()))
    }

    @Test fun languagesHaveColoursAndScreenshotOrderFirst() {
        assertEquals(
            listOf("C++", "HTML", "Java", "JavaScript", "Kotlin", "Python", "TypeScript"),
            ExploreLanguages.take(7).map { it.name },
        )
        assertNotNull(exploreLanguageColor("kotlin"))
    }

    @Test fun englishFilterIsBestEffortLatinScript() {
        assertTrue(isLikelyEnglish("svelte", "web development for the rest of us"))
        assertFalse(isLikelyEnglish("app", "这是中文描述文字内容"))
    }

    @Test fun activeFilterCountCountsOnlyNarrowingFilters() {
        assertEquals(0, exploreActiveFilterCount(TrendingPeriod.Today, null, false, false, false, false))
        assertEquals(3, exploreActiveFilterCount(TrendingPeriod.ThisMonth, "Kotlin", true, false, false, false))
    }
}
