package com.sayanthrock.githubrock.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
    fun selectedRouteFallsBackWhenMappedTabIsNotInBar() {
        val bar = listOf(TopDestinationV2.Home, TopDestinationV2.Downloads)
        assertEquals(TopDestinationV2.Home.route, selectedNavigationRoute("build-details/{owner}/{repo}/{runId}", bar))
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
        assertNull(navigationBadgeRoute(listOf(TopDestinationV2.Home, TopDestinationV2.Downloads)))
    }
}
