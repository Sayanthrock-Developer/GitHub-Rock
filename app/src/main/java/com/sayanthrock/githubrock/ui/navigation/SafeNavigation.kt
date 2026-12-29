package com.sayanthrock.githubrock.ui.navigation

import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder

/**
 * Navigate without ever closing the app.
 *
 * A tap can race graph setup, a stale/renamed route from a recent list, a
 * double-tap during a transition, or a back stack restored from an older
 * build. [NavHostController.navigate] throws IllegalArgumentException /
 * IllegalStateException for those, and an unguarded call in a click handler
 * kills the process. Staying on the current screen is always better.
 * Returns true when navigation was accepted.
 */
internal fun NavHostController.safeNavigate(route: String): Boolean {
    if (route.isBlank()) return false
    return runCatching { navigate(route) }.isSuccess
}

internal fun NavHostController.safeNavigate(
    route: String,
    builder: NavOptionsBuilder.() -> Unit,
): Boolean {
    if (route.isBlank()) return false
    return runCatching { navigate(route, builder) }.isSuccess
}

/** Back without closing the app when the back stack is already at its root. */
internal fun NavHostController.safeNavigateUp(): Boolean =
    runCatching { navigateUp() }.getOrDefault(false)
