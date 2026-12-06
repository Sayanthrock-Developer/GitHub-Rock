package com.sayanthrock.githubrock.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RockNavigationChromeTest {
    @Test
    fun appCustomizationSelectsSettings() {
        assertEquals(
            TopDestinationV2.Options.route,
            selectedNavigationRoute("app-customization", listOf(TopDestinationV2.Home, TopDestinationV2.Options))
        )
    }

    @Test
    fun nestedRouteDoesNotSelectHiddenParentDestination() {
        assertNull(
            selectedNavigationRoute("app-information", listOf(TopDestinationV2.Home, TopDestinationV2.Options))
        )
    }

    @Test
    fun profileRouteSelectsProfileWhenVisible() {
        assertEquals(
            TopDestinationV2.Profile.route,
            selectedNavigationRoute("app-information", listOf(TopDestinationV2.Home, TopDestinationV2.Profile))
        )
    }
}
