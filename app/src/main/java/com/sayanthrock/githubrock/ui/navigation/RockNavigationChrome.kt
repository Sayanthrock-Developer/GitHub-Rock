package com.sayanthrock.githubrock.ui.navigation

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.repeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.sayanthrock.githubrock.data.settings.AnimationStyle
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.components.liquidGlassSpecular
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlass
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlassTabBar
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import com.sayanthrock.githubrock.ui.motion.FluidDesignMath
import com.sayanthrock.githubrock.ui.motion.LocalTiltSpecular
import com.sayanthrock.githubrock.ui.motion.RockOriginMenu
import com.sayanthrock.githubrock.ui.motion.RockOriginMenuItem
import com.sayanthrock.githubrock.ui.motion.tiltGlassHighlight
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.launch

/** Bottom space scrollable content must reserve so its last item can scroll
 * clear of the floating bar, while the content itself fills the whole screen
 * and scrolls underneath the transparent bar (no background band). */
val LocalNavigationBottomInset = staticCompositionLocalOf { 0.dp }

private val NavChromeVerticalPadding = 6.dp
private val NavChromeHorizontalPadding = 4.dp
private val NavBarVerticalInset = 4.dp
private val NavSearchRowHeight = 52.dp
private val NavChromeItemGap = 6.dp

/** Exact bar capsule height shared by [PremiumBottomBar] and [navigationBarFootprint]. */
internal fun navigationBarCapsuleHeight(style: NavigationBarStyle, fontScale: Float = 1f): Dp {
    val safeFontScale = if (fontScale.isFinite()) fontScale else 1f
    val base = when (style) {
        NavigationBarStyle.Compact, NavigationBarStyle.IconOnly -> 54.dp
        NavigationBarStyle.DotIndicator -> 58.dp
        else -> 62.dp
    }
    // Labelled styles grow slightly with font scale so icons and labels keep breathing room.
    val fontExtra = if (style == NavigationBarStyle.IconOnly) 0.dp
    else ((safeFontScale - 1f).coerceIn(0f, 0.8f) * 16f).dp
    return base + fontExtra
}

/** Shrinks a navigation label only when its measured width exceeds the tab's
 * available space, accounting for the active system/app font scale. */
internal fun fitNavLabelFontSp(
    baseSp: Float,
    measuredWidthPx: Float,
    availableWidthPx: Float,
    fontScale: Float = 1f
): Float {
    if (!baseSp.isFinite() || baseSp <= 0f) return 10f
    if (!availableWidthPx.isFinite() || availableWidthPx <= 0f ||
        !measuredWidthPx.isFinite() || measuredWidthPx <= 0f ||
        measuredWidthPx <= availableWidthPx
    ) {
        return baseSp
    }
    val safeFontScale = if (fontScale.isFinite() && fontScale > 0f) fontScale else 1f
    // Keep glyphs at least ~7.5dp tall so labels remain legible even at very large font scales.
    val minSp = (7.5f / safeFontScale).coerceAtMost(baseSp)
    val ratio = (availableWidthPx / measuredWidthPx) * 0.96f
    return (baseSp * ratio).coerceIn(minSp, baseSp)
}

/** Footprint of the floating bottom container: search pill row (52.dp)
 * + gap (6.dp) + outer vertical padding (12.dp) + bar vertical inset (8.dp)
 * + bar capsule height. Content reserves this exact height so the last item
 * stays fully visible above the bar without extra dead space. */
internal fun navigationBarFootprint(style: NavigationBarStyle, fontScale: Float = 1f): Dp =
    navigationBarCapsuleHeight(style, fontScale) +
        NavSearchRowHeight +
        NavChromeItemGap +
        NavChromeVerticalPadding * 2 +
        NavBarVerticalInset * 2

