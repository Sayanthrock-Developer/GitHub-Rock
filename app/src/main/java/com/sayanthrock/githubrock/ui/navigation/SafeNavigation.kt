package com.sayanthrock.githubrock.ui.navigation

import android.content.Context
import androidx.navigation.NavHostController
import androidx.navigation.NavOptionsBuilder
import com.sayanthrock.githubrock.core.diagnostics.DiagnosticCategory
import com.sayanthrock.githubrock.core.diagnostics.DiagnosticsStore

/**
 * Guarded navigation, kept deliberately simple after the v0.3.6 crash
 * revert: try the requested navigate once; if it throws, record the exact
 * failure for Diagnostics and try one plain launchSingleTop navigate.
 * Nothing here recreates the NavHost, and a navigate that does not throw
 * is success even if the destination pattern is unchanged (re-tap, or a
 * transition still in flight) — treating that as failure and rebuilding
 * the whole graph made taps look like the app closing.
 */
@Volatile private var diagnosticsContext: Context? = null

internal fun installNavigationDiagnostics(context: Context) {
    diagnosticsContext = context.applicationContext
}

private fun logNavigationFailure(route: String, stage: String, error: Throwable?) {
    runCatching {
        diagnosticsContext?.let { context ->
            DiagnosticsStore(context).record(
                DiagnosticCategory.LOG,
                "safeNavigate $stage failed route=$route " +
                    "error=${error?.javaClass?.name ?: "unknown"}: ${error?.message ?: ""}"
            )
        }
    }
}

internal fun NavHostController.safeNavigate(route: String): Boolean =
    safeNavigate(route) { launchSingleTop = true }

internal fun NavHostController.safeNavigate(
    route: String,
    builder: NavOptionsBuilder.() -> Unit,
): Boolean {
    if (route.isBlank()) return false
    try {
        navigate(route, builder)
        return true
    } catch (error: Exception) {
        logNavigationFailure(route, "primary", error)
    }
    return try {
        navigate(route) { launchSingleTop = true }
        true
    } catch (error: Exception) {
        logNavigationFailure(route, "plain-fallback", error)
        false
    }
}

/** Back without closing the app when the back stack is already at its root. */
internal fun NavHostController.safeNavigateUp(): Boolean =
    runCatching { navigateUp() }.getOrDefault(false)
