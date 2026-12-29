package com.sayanthrock.githubrock.ui.navigation

import android.content.Context
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import com.sayanthrock.githubrock.core.diagnostics.DiagnosticCategory
import com.sayanthrock.githubrock.core.diagnostics.DiagnosticsStore

/**
 * Self-healing navigation.
 *
 * A tap can race graph setup, a stale/renamed route, or a back stack
 * restored from an older build. Failures are never silently swallowed:
 * the exception class/message and route are recorded for Diagnostics,
 * a plain launchSingleTop navigate (no popUpTo / saved-state handling)
 * is tried next, and if that also fails — or the destination does not
 * change — the host is asked to recreate the NavHost generation so the
 * next tap starts from a fresh graph at Home instead of staying dead.
 */
@Volatile private var diagnosticsContext: Context? = null
@Volatile private var navigationFailureHandler: (() -> Unit)? = null

internal fun installNavigationSelfHeal(context: Context, onRecreateNavHost: () -> Unit) {
    diagnosticsContext = context.applicationContext
    navigationFailureHandler = onRecreateNavHost
}

internal fun clearNavigationSelfHeal(onRecreateNavHost: () -> Unit) {
    if (navigationFailureHandler === onRecreateNavHost) navigationFailureHandler = null
}

private fun logNavigationFailure(route: String, stage: String, error: Throwable?) {
    runCatching {
        diagnosticsContext?.let { context ->
            DiagnosticsStore(context).record(
                DiagnosticCategory.LOG,
                "safeNavigate $stage failed route=$route " +
                    "error=${error?.javaClass?.name ?: "no-destination-change"}: ${error?.message ?: ""}"
            )
        }
    }
}

private fun NavHostController.destinationChanged(before: String?, route: String): Boolean {
    val after = currentDestination?.route ?: currentBackStackEntry?.destination?.route
    if (after == null) return false
    if (before == null || after != before) return true
    // Same destination pattern: fine when the concrete route belongs to it
    // (e.g. repo/{owner}/{repo} -> repo/a/b, launchSingleTop re-tap).
    val patternPrefix = before.substringBefore('{').trimEnd('/')
    return patternPrefix.isNotEmpty() && route.startsWith(patternPrefix)
}

private fun NavHostController.tryNavigate(route: String, builder: NavOptionsBuilder.() -> Unit): Throwable? {
    val before = currentDestination?.route ?: currentBackStackEntry?.destination?.route
    return try {
        navigate(route, builder)
        if (destinationChanged(before, route)) null
        else IllegalStateException("destination did not change from $before")
    } catch (error: Exception) {
        error
    }
}

internal fun NavHostController.safeNavigate(route: String): Boolean =
    safeNavigate(route) { launchSingleTop = true }

internal fun NavHostController.safeNavigate(
    route: String,
    builder: NavOptionsBuilder.() -> Unit,
): Boolean {
    if (route.isBlank()) return false
    val primaryError = tryNavigate(route, builder) ?: return true
    logNavigationFailure(route, "primary", primaryError)
    // First fallback: plain single-top, no popUpTo and no saved-state
    // handling, so a poisoned back stack cannot block the tap again.
    val fallbackError = tryNavigate(route) { launchSingleTop = true }
    if (fallbackError == null) return true
    logNavigationFailure(route, "plain-fallback", fallbackError)
    // Last resort: recreate the NavHost generation (fresh controller,
    // start at Home). The tap itself is reported as not handled.
    runCatching { navigationFailureHandler?.invoke() }
    return false
}

/** Back without closing the app when the back stack is already at its root. */
internal fun NavHostController.safeNavigateUp(): Boolean =
    runCatching { navigateUp() }.getOrDefault(false)