internal val rockNavigationDestinations = listOf(
    TopDestinationV2.Home,
    TopDestinationV2.Repositories,
    TopDestinationV2.Builds,
    TopDestinationV2.Downloads,
    TopDestinationV2.Profile,
    TopDestinationV2.Options
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RockNavigationChrome(
    navController: NavHostController,
    destinations: List<TopDestinationV2> = rockNavigationDestinations,
    style: NavigationBarStyle = NavigationBarStyle.GlassDock,
    animationStyle: AnimationStyle = AnimationStyle.Spring,
    reduceMotion: Boolean = false,
    animationSpeed: Float = 1f,
    lowPerformance: Boolean = false,
    modifier: Modifier = Modifier,
    profileBadgeCount: Int = 0,
    downloadsBadgeCount: Int = 0,
    activeDownloadCount: Int = 0,
    compactOnScroll: Boolean = false
) {
    val entry by navController.currentBackStackEntryAsState()
    val context = LocalContext.current
    val visibleDestinations = remember(destinations) { destinations.distinctBy { it.route } }
    // Hooks before every early return below (empty bar / TV rail), so hook
    // order never changes when the bar appears or the form factor flips.
    val density = LocalDensity.current
    val keyboardVisible = WindowInsets.ime.getBottom(density) > 0
    var searchMorphed by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPlatform by rememberSaveable { mutableStateOf("All") }
    var showPlatformMenu by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val haptic = LocalHapticFeedback.current
    if (visibleDestinations.isEmpty()) return
    // Null when the current screen belongs to no visible tab: highlight
    // nothing rather than lying about the selected tab.
    val selectedRoute = selectedNavigationRoute(entry?.destination?.route, visibleDestinations)
    val activeDestination = visibleDestinations.firstOrNull { it.route == selectedRoute }
        ?: visibleDestinations.first()
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    if (isTv) {
        TvNavigationRail(
            selectedRoute = selectedRoute,
            destinations = visibleDestinations,
            onDestinationSelected = { navigateToTopLevel(navController, it, context) },
            modifier = modifier.fillMaxSize().zIndex(10f),
            profileBadgeCount = profileBadgeCount,
            downloadsBadgeCount = downloadsBadgeCount
        )
        return
    }
    BackHandler(enabled = searchMorphed) {
        searchMorphed = false
        showPlatformMenu = false
    }
    LaunchedEffect(searchMorphed) {
        if (searchMorphed) {
            kotlinx.coroutines.delay(140)
            runCatching { searchFocusRequester.requestFocus() }
        }
    }
    fun openSearchFor(query: String, platform: String) {
        val platformFilter = when (platform) {
            "Android" -> "topic:android"
            "macOS" -> "topic:macos"
            "Windows" -> "topic:windows"
            "Linux" -> "topic:linux"
            else -> ""
        }
        val combined = listOf(query.trim(), platformFilter).filter { it.isNotBlank() }.joinToString(" ")
        val route = if (combined.isBlank()) "search" else "search?query=" + android.net.Uri.encode(combined)
        searchMorphed = false
        showPlatformMenu = false
        runCatching { navController.navigate(route) { launchSingleTop = true } }
    }

    val barHeight = navigationBarCapsuleHeight(style, density.fontScale)
    // Only the bar itself overlays the content. A fillMaxSize box here sat
    // over every screen and swallowed side-sliding / scrolling touches
    // outside the bar, so main options and horizontal lists felt dead.
    Box(modifier.fillMaxWidth().zIndex(10f), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = !keyboardVisible || searchMorphed,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut() + slideOutVertically { it / 2 }
        ) {
            val dockContainerModifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .then(
                    if (searchMorphed) Modifier.padding(bottom = with(density) { WindowInsets.ime.getBottom(density).toDp().coerceAtLeast(0.dp) })
                    else Modifier
                )
                .navigationBarsPadding()
                .padding(horizontal = NavChromeHorizontalPadding + 4.dp, vertical = NavChromeVerticalPadding + 2.dp)

            androidx.compose.animation.AnimatedContent(
                targetState = searchMorphed,
                modifier = dockContainerModifier,
                transitionSpec = {
                    val enter = if (reduceMotion) fadeIn(tween(0))
                    else fadeIn(tween(150)) + androidx.compose.animation.scaleIn(
                        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
                        initialScale = 0.90f
                    )
                    val exit = if (reduceMotion) fadeOut(tween(0))
                    else fadeOut(tween(110)) + androidx.compose.animation.scaleOut(
                        animationSpec = tween(110),
                        targetScale = 0.90f
                    )
                    androidx.compose.animation.ContentTransform(
                        targetContentEnter = enter,
                        initialContentExit = exit,
                        sizeTransform = androidx.compose.animation.SizeTransform(clip = false) { _, _ ->
                            if (reduceMotion) tween(0) else spring(dampingRatio = 0.78f, stiffness = 380f)
                        }
                    )
                },
                label = "nav-search-morph"
            ) { expanded ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!expanded) {
                    // Full glass lens tab bar.
                    PremiumBottomBar(
                        selectedRoute = selectedRoute,
                        destinations = visibleDestinations,
                        style = style,
                        animationStyle = animationStyle,
                        reduceMotion = reduceMotion,
                        animationSpeed = animationSpeed,
                        lowPerformance = lowPerformance,
                        profileBadgeCount = profileBadgeCount,
                        downloadsBadgeCount = downloadsBadgeCount,
                        activeDownloadCount = activeDownloadCount,
                        onDestinationSelected = { navigateToTopLevel(navController, it, context) },
                        modifier = Modifier
                            .weight(1f)
                            .zIndex(10f)
                    )
                    // Circular glass Search morph button (shrinks tabs to one on tap).
                    if (!compactOnScroll) {
                        val refractSearchPill = LocalLiquidGlassTabBar.current && !reduceMotion && !lowPerformance
                        val searchA11y = tr("Search repositories")
                        Surface(
                            onClick = {
                                runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                searchMorphed = true
                            },
                            modifier = Modifier
                                .size(barHeight)
                                .zIndex(11f)
                                .clip(CircleShape)
                                .then(
                                    if (refractSearchPill) {
                                        Modifier.glassEffect(Glass.TabBar, CircleShape)
                                    } else {
                                        Modifier.liquidGlassSpecular(CircleShape)
                                            .tiltGlassHighlight(strength = 1.1f)
                                    }
                                )
                                .semantics { contentDescription = searchA11y },
                            shape = CircleShape,
                            color = if (refractSearchPill) Color.Transparent
                                else rockSurfaceColor(RockSurfaceRole.Navigation).copy(alpha = 0.82f),
                            contentColor = MaterialTheme.colorScheme.primary,
                            border = if (refractSearchPill) null else rockSurfaceBorder(RockSurfaceRole.Navigation),
                            shadowElevation = if (refractSearchPill) 0.dp else 6.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    com.sayanthrock.githubrock.ui.icons.RockIcon.Search.vector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                } else {
                    // Tabs shrunk to ONE single pill showing the active tab icon.
                    val collapseA11y = tr("Expand navigation tabs")
                    Surface(
                        onClick = {
                            runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            searchMorphed = false
                            showPlatformMenu = false
                        },
                        modifier = Modifier
                            .size(barHeight)
                            .zIndex(11f)
                            .clip(CircleShape)
                            .liquidGlassSpecular(CircleShape, selected = true)
                            .tiltGlassHighlight(strength = 1.15f)
                            .semantics { contentDescription = collapseA11y },
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.90f),
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        border = BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.48f)),
                        shadowElevation = 8.dp
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = activeDestination.selectedIcon,
                                contentDescription = activeDestination.accessibilityLabel,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    // Search button morphed into the full inline glass search bar.
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .height(barHeight)
                            .zIndex(11f)
                            .clip(CircleShape)
                            .liquidGlassSpecular(CircleShape, selected = true)
                            .tiltGlassHighlight(strength = 0.95f),
                        shape = CircleShape,
                        color = rockSurfaceColor(RockSurfaceRole.Navigation).copy(alpha = 0.92f),
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(1.4.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                        shadowElevation = 10.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 14.dp, end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                com.sayanthrock.githubrock.ui.icons.RockIcon.Search.vector(),
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        tr("Search repo, developer..."),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                    keyboardActions = KeyboardActions(
                                        onSearch = { openSearchFor(searchQuery, selectedPlatform) }
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .focusRequester(searchFocusRequester)
                                )
                            }
                            // Platform picker chip whose menu grows out of the tapped pill.
                            Box {
                                Surface(
                                    onClick = { showPlatformMenu = !showPlatformMenu },
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            selectedPlatform,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        Icon(
                                            com.sayanthrock.githubrock.ui.icons.RockIcon.ArrowDropDown.vector(),
                                            contentDescription = tr("Choose platform"),
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                RockOriginMenu(
                                    expanded = showPlatformMenu,
                                    onDismissRequest = { showPlatformMenu = false },
                                    origin = TransformOrigin(0.85f, 1f)
                                ) {
                                    for (option in listOf("All", "Android", "macOS", "Windows", "Linux")) {
                                        RockOriginMenuItem(
                                            text = if (option == "All") tr("All platforms") else option,
                                            selected = selectedPlatform == option,
                                            onClick = {
                                                selectedPlatform = option
                                                showPlatformMenu = false
                                            }
                                        )
                                    }
                                }
                            }
                            Surface(
                                onClick = {
                                    if (searchQuery.isNotBlank()) {
                                        openSearchFor(searchQuery, selectedPlatform)
                                    } else {
                                        searchMorphed = false
                                    }
                                },
                                shape = CircleShape,
                                color = if (searchQuery.isNotBlank()) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = if (searchQuery.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (searchQuery.isNotBlank()) {
                                            com.sayanthrock.githubrock.ui.icons.RockIcon.ChevronRight.vector()
                                        } else {
                                            com.sayanthrock.githubrock.ui.icons.RockIcon.Close.vector()
                                        },
                                        contentDescription = if (searchQuery.isNotBlank()) tr("Search") else tr("Close search"),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

internal fun navigateToTopLevel(navController: NavHostController, destination: TopDestinationV2, context: android.content.Context? = null) {
    val currentRoute = navController.currentDestination?.route
        ?: navController.currentBackStackEntry?.destination?.route
    if (currentRoute == destination.route) return
    if (topLevelNavigationRoute(currentRoute) == destination.route) {
        if (runCatching { navController.popBackStack(destination.route, inclusive = false) }.getOrDefault(false)) {
            return
        }
    }
    // Primary: state-preserving top-level switch. If that throws on a real
    // phone (poisoned saved back-stack state from a crashed build, graph
    // not ready), do NOT silently swallow it: that made every bottom-bar
    // tap look dead in v0.3.2. Record the failure for Diagnostics and fall
    // back to a plain single-top navigate, which does not touch saved
    // state. The fallback is itself guarded, so it cannot close the app.
    // Plain top-level switch WITHOUT saveState/restoreState: saved-state
    // save/restore happens during composition after navigate() returns,
    // outside any runCatching, and is the leading suspect for the
    // v0.3.3 crash-on-tap after in-place upgrades. Popping to the start
    // destination without saving keeps Back behaviour sane.
    // safeNavigate logs the failure to Diagnostics, retries plain
    // launchSingleTop without popUpTo, and recreates the NavHost
    // generation if even that cannot move — never a silently dead tap.
    navController.safeNavigate(destination.route) {
        popUpTo(navController.graph.findStartDestination().id)
        launchSingleTop = true
    }
}

/**
 * Destination reached by a side swipe from [currentRoute] within the visible
 * bar order, or null at either end / when the current screen is not a tab.
 * Swipe left (negative [direction]) goes to the next tab, swipe right to the
 * previous one. Detail screens map to their tab first, so swiping from a
 * repository still moves between main tabs.
 */
internal fun swipeDestination(
    currentRoute: String?,
    destinations: List<TopDestinationV2>,
    direction: Int
): TopDestinationV2? {
    if (destinations.size < 2 || direction == 0) return null
    val tabRoute = topLevelNavigationRoute(currentRoute) ?: return null
    val index = destinations.indexOfFirst { it.route == tabRoute }
    if (index < 0) return null
    val target = if (direction < 0) index + 1 else index - 1
    return destinations.getOrNull(target)
}

internal fun topLevelNavigationRoute(route: String?): String? {
    if (route == null) return null
    return when {
        route == TopDestinationV2.Home.route -> TopDestinationV2.Home.route
        route == TopDestinationV2.Repositories.route -> TopDestinationV2.Repositories.route
        route == TopDestinationV2.Builds.route -> TopDestinationV2.Builds.route
        route == TopDestinationV2.Downloads.route -> TopDestinationV2.Downloads.route
        route == TopDestinationV2.Profile.route -> TopDestinationV2.Profile.route
        route == "activity" || route == "installable-apps" ||
            route == "curated-collections" -> TopDestinationV2.Home.route
        route == "auto-match" -> TopDestinationV2.Downloads.route
        route.startsWith("repo/") || route.startsWith("release/") -> TopDestinationV2.Repositories.route
        route.startsWith("build/") || route.startsWith("builds/") ||
            route.startsWith("build-details/") -> TopDestinationV2.Builds.route
        route == TopDestinationV2.Explore.route -> TopDestinationV2.Explore.route
        route == TopDestinationV2.Options.route -> TopDestinationV2.Options.route
        route.startsWith("native-profile/") || route == "accounts-organizations" ||
            route == "more-options" ||
            route.startsWith("app-customization") || route == "app-information" ||
            route == "features-preview" || route == "notifications" ||
            route == "forge-connections" || route == "diagnostics" ||
            route == "advanced-installer" || route == "custom-properties" ||
            route == "translator-settings" -> TopDestinationV2.Profile.route
        else -> null
    }
}

private fun isSettingsChildRoute(route: String): Boolean =
    route.startsWith("app-customization") || route in SETTINGS_CHILD_ROUTES

private val SETTINGS_CHILD_ROUTES = setOf(
    "settings",
    "more-options",
    "app-information",
    "features-preview",
    "forge-connections",
    "diagnostics",
    "advanced-installer",
    "custom-properties",
    "translator-settings",
    "accounts-organizations",
)

internal fun selectedNavigationRoute(route: String?, destinations: List<TopDestinationV2>): String? {
    if (destinations.isEmpty()) return null
    if (route != null && destinations.any { it.route == route }) return route
    if (route != null && isSettingsChildRoute(route) && destinations.any { it == TopDestinationV2.Options }) {
        return TopDestinationV2.Options.route
    }
    val mapped = topLevelNavigationRoute(route)
    if (mapped != null && destinations.any { it.route == mapped }) return mapped
    // The mapped tab is not in this customised bar (or the route is unknown):
    // highlight nothing instead of silently highlighting an unrelated tab.
    return null
}

/** Distinct selected treatment per destination for the Signature bar. */
internal enum class SignatureTabTreatment { Pill, Outline, TopBar, Halo, Leaf, Diamond }

internal fun signatureTabTreatment(destination: TopDestinationV2): SignatureTabTreatment = when (destination) {
    TopDestinationV2.Home -> SignatureTabTreatment.Pill
    TopDestinationV2.Repositories -> SignatureTabTreatment.Outline
    TopDestinationV2.Builds -> SignatureTabTreatment.TopBar
    TopDestinationV2.Downloads -> SignatureTabTreatment.Halo
    TopDestinationV2.Profile -> SignatureTabTreatment.Leaf
    TopDestinationV2.Explore -> SignatureTabTreatment.Diamond
    TopDestinationV2.Options -> SignatureTabTreatment.Outline
}

/** Unread badge stays visible even when Profile is removed from a customised bar. */
internal fun navigationBadgeRoute(destinations: List<TopDestinationV2>): String? =
    destinations.firstOrNull { it == TopDestinationV2.Profile }?.route
        ?: destinations.firstOrNull { it == TopDestinationV2.Options }?.route
        ?: destinations.firstOrNull()?.route

/** Badge counts per visible route; counts whose tab is hidden move to a
 * visible tab instead of vanishing. */
internal fun navigationBadgeCounts(
    destinations: List<TopDestinationV2>,
    profileBadgeCount: Int,
    downloadsBadgeCount: Int
): Map<String, Int> {
    if (destinations.isEmpty()) return emptyMap()
    val counts = mutableMapOf<String, Int>()
    fun add(route: String?, count: Int) {
        if (route != null && count > 0) counts[route] = (counts[route] ?: 0) + count
    }
    add(navigationBadgeRoute(destinations), profileBadgeCount)
    val downloadsRoute = destinations.firstOrNull { it == TopDestinationV2.Downloads }?.route
        ?: navigationBadgeRoute(destinations)
    add(downloadsRoute, downloadsBadgeCount)
    return counts
}

@Composable
private fun PremiumBottomBar(
    selectedRoute: String?,
    destinations: List<TopDestinationV2>,
    style: NavigationBarStyle,
    animationStyle: AnimationStyle,
    reduceMotion: Boolean,
    animationSpeed: Float = 1f,
    lowPerformance: Boolean = false,
    profileBadgeCount: Int = 0,
    downloadsBadgeCount: Int = 0,
    activeDownloadCount: Int = 0,
    onDestinationSelected: (TopDestinationV2) -> Unit,
    modifier: Modifier = Modifier
) {
    val haptic = LocalHapticFeedback.current
    if (destinations.isEmpty()) return
    val selectedIndex = destinations.indexOfFirst { it.route == selectedRoute }
    val selectedDestination = destinations.getOrNull(selectedIndex)
    val duration = (RockMotion.duration(reduceMotion, RockMotion.Navigation) /
        animationSpeed.coerceIn(0.5f, 1.5f)).toInt()
    // Large-font users get a taller bar instead of shrunken labels.
    val barHeight = navigationBarCapsuleHeight(style, LocalDensity.current.fontScale)
    val horizontalInset = 0.dp
    val verticalInset = NavBarVerticalInset
    val barShape = when (style) {
        NavigationBarStyle.Classic, NavigationBarStyle.GradientBar -> RoundedCornerShape(RockRadius.xl)
        NavigationBarStyle.NeonGlow -> RoundedCornerShape(RockRadius.xl)
        NavigationBarStyle.PillLabel -> RoundedCornerShape(percent = 50)
        else -> RoundedCornerShape(RockRadius.xl)
    }
    // Every style is the bar capsule only: translucent so content scrolls
    // underneath and shows through, opaque enough to stay readable. There
    // is never a full-width background band behind the bar.
    val isTransparentBar = false
    val liquidGlass = LocalLiquidGlass.current
    // LiquidGlass 1.0.0 refraction for this tab-bar capsule only. The theme
    // gate already requires Android 13+, Reduce Motion off, a capable
    // device and a non-flat theme; re-checking motion here keeps the bar
    // safe if it is ever composed outside that gate. Repository and other
    // long lists never receive glass refraction.
    val refractTabBar = LocalLiquidGlassTabBar.current && !reduceMotion && !lowPerformance

    Box(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            // No navigationBarsPadding here: the chrome container already
            // applies it once. Applying it twice pushed the bar up by the
            // system inset and hid bottom content behind it.
            .padding(horizontal = horizontalInset, vertical = verticalInset)
            .zIndex(100f)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    when {
                        refractTabBar -> Modifier.glassEffect(Glass.TabBar, barShape)
                        style == NavigationBarStyle.GlassDock -> Modifier.liquidGlassSpecular(barShape)
                        else -> Modifier
                    }
                ),
            shape = barShape,
            color = if (refractTabBar) Color.Transparent else when (style) {
                NavigationBarStyle.GlassDock -> rockSurfaceColor(RockSurfaceRole.Navigation).copy(alpha = 0.76f)
                NavigationBarStyle.NeonGlow -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.88f)
                NavigationBarStyle.GradientBar -> Color.Transparent
                else -> rockSurfaceColor(RockSurfaceRole.Navigation).copy(alpha = 0.88f)
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = when {
                refractTabBar -> null
                style == NavigationBarStyle.GlassDock -> rockSurfaceBorder(RockSurfaceRole.Navigation)
                style == NavigationBarStyle.GradientBar -> BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                style == NavigationBarStyle.NeonGlow -> BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f))
                else -> rockSurfaceBorder(RockSurfaceRole.Navigation)
            },
            tonalElevation = 0.dp,
            shadowElevation = if (
                refractTabBar ||
                liquidGlass ||
                style == NavigationBarStyle.GlassDock ||
                style == NavigationBarStyle.NeonGlow ||
                style == NavigationBarStyle.GradientBar
            ) 0.dp else 6.dp
        ) {
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(barHeight)
                    .then(
                        if (style == NavigationBarStyle.GradientBar) {
                            Modifier.background(
                                Brush.horizontalGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                                        MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                                    )
                                ),
                                barShape
                            )
                        } else Modifier
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp)
            ) {
                val itemWidth = maxWidth / destinations.size
                val density = LocalDensity.current
                val tiltState = LocalTiltSpecular.current
                val isClearGlassLens = style == NavigationBarStyle.GlassDock || style == NavigationBarStyle.Premium
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val treatment = selectedDestination?.let(::signatureTabTreatment) ?: SignatureTabTreatment.Pill
                val signatureShape: Shape = when (treatment) {
                    SignatureTabTreatment.Pill -> CircleShape
                    SignatureTabTreatment.Outline -> RoundedCornerShape(RockRadius.lg)
                    SignatureTabTreatment.TopBar -> RoundedCornerShape(RockRadius.md)
                    SignatureTabTreatment.Halo -> CircleShape
                    SignatureTabTreatment.Leaf -> RoundedCornerShape(topStart = 24.dp, topEnd = 10.dp, bottomEnd = 24.dp, bottomStart = 10.dp)
                    SignatureTabTreatment.Diamond -> CutCornerShape(12.dp)
                }
                val indicatorShape = when {
                    style == NavigationBarStyle.DotIndicator -> CircleShape
                    style == NavigationBarStyle.Signature -> signatureShape
                    style == NavigationBarStyle.PillLabel || isClearGlassLens -> CircleShape
                    else -> RoundedCornerShape(RockRadius.lg)
                }
                val indicatorColor by animateColorAsState(
                    targetValue = when {
                        style == NavigationBarStyle.Signature -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.92f)
                        style == NavigationBarStyle.NeonGlow -> MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        isClearGlassLens -> Color.Transparent
                        style == NavigationBarStyle.GradientBar -> MaterialTheme.colorScheme.primary.copy(alpha = 0.26f)
                        style == NavigationBarStyle.DotIndicator -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                    },
                    animationSpec = colorSpec(animationStyle, reduceMotion, duration),
                    label = "nav-indicator-color"
                )
                val indicatorWidth = when (style) {
                    NavigationBarStyle.DotIndicator -> 20.dp
                    else -> (itemWidth - 2.dp).coerceIn(0.dp, 88.dp).coerceAtMost(itemWidth)
                }
                val itemWidthPx = with(density) { itemWidth.toPx() }
                val indicatorWidthPx = with(density) { indicatorWidth.toPx() }
                val targetIndex = selectedIndex.coerceAtLeast(0)
                val targetCenterPx = itemWidthPx * targetIndex + itemWidthPx / 2f
                val lensCenterAnim = remember { Animatable(targetCenterPx) }
                LaunchedEffect(targetCenterPx, reduceMotion) {
                    if (reduceMotion) {
                        lensCenterAnim.snapTo(targetCenterPx)
                    } else {
                        lensCenterAnim.animateTo(
                            targetValue = targetCenterPx,
                            animationSpec = spring(
                                stiffness = when (animationStyle) {
                                    AnimationStyle.Liquid -> 300f
                                    AnimationStyle.Magnetic -> 540f
                                    else -> 380f
                                },
                                dampingRatio = 0.72f,
                            ),
                        )
                    }
                }
                val indicatorOffsetDp = with(density) {
                    (lensCenterAnim.value - indicatorWidthPx / 2f).toDp()
                }
                val lensVelocityStretch = if (isClearGlassLens && !reduceMotion) {
                    (kotlin.math.abs(lensCenterAnim.velocity) / 2_800f).coerceIn(0f, 0.26f)
                } else 0f
                val scheme = MaterialTheme.colorScheme

                // Sliding icons sit behind the crystal specular rim while bending optically as the lens glides.
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    val badgeCounts = navigationBadgeCounts(destinations, profileBadgeCount, downloadsBadgeCount)
                    destinations.forEachIndexed { index, destination ->
                        val itemBadgeCount = badgeCounts[destination.route] ?: 0
                        val isDownloadingTab = destination == TopDestinationV2.Downloads && activeDownloadCount > 0
                        val itemCenterPx = itemWidthPx * index + itemWidthPx / 2f
                        key(destination.route) {
                        PremiumNavItem(
                            destination = destination,
                            selected = destination.route == selectedRoute,
                            style = style,
                            animationStyle = animationStyle,
                            reduceMotion = reduceMotion,
                            duration = duration,
                            width = itemWidth,
                            badgeCount = itemBadgeCount,
                            isDownloading = isDownloadingTab,
                            lowPerformance = lowPerformance,
                            lensCenterXPx = { if (selectedIndex >= 0 && isClearGlassLens) lensCenterAnim.value else Float.NaN },
                            lensWidthPx = indicatorWidthPx,
                            itemCenterXPx = itemCenterPx,
                            onClick = {
                                runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                onDestinationSelected(destination)
                            }
                        )
                        }
                    }
                }

                // Sliding active indicator: crystal clear glass lens for GlassDock & Premium.
                if (selectedIndex >= 0) Box(
                    Modifier
                        .offset(
                            x = indicatorOffsetDp,
                            y = if (style == NavigationBarStyle.DotIndicator) barHeight - 16.dp else 0.dp
                        )
                        .width(indicatorWidth)
                        .then(
                            if (style == NavigationBarStyle.DotIndicator) Modifier.height(4.dp)
                            else Modifier.fillMaxHeight()
                        )
                        .graphicsLayer {
                            scaleX = 1f + lensVelocityStretch
                            scaleY = 1f - lensVelocityStretch * 0.28f
                        }
                        .clip(indicatorShape)
                        .then(
                            if (isClearGlassLens) {
                                Modifier.drawWithContent {
                                    // Clear refractive glass body: bright upper sheen, clear optical center, subtle caustic base.
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                (if (dark) Color.White else scheme.surface).copy(alpha = if (dark) 0.22f else 0.56f),
                                                (if (dark) Color.White else scheme.primary).copy(alpha = 0.04f),
                                                scheme.primary.copy(alpha = if (dark) 0.14f else 0.12f),
                                            )
                                        ),
                                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                                    )
                                    // Tilt-reactive specular crescent inside the lens dome.
                                    val tilt = tiltState.value
                                    val gx = size.width * (0.5f + tilt.x * 0.36f)
                                    val gy = size.height * (0.28f + tilt.y * 0.26f)
                                    drawCircle(
                                        brush = Brush.radialGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = if (dark) 0.48f else 0.72f),
                                                Color.Transparent,
                                            ),
                                            center = Offset(gx, gy),
                                            radius = size.minDimension * 0.75f,
                                        ),
                                        center = Offset(gx, gy),
                                        radius = size.minDimension * 0.75f,
                                    )
                                    // Double refractive rim: crisp top white + chromatic bottom caustic.
                                    val sw = 1.4.dp.toPx()
                                    drawRoundRect(
                                        brush = Brush.verticalGradient(
                                            colors = listOf(
                                                Color.White.copy(alpha = if (dark) 0.65f else 0.90f),
                                                scheme.primary.copy(alpha = 0.28f),
                                                scheme.tertiary.copy(alpha = 0.44f),
                                            )
                                        ),
                                        topLeft = Offset(sw / 2f, sw / 2f),
                                        size = Size((size.width - sw).coerceAtLeast(0f), (size.height - sw).coerceAtLeast(0f)),
                                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                        style = Stroke(width = sw),
                                    )
                                    drawContent()
                                }
                            } else {
                                Modifier
                                    .then(
                                        when {
                                            style == NavigationBarStyle.Signature && treatment == SignatureTabTreatment.Outline ->
                                                Modifier.border(1.5.dp, scheme.primary.copy(alpha = 0.72f), indicatorShape)
                                            style == NavigationBarStyle.Signature ->
                                                Modifier.border(1.dp, scheme.primary.copy(alpha = 0.28f), indicatorShape)
                                            isTransparentBar && style != NavigationBarStyle.DotIndicator ->
                                                Modifier.border(1.dp, scheme.primary.copy(alpha = 0.22f), indicatorShape)
                                            else -> Modifier
                                        }
                                    )
                                    .background(indicatorColor)
                            }
                        )
                ) {
                    if (style == NavigationBarStyle.Signature && treatment == SignatureTabTreatment.TopBar) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 2.dp)
                                .width(24.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PremiumNavItem(
    destination: TopDestinationV2,
    selected: Boolean,
    style: NavigationBarStyle,
    animationStyle: AnimationStyle,
    reduceMotion: Boolean,
    duration: Int,
    width: Dp,
    badgeCount: Int = 0,
    isDownloading: Boolean = false,
    lowPerformance: Boolean = false,
    lensCenterXPx: () -> Float = { Float.NaN },
    lensWidthPx: Float = 0f,
    itemCenterXPx: Float = 0f,
    onClick: () -> Unit
) {
    val isClearLensStyle = style == NavigationBarStyle.GlassDock || style == NavigationBarStyle.Premium
    val activeIcon = when {
        isClearLensStyle -> MaterialTheme.colorScheme.primary
        style == NavigationBarStyle.Signature -> MaterialTheme.colorScheme.onPrimaryContainer
        style == NavigationBarStyle.NeonGlow || style == NavigationBarStyle.GradientBar -> MaterialTheme.colorScheme.primary
        style == NavigationBarStyle.DotIndicator -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val activeLabel = when {
        isClearLensStyle -> MaterialTheme.colorScheme.onSurface
        style == NavigationBarStyle.Signature -> MaterialTheme.colorScheme.onPrimaryContainer
        style == NavigationBarStyle.NeonGlow ||
            style == NavigationBarStyle.GradientBar ||
            style == NavigationBarStyle.DotIndicator -> MaterialTheme.colorScheme.onSurface
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant
    val iconTint by animateColorAsState(
        targetValue = if (selected || isDownloading) activeIcon else inactive,
        animationSpec = colorSpec(animationStyle, reduceMotion, duration),
        label = "nav-icon-tint"
    )
    val labelTint by animateColorAsState(
        targetValue = if (selected) activeLabel else inactive,
        animationSpec = colorSpec(animationStyle, reduceMotion, duration),
        label = "nav-label-tint"
    )
    // Fixed icon size: animating layout size relayouts the whole bar on every
    // frame. Downloads gets a slightly larger active icon with smooth vertical motion.
    val iconSize = when {
        destination == TopDestinationV2.Downloads && (selected || isDownloading) -> 24.dp
        selected && style == NavigationBarStyle.NeonGlow -> 24.dp
        else -> 22.dp
    }
    // Graphics-layer scale only: no relayout while the indicator slides.
    val iconScale by animateFloatAsState(
        targetValue = if (selected && style == NavigationBarStyle.Signature && !reduceMotion) 1.08f else 1f,
        animationSpec = if (reduceMotion) tween(duration) else spring(stiffness = 440f, dampingRatio = 0.78f),
        label = "nav-icon-scale"
    )
    // Finite download bounce: a few gentle cycles, then it stops instead of
    // animating forever. Animatable (not an infinite transition) so the
    // repeatable spec can actually finish.
    val downloadOffset = remember { Animatable(0f) }
    LaunchedEffect(isDownloading, reduceMotion, lowPerformance) {
        if (isDownloading && !reduceMotion && !lowPerformance) {
            downloadOffset.snapTo(-2.2f)
            downloadOffset.animateTo(
                targetValue = 2.2f,
                animationSpec = repeatable(
                    iterations = 6,
                    animation = tween(durationMillis = 650, easing = LinearEasing),
                    repeatMode = RepeatMode.Reverse
                )
            )
            downloadOffset.snapTo(0f)
        } else {
            downloadOffset.snapTo(0f)
        }
    }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val badgeRingColor = if (selected) {
        when (style) {
            NavigationBarStyle.GlassDock, NavigationBarStyle.Premium -> MaterialTheme.colorScheme.surfaceContainerHigh
            NavigationBarStyle.Signature -> MaterialTheme.colorScheme.primaryContainer
            NavigationBarStyle.DotIndicator,
            NavigationBarStyle.NeonGlow,
            NavigationBarStyle.GradientBar -> MaterialTheme.colorScheme.surfaceContainerHigh
            else -> MaterialTheme.colorScheme.primary
        }
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(RockRadius.lg))
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = if (badgeCount > 0) {
                    val suffix = if (destination == TopDestinationV2.Downloads) "pending updates" else "unread notifications"
                    "${destination.accessibilityLabel}, $badgeCount $suffix"
                } else {
                    destination.accessibilityLabel
                }
                role = Role.Tab
                this.selected = selected
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .padding(horizontal = 2.dp)
                .padding(bottom = if (style == NavigationBarStyle.DotIndicator) 8.dp else 0.dp)
                .graphicsLayer {
                    val lc = lensCenterXPx()
                    if (!reduceMotion && !lc.isNaN()) {
                        val t = FluidDesignMath.lensTransformForItem(
                            itemCenterX = itemCenterXPx,
                            lensCenterX = lc,
                            lensWidth = lensWidthPx,
                        )
                        translationX = t.shiftXPx
                        translationY = t.liftYPx
                        rotationZ = t.rotationZDeg
                    }
                }
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = if (selected) destination.selectedIcon else destination.icon,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize).graphicsLayer {
                        val lc = lensCenterXPx()
                        val lensScale = if (!reduceMotion && !lc.isNaN()) {
                            FluidDesignMath.lensTransformForItem(
                                itemCenterX = itemCenterXPx,
                                lensCenterX = lc,
                                lensWidth = lensWidthPx,
                            ).scale
                        } else 1f
                        val s = iconScale * lensScale
                        scaleX = s
                        scaleY = s
                        translationY = downloadOffset.value
                    },
                    tint = iconTint
                )
                if (badgeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        border = BorderStroke(1.5.dp, badgeRingColor),
                        modifier = Modifier
                            .offset(x = 8.dp, y = (-4).dp)
                            .heightIn(min = 16.dp)
                            .widthIn(min = 16.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                                color = MaterialTheme.colorScheme.onError,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 8.5.sp,
                                    lineHeight = 9.5.sp,
                                    letterSpacing = 0.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 4.5.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
            }
            if (style != NavigationBarStyle.IconOnly && (style != NavigationBarStyle.PillLabel || selected)) {
                if (style != NavigationBarStyle.Compact) Spacer(Modifier.height(3.dp))
                val label = tr(destination.label)
                val baseSp = when {
                    style == NavigationBarStyle.Compact -> 10f
                    style == NavigationBarStyle.Signature && width >= 68.dp -> 12f
                    width >= 60.dp -> 11f
                    else -> 10.5f
                }
                val baseStyle = MaterialTheme.typography.labelMedium.copy(
                    fontSize = baseSp.sp,
                    lineHeight = (baseSp + 2f).sp,
                    letterSpacing = 0.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
                val availableWidthPx = with(density) { (width - 8.dp).coerceAtLeast(16.dp).toPx() }
                val fittedFontSp = remember(textMeasurer, label, baseStyle, availableWidthPx, density.fontScale) {
                    val measuredWidthPx = textMeasurer.measure(
                        text = label,
                        style = baseStyle,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    ).size.width.toFloat()
                    fitNavLabelFontSp(
                        baseSp = baseSp,
                        measuredWidthPx = measuredWidthPx,
                        availableWidthPx = availableWidthPx,
                        fontScale = density.fontScale
                    )
                }
                Text(
                    text = label,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = labelTint,
                    // Measured fit keeps long names ("Downloads") intact across
                    // narrow tabs, translations, and large font scales.
                    style = baseStyle.copy(
                        fontSize = fittedFontSp.sp,
                        lineHeight = (fittedFontSp + 2f).sp
                    )
                )
            }
        }
    }
}

private fun indicatorSpec(style: AnimationStyle, reduceMotion: Boolean, duration: Int): androidx.compose.animation.core.AnimationSpec<Dp> = when {
    reduceMotion -> tween(duration)
    style == AnimationStyle.RockFlow -> tween(180)
    style == AnimationStyle.Cinematic -> tween(240)
    style == AnimationStyle.Liquid -> spring(stiffness = 320f, dampingRatio = 0.82f)
    style == AnimationStyle.Magnetic -> spring(stiffness = 650f, dampingRatio = 0.78f)
    else -> spring(stiffness = 420f, dampingRatio = 0.78f)
}

private fun colorSpec(style: AnimationStyle, reduceMotion: Boolean, duration: Int): androidx.compose.animation.core.AnimationSpec<Color> = when {
    reduceMotion -> tween(duration)
    style == AnimationStyle.RockFlow -> tween(160)
    style == AnimationStyle.Cinematic -> tween(210)
    style == AnimationStyle.Liquid -> tween(200)
    style == AnimationStyle.Magnetic -> spring(stiffness = 680f, dampingRatio = 0.82f)
    else -> spring(stiffness = 480f, dampingRatio = 0.82f)
}

