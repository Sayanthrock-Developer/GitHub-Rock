package com.sayanthrock.githubrock.ui.navigation

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.util.Rational
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.sayanthrock.githubrock.MainActivity
import com.sayanthrock.githubrock.data.auth.findActivity

/**
 * Real multitasking chrome: recent screens (tabs) with state preserved by the
 * navigation graph's saveState/restoreState top-level switching, plus explicit
 * Picture-in-Picture and split-screen (adjacent window) actions. Downloads
 * already continue in the background via DownloadWorker (WorkManager
 * foreground service), so leaving the app does not stop them.
 */
@Composable
fun MultitaskBar(navController: NavHostController, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val current by navController.currentBackStackEntryAsState()
    // Plain remember, not rememberSaveable: this bar sits outside the NavHost
    // and is recomposed on every destination change. Saving a List<String>
    // through the saved-state registry on each top-level switch (which pops
    // with saveState = true) can close the app on every
    // bottom-bar tap in v0.3.1, the first release with this bar. Recent tabs
    // are session state; losing them on process death is harmless.
    var recents by remember { mutableStateOf<List<String>>(emptyList()) }
    // Unconditional hook, before the early return below: rememberScrollState
    // used to be created only once recents reached 2, changing hook order
    // on the navigation that made the bar appear.
    val scrollState = rememberScrollState()
    val currentConcreteRoute = current?.let { concreteRoute(it) }

    LaunchedEffect(currentConcreteRoute) {
        val concrete = currentConcreteRoute ?: return@LaunchedEffect
        val item = concrete + "|" + routeLabel(concrete)
        recents = (listOf(item) + recents.filter { it.substringBefore('|') != concrete }).take(8)
    }
    if (recents.size < 2) return

    // Wrap-content width only: a full-width overlay surface here sat over
    // the screen content and swallowed taps outside the visible chips.
    Surface(
        modifier = modifier.wrapContentWidth().widthIn(max = 560.dp).padding(horizontal = 12.dp),
        shape = MaterialTheme.shapes.extraLarge,
        tonalElevation = 3.dp,
        shadowElevation = 3.dp,
    ) {
        Row(
            Modifier.horizontalScroll(scrollState).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            recents.forEach { item ->
                val route = item.substringBefore('|')
                val label = item.substringAfter('|', route)
                key(route) {
                FilterChip(
                    selected = route == currentConcreteRoute,
                    onClick = {
                        // A stale recent (route no longer in the graph) must
                        // never close the app; tapping the current recent is
                        // a no-op instead of a second navigation.
                        if (route != currentConcreteRoute) {
                            navController.safeNavigate(route) { launchSingleTop = true }
                        }
                    },
                    label = { Text(label, maxLines = 1) },
                )
                }
            }
            AssistChip(
                onClick = {
                    runCatching {
                        val activity = context.findActivity() ?: return@runCatching
                        enterPictureInPicture(activity)
                    }
                },
                label = { Text("PiP") },
            )
            AssistChip(
                onClick = {
                    runCatching {
                        context.startActivity(
                            Intent(context, MainActivity::class.java).apply {
                                addFlags(
                                    Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_MULTIPLE_TASK or
                                        Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT,
                                )
                            },
                        )
                    }
                },
                label = { Text("Split") },
            )
        }
    }
}

private fun enterPictureInPicture(activity: Activity) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    if (!activity.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
    runCatching {
        activity.enterPictureInPictureMode(
            PictureInPictureParams.Builder()
                .setAspectRatio(Rational(9, 16))
                .build(),
        )
    }
}

internal fun concreteRoute(entry: NavBackStackEntry): String? {
    val pattern = entry.destination.route ?: return null
    var route = pattern
    val args = entry.arguments ?: return route
    Regex("\\{([^}]+)}").findAll(pattern).forEach { match ->
        val key = match.groupValues[1]
        val value = args.get(key)?.toString() ?: return null
        route = route.replace(match.value, Uri.encode(value))
    }
    return route
}

internal fun routeLabel(route: String): String {
    val parts = route.split('/').filter { it.isNotBlank() }
    return when {
        parts.isEmpty() -> "Home"
        parts[0] == "repo" && parts.size >= 3 -> Uri.decode(parts[2])
        parts[0] == "native-profile" && parts.size >= 2 -> "@" + Uri.decode(parts[1])
        parts[0] == "build-details" && parts.size >= 3 -> "Build " + Uri.decode(parts[2])
        else -> parts[0].replace('-', ' ').replaceFirstChar { it.uppercase() }
    }
}

