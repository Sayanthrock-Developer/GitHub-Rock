package com.sayanthrock.githubrock.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import com.sayanthrock.githubrock.core.navigation.NativeProfileDestination
import com.sayanthrock.githubrock.core.navigation.NativeProfileSection
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import org.junit.Test

/** Guards bottom-bar highlighting and customised destination resolution. */
class NavigationRoutingTest {

    @Test
    fun buildDetailsHighlightBuildsTab() {
        assertEquals(
            TopDestinationV2.Builds.route,
            topLevelNavigationRoute("build-details/{owner}/{repo}/{runId}")
        )
        assertEquals(
            TopDestinationV2.Builds.route,
            topLevelNavigationRoute("build-details/{owner}/{repo}/{runId}/job/{jobId}")
        )
    }

    @Test
    fun detailRoutesHighlightTheirTab() {
        assertEquals(TopDestinationV2.Repositories.route, topLevelNavigationRoute("repo/{owner}/{repo}"))
        assertEquals(TopDestinationV2.Profile.route, topLevelNavigationRoute("native-profile/{login}/{section}"))
        assertEquals(TopDestinationV2.Profile.route, topLevelNavigationRoute("notifications"))
        assertEquals(TopDestinationV2.Profile.route, topLevelNavigationRoute("more-options"))
        assertEquals(TopDestinationV2.Profile.route, topLevelNavigationRoute("advanced-installer"))
        assertEquals(TopDestinationV2.Profile.route, topLevelNavigationRoute("diagnostics"))
        assertEquals(TopDestinationV2.Profile.route, topLevelNavigationRoute("translator-settings"))
        assertEquals(TopDestinationV2.Profile.route, topLevelNavigationRoute("app-customization/navigation"))
        assertEquals(TopDestinationV2.Downloads.route, topLevelNavigationRoute("auto-match"))
        assertEquals(TopDestinationV2.Home.route, topLevelNavigationRoute("activity"))
    }

    @Test
    fun settingsSubRoutesPreferOptionsTabWhenCustomized() {
        val barWithSettings = listOf(TopDestinationV2.Home, TopDestinationV2.Profile, TopDestinationV2.Options)
        val defaultBar = listOf(TopDestinationV2.Home, TopDestinationV2.Profile)
        assertEquals(TopDestinationV2.Options.route, selectedNavigationRoute("app-customization/navigation", barWithSettings))
        assertEquals(TopDestinationV2.Options.route, selectedNavigationRoute("translator-settings", barWithSettings))
        assertEquals(TopDestinationV2.Profile.route, selectedNavigationRoute("app-customization/navigation", defaultBar))
    }

    @Test
    fun selectedRouteIsNullWhenMappedTabIsNotInBar() {
        val bar = listOf(TopDestinationV2.Home, TopDestinationV2.Downloads)
        // Highlight nothing rather than a tab the user is not in.
        assertNull(selectedNavigationRoute("build-details/{owner}/{repo}/{runId}", bar))
        assertNull(selectedNavigationRoute("unknown-route", bar))
        assertNull(selectedNavigationRoute(null, bar))
        assertEquals(TopDestinationV2.Downloads.route, selectedNavigationRoute("downloads", bar))
    }

    @Test
    fun destinationsForNeverReturnsEmptyOrDuplicatedBar() {
        assertEquals(modernTopDestinations, navigationDestinationsFor(emptyList()))
        assertEquals(modernTopDestinations, navigationDestinationsFor(listOf("stale-route")))
        assertEquals(
            listOf(TopDestinationV2.Home, TopDestinationV2.Profile),
            navigationDestinationsFor(listOf("home", "home", "profile"))
        )
    }

    @Test
    fun settingsAndExploreAreDirectTabsInDefaultBar() {
        // Home -> Settings is one tap: Settings sits in the default bar.
        assertEquals(TopDestinationV2.Options, modernTopDestinations.last())
        assertEquals(TopDestinationV2.Options.route, topLevelNavigationRoute("settings"))
        assertEquals(TopDestinationV2.Explore.route, topLevelNavigationRoute("explore"))
        assertEquals(
            TopDestinationV2.Options.route,
            selectedNavigationRoute("settings", modernTopDestinations)
        )
    }

    @Test
    fun sideSwipeMovesBetweenMainTabsAndStopsAtEnds() {
        val bar = modernTopDestinations
        // Swipe left: next tab. Swipe right: previous tab.
        assertEquals(TopDestinationV2.Repositories, swipeDestination("home", bar, -1))
        assertEquals(TopDestinationV2.Downloads, swipeDestination("profile", bar, 1))
        assertEquals(TopDestinationV2.Options, swipeDestination("profile", bar, -1))
        // Ends and unknown/detail-without-tab routes do not move.
        assertNull(swipeDestination("home", bar, 1))
        assertNull(swipeDestination("settings", bar, -1))
        assertNull(swipeDestination("unknown-route", bar, -1))
        assertNull(swipeDestination(null, bar, -1))
        // A detail screen swipes from its own tab.
        assertEquals(TopDestinationV2.Builds, swipeDestination("repo/{owner}/{repo}", bar, -1))
    }

