package com.sayanthrock.githubrock.ui.navigation

/** Shared destinations used by the new navigation chrome. */
internal val modernTopDestinations = listOf(
    TopDestinationV2.Home,
    TopDestinationV2.Repositories,
    TopDestinationV2.Builds,
    TopDestinationV2.Downloads,
    TopDestinationV2.Profile,
)

/** Every destination the user can place in the navigation bar, in menu order. */
internal val customizableTopDestinations = listOf(
    TopDestinationV2.Home,
    TopDestinationV2.Explore,
    TopDestinationV2.Repositories,
    TopDestinationV2.Builds,
    TopDestinationV2.Downloads,
    TopDestinationV2.Profile,
    TopDestinationV2.Options,
)

/** Resolves persisted route names into destinations, skipping unknown routes. */
internal fun navigationDestinationsFor(routes: List<String>): List<TopDestinationV2> {
    val byRoute = customizableTopDestinations.associateBy { it.route }
    return routes.mapNotNull { byRoute[it] }
}