    @Test
    fun signatureTreatmentsAreDistinctForMainTabs() {
        val treatments = listOf(
            TopDestinationV2.Home,
            TopDestinationV2.Repositories,
            TopDestinationV2.Builds,
            TopDestinationV2.Downloads,
            TopDestinationV2.Profile
        ).map(::signatureTabTreatment)
        assertEquals(treatments.size, treatments.distinct().size)
    }

    @Test
    fun badgeFallsBackWhenProfileIsNotInBar() {
        assertEquals(
            TopDestinationV2.Profile.route,
            navigationBadgeRoute(listOf(TopDestinationV2.Home, TopDestinationV2.Profile))
        )
        assertEquals(
            TopDestinationV2.Options.route,
            navigationBadgeRoute(listOf(TopDestinationV2.Home, TopDestinationV2.Options))
        )
        // Badge still lands on a visible tab instead of vanishing.
        assertEquals(
            TopDestinationV2.Home.route,
            navigationBadgeRoute(listOf(TopDestinationV2.Home, TopDestinationV2.Downloads))
        )
    }

    @Test
    fun navigationFootprintCoversSearchBarAndContainerPadding() {
        // Search 52 + gap 6 + outer vertical padding 12 + bar vertical inset 8 + capsule.
        assertEquals(140f, navigationBarFootprint(NavigationBarStyle.GlassDock).value, 0.01f)
        assertEquals(132f, navigationBarFootprint(NavigationBarStyle.Compact).value, 0.01f)
        assertEquals(136f, navigationBarFootprint(NavigationBarStyle.DotIndicator).value, 0.01f)
        // Large font grows labelled bars; footprint must grow with it.
        assertEquals(152.8f, navigationBarFootprint(NavigationBarStyle.GlassDock, fontScale = 2f).value, 0.01f)
        assertEquals(132f, navigationBarFootprint(NavigationBarStyle.IconOnly, fontScale = 2f).value, 0.01f)
        assertEquals(62f, navigationBarCapsuleHeight(NavigationBarStyle.GlassDock).value, 0.01f)
        assertEquals(54f, navigationBarCapsuleHeight(NavigationBarStyle.Compact).value, 0.01f)
    }

    @Test
    fun navLabelAutoFitShrinksLongLabelsAndRespectsFontScale() {
        // Fits already: unchanged.
        assertEquals(10.5f, fitNavLabelFontSp(10.5f, measuredWidthPx = 40f, availableWidthPx = 48f), 0.01f)
        // Overflows at normal font scale: shrinks to fit with a 4% safety buffer.
        assertEquals(8.64f, fitNavLabelFontSp(10.5f, measuredWidthPx = 56f, availableWidthPx = 48f, fontScale = 1f), 0.02f)
        // Large font scale lowers the sp floor proportionally so physical glyphs stay >= 7.5dp.
        val scaled = fitNavLabelFontSp(10.5f, measuredWidthPx = 70f, availableWidthPx = 48f, fontScale = 1.25f)
        assertEquals(6.91f, scaled, 0.02f)
        // Extreme overflow stops at the readable ~7.5dp floor.
        assertEquals(6.0f, fitNavLabelFontSp(10.5f, measuredWidthPx = 200f, availableWidthPx = 48f, fontScale = 1.25f), 0.01f)
        assertEquals(7.5f, fitNavLabelFontSp(10.5f, measuredWidthPx = 200f, availableWidthPx = 48f, fontScale = 1f), 0.01f)
    }

    @Test
    fun followerProfileRouteIsExactUserProfile() {
        assertEquals(
            "native-profile/octocat/repositories",
            NativeProfileDestination("octocat", NativeProfileSection.Repositories).route
        )
        assertEquals(
            "native-profile/octocat/followers",
            NativeProfileDestination("octocat", NativeProfileSection.Followers).route
        )
    }

    @Test
    fun badgeCountsMoveToVisibleTabsWhenTheirTabIsHidden() {
        val bar = listOf(TopDestinationV2.Home, TopDestinationV2.Builds)
        val counts = navigationBadgeCounts(bar, profileBadgeCount = 3, downloadsBadgeCount = 2)
        assertEquals(5, counts[TopDestinationV2.Home.route])
        val full = navigationBadgeCounts(
            listOf(TopDestinationV2.Home, TopDestinationV2.Downloads, TopDestinationV2.Profile),
            profileBadgeCount = 3, downloadsBadgeCount = 2
        )
        assertEquals(3, full[TopDestinationV2.Profile.route])
        assertEquals(2, full[TopDestinationV2.Downloads.route])
    }
}
