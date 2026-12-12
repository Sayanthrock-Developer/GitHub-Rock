package com.sayanthrock.githubrock.ui.navigation

import com.sayanthrock.githubrock.core.translation.tr

import android.content.res.Configuration
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import com.sayanthrock.githubrock.data.settings.AnimationStyle
import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor

internal val rockNavigationDestinations = listOf(
    TopDestinationV2.Home,
    TopDestinationV2.Repositories,
    TopDestinationV2.Builds,
    TopDestinationV2.Downloads,
    TopDestinationV2.Profile
)

@Composable
fun RockNavigationChrome(
    navController: NavHostController,
    destinations: List<TopDestinationV2> = rockNavigationDestinations,
    style: NavigationBarStyle = NavigationBarStyle.Signature,
    animationStyle: AnimationStyle = AnimationStyle.Spring,
    reduceMotion: Boolean = false,
    modifier: Modifier = Modifier,
    profileBadgeCount: Int = 0,
    downloadsBadgeCount: Int = 0
) {
    val entry by navController.currentBackStackEntryAsState()
    val visibleDestinations = remember(destinations) { destinations.distinctBy { it.route } }
    if (visibleDestinations.isEmpty()) return
    val selectedRoute = selectedNavigationRoute(entry?.destination?.route, visibleDestinations)
        ?: visibleDestinations.first().route
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) == Configuration.UI_MODE_TYPE_TELEVISION
    if (isTv) {
        TvNavigationRail(
            selectedRoute = selectedRoute,
            destinations = visibleDestinations,
            onDestinationSelected = { navigateToTopLevel(navController, it) },
            modifier = modifier.fillMaxSize().zIndex(10f)
        )
        return
    }
    Box(modifier.fillMaxSize().zIndex(10f)) {
        PremiumBottomBar(
            selectedRoute = selectedRoute,
            destinations = visibleDestinations,
            style = style,
            animationStyle = animationStyle,
            reduceMotion = reduceMotion,
            profileBadgeCount = profileBadgeCount,
            downloadsBadgeCount = downloadsBadgeCount,
            onDestinationSelected = { navigateToTopLevel(navController, it) },
            modifier = Modifier.align(Alignment.BottomCenter).zIndex(10f)
        )
    }
}

private fun navigateToTopLevel(navController: NavHostController, destination: TopDestinationV2) {
    val currentRoute = navController.currentBackStackEntry?.destination?.route
    if (currentRoute == destination.route) return
    navController.navigate(destination.route) {
        popUpTo(TopDestinationV2.Home.route) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

internal fun topLevelNavigationRoute(route: String?): String? {
    if (route == null) return null
    return when {
        route == TopDestinationV2.Home.route -> TopDestinationV2.Home.route
        route == TopDestinationV2.Repositories.route -> TopDestinationV2.Repositories.route
        route == TopDestinationV2.Builds.route -> TopDestinationV2.Builds.route
        route == TopDestinationV2.Downloads.route -> TopDestinationV2.Downloads.route
        route == TopDestinationV2.Profile.route -> TopDestinationV2.Profile.route
        route.startsWith("repo/") || route.startsWith("release/") -> TopDestinationV2.Repositories.route
        route.startsWith("build/") || route.startsWith("builds/") ||
            route.startsWith("build-details/") -> TopDestinationV2.Builds.route
        route == TopDestinationV2.Explore.route -> TopDestinationV2.Repositories.route
        route.startsWith("native-profile/") || route == "accounts-organizations" ||
            route == "settings" || route == "app-customization" ||
            route == "app-information" || route == "features-preview" ||
            route == "notifications" -> TopDestinationV2.Profile.route
        else -> null
    }
}

internal fun selectedNavigationRoute(route: String?, destinations: List<TopDestinationV2>): String? {
    if (destinations.isEmpty()) return null
    if (route != null && destinations.any { it.route == route }) return route
    val mapped = topLevelNavigationRoute(route)
    if (mapped != null && destinations.any { it.route == mapped }) return mapped
    // Customised bars may not contain the mapped tab; highlight Home when it
    // is present instead of silently highlighting an unrelated first tab.
    return destinations.firstOrNull { it.route == TopDestinationV2.Home.route }?.route
        ?: destinations.first().route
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

@Composable
private fun PremiumBottomBar(
    selectedRoute: String?,
    destinations: List<TopDestinationV2>,
    style: NavigationBarStyle,
    animationStyle: AnimationStyle,
    reduceMotion: Boolean,
    profileBadgeCount: Int = 0,
    downloadsBadgeCount: Int = 0,
    onDestinationSelected: (TopDestinationV2) -> Unit,
    modifier: Modifier = Modifier
) {
    if (destinations.isEmpty()) return
    val view = LocalView.current
    val selectedIndex = destinations.indexOfFirst { it.route == selectedRoute }.coerceAtLeast(0)
    val duration = RockMotion.duration(reduceMotion, RockMotion.Navigation)
    val compact = style == NavigationBarStyle.Compact || style == NavigationBarStyle.IconOnly
    val barHeight = when (style) {
        NavigationBarStyle.Signature -> 72.dp
        NavigationBarStyle.Compact, NavigationBarStyle.IconOnly -> 60.dp
        NavigationBarStyle.DotIndicator -> 60.dp
        NavigationBarStyle.Classic, NavigationBarStyle.GradientBar -> 64.dp
        else -> 68.dp
    }
    val horizontalInset = when (style) {
        NavigationBarStyle.Signature -> 14.dp
        // Never touch the physical edge: curved glass clips a flush bar.
        NavigationBarStyle.Classic, NavigationBarStyle.GradientBar -> 12.dp
        NavigationBarStyle.Compact, NavigationBarStyle.IconOnly -> 12.dp
        NavigationBarStyle.GlassDock -> 20.dp
        NavigationBarStyle.DotIndicator -> 24.dp
        else -> 16.dp
    }
    val verticalInset = when (style) {
        NavigationBarStyle.Compact, NavigationBarStyle.IconOnly -> 6.dp
        NavigationBarStyle.DotIndicator -> 8.dp
        else -> 10.dp
    }
    val barShape = when (style) {
        NavigationBarStyle.Signature -> RoundedCornerShape(26.dp)
        NavigationBarStyle.Classic, NavigationBarStyle.GradientBar -> RoundedCornerShape(20.dp)
        NavigationBarStyle.GlassDock -> RoundedCornerShape(28.dp)
        NavigationBarStyle.NeonGlow -> RoundedCornerShape(24.dp)
        NavigationBarStyle.PillLabel -> RoundedCornerShape(percent = 50)
        NavigationBarStyle.DotIndicator -> RoundedCornerShape(32.dp)
        else -> RoundedCornerShape(RockShapes.Navigation)
    }

    Box(
        modifier = modifier
            .widthIn(max = 640.dp)
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = horizontalInset, vertical = verticalInset)
            .zIndex(100f)
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = barShape,
            color = when (style) {
                NavigationBarStyle.GlassDock -> MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
                NavigationBarStyle.NeonGlow -> MaterialTheme.colorScheme.surfaceContainerHigh
                NavigationBarStyle.GradientBar -> Color.Transparent
                else -> rockSurfaceColor(RockSurfaceRole.Navigation)
            },
            contentColor = MaterialTheme.colorScheme.onSurface,
            border = when (style) {
                NavigationBarStyle.GlassDock -> BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.18f))
                NavigationBarStyle.NeonGlow -> BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.65f))
                else -> rockSurfaceBorder(RockSurfaceRole.Navigation)
            },
            tonalElevation = 2.dp,
            // Restrained shadow: large blurred shadows are redrawn on every
            // frame of the indicator animation and muddy the background.
            shadowElevation = when (style) {
                NavigationBarStyle.NeonGlow -> 8.dp
                NavigationBarStyle.GlassDock -> 4.dp
                else -> 6.dp
            }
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
                                        MaterialTheme.colorScheme.primaryContainer,
                                        MaterialTheme.colorScheme.secondaryContainer
                                    )
                                ),
                                barShape
                            )
                        } else Modifier
                    )
                    .padding(horizontal = if (style == NavigationBarStyle.Classic) 4.dp else 8.dp, vertical = 6.dp)
                    .then(navigationSlideGesture(view, destinations, onDestinationSelected))
            ) {
                val itemWidth = maxWidth / destinations.size
                val selectedDestination = destinations.getOrNull(selectedIndex) ?: destinations.first()
                val treatment = signatureTabTreatment(selectedDestination)
                val signatureShape: Shape = when (treatment) {
                    SignatureTabTreatment.Pill -> RoundedCornerShape(18.dp)
                    SignatureTabTreatment.Outline -> RoundedCornerShape(12.dp)
                    SignatureTabTreatment.TopBar -> RoundedCornerShape(14.dp)
                    SignatureTabTreatment.Halo -> RoundedCornerShape(percent = 50)
                    SignatureTabTreatment.Leaf -> RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomEnd = 22.dp, bottomStart = 6.dp)
                    SignatureTabTreatment.Diamond -> RoundedCornerShape(8.dp)
                }
                val signatureColor by animateColorAsState(
                    targetValue = when (treatment) {
                        SignatureTabTreatment.Pill, SignatureTabTreatment.Halo -> MaterialTheme.colorScheme.primaryContainer
                        SignatureTabTreatment.Outline, SignatureTabTreatment.Leaf -> MaterialTheme.colorScheme.secondaryContainer
                        SignatureTabTreatment.TopBar, SignatureTabTreatment.Diamond -> MaterialTheme.colorScheme.tertiaryContainer
                    },
                    animationSpec = colorSpec(animationStyle, reduceMotion, duration),
                    label = "nav-signature-indicator"
                )
                val indicatorWidth = if (style == NavigationBarStyle.DotIndicator) 6.dp else (itemWidth - 10.dp).coerceIn(0.dp, 72.dp).coerceAtMost(itemWidth)
                val indicatorOffset by animateDpAsState(
                    targetValue = itemWidth * selectedIndex + (itemWidth - indicatorWidth) / 2,
                    animationSpec = indicatorSpec(animationStyle, reduceMotion, duration),
                    label = "nav-indicator-offset"
                )
                // Sliding active indicator.
                Box(
                    Modifier
                        .offset(
                            x = indicatorOffset,
                            y = if (style == NavigationBarStyle.DotIndicator) barHeight - 20.dp else 0.dp
                        )
                        .width(indicatorWidth)
                        .then(
                            if (style == NavigationBarStyle.DotIndicator) Modifier.height(6.dp)
                            else Modifier.fillMaxHeight()
                        )
                        .clip(
                            when (style) {
                                NavigationBarStyle.DotIndicator -> CircleShape
                                NavigationBarStyle.Signature -> signatureShape
                                else -> RoundedCornerShape(18.dp)
                            }
                        )
                        .then(
                            if (style == NavigationBarStyle.Signature &&
                                (treatment == SignatureTabTreatment.Outline || treatment == SignatureTabTreatment.Halo)
                            ) {
                                Modifier.border(
                                    1.5.dp,
                                    if (treatment == SignatureTabTreatment.Halo) {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
                                    },
                                    signatureShape
                                )
                            } else Modifier
                        )
                        .background(
                            when (style) {
                                NavigationBarStyle.Signature -> signatureColor
                                NavigationBarStyle.NeonGlow -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                                NavigationBarStyle.GlassDock -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                                NavigationBarStyle.GradientBar -> MaterialTheme.colorScheme.primary.copy(alpha = 0.30f)
                                NavigationBarStyle.DotIndicator -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.secondaryContainer
                            }
                        )
                ) {
                    if (style == NavigationBarStyle.Signature && treatment == SignatureTabTreatment.TopBar) {
                        Box(
                            Modifier
                                .align(Alignment.TopCenter)
                                .padding(top = 3.dp)
                                .width(22.dp)
                                .height(3.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.tertiary)
                        )
                    }
                    if (style == NavigationBarStyle.Signature && treatment == SignatureTabTreatment.Leaf) {
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 3.dp)
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary)
                        )
                    }
                }
                Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    val profileBadgeRoute = navigationBadgeRoute(destinations)
                    destinations.forEach { destination ->
                        val itemBadgeCount = when (destination.route) {
                            profileBadgeRoute -> profileBadgeCount
                            TopDestinationV2.Downloads.route -> downloadsBadgeCount
                            else -> 0
                        }
                        PremiumNavItem(
                            destination = destination,
                            selected = destination.route == selectedRoute,
                            style = style,
                            animationStyle = animationStyle,
                            reduceMotion = reduceMotion,
                            duration = duration,
                            width = itemWidth,
                            badgeCount = itemBadgeCount,
                            onClick = { onDestinationSelected(destination) }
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
    onClick: () -> Unit
) {
    val treatment = signatureTabTreatment(destination)
    val activeIcon = when {
        style == NavigationBarStyle.Signature -> when (treatment) {
            SignatureTabTreatment.Pill, SignatureTabTreatment.Halo -> MaterialTheme.colorScheme.onPrimaryContainer
            SignatureTabTreatment.Outline, SignatureTabTreatment.Leaf -> MaterialTheme.colorScheme.onSecondaryContainer
            SignatureTabTreatment.TopBar, SignatureTabTreatment.Diamond -> MaterialTheme.colorScheme.onTertiaryContainer
        }
        style == NavigationBarStyle.NeonGlow || style == NavigationBarStyle.GradientBar -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSecondaryContainer
    }
    val activeLabel = MaterialTheme.colorScheme.onSurface
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant
    val iconTint by animateColorAsState(
        targetValue = if (selected) activeIcon else inactive,
        animationSpec = colorSpec(animationStyle, reduceMotion, duration),
        label = "nav-icon-tint"
    )
    val labelTint by animateColorAsState(
        targetValue = if (selected) activeLabel else inactive,
        animationSpec = colorSpec(animationStyle, reduceMotion, duration),
        label = "nav-label-tint"
    )
    // Fixed icon size: animating layout size relayouts the whole bar on every
    // frame. Selection is already shown by the indicator, tint and label.
    val iconSize = if (selected && style == NavigationBarStyle.NeonGlow) 26.dp else 24.dp
    // Graphics-layer scale only: no relayout while the indicator slides.
    val iconScale by animateFloatAsState(
        targetValue = if (selected && style == NavigationBarStyle.Signature && !reduceMotion) {
            when (treatment) {
                SignatureTabTreatment.Pill -> 1.10f
                SignatureTabTreatment.Outline -> 1.05f
                SignatureTabTreatment.TopBar -> 1.12f
                SignatureTabTreatment.Halo -> 1.08f
                SignatureTabTreatment.Leaf -> 1.06f
                SignatureTabTreatment.Diamond -> 1.10f
            }
        } else 1f,
        animationSpec = if (reduceMotion) tween(duration) else spring(stiffness = 480f, dampingRatio = 0.82f),
        label = "nav-icon-scale"
    )

    Box(
        modifier = Modifier
            .width(width)
            .fillMaxHeight()
            .clip(RoundedCornerShape(18.dp))
            .rockPressScale()
            .clickable(role = Role.Tab, onClick = onClick)
            .semantics {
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
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = if (selected) destination.selectedIcon else destination.icon,
                    contentDescription = destination.accessibilityLabel,
                    modifier = Modifier.size(iconSize).graphicsLayer { scaleX = iconScale; scaleY = iconScale },
                    tint = iconTint
                )
                if (badgeCount > 0) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.offset(x = 8.dp, y = (-4).dp)
                    ) {
                        Text(
                            text = if (badgeCount > 99) "99+" else badgeCount.toString(),
                            color = MaterialTheme.colorScheme.onError,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp)
                        )
                    }
                }
            }
            if (style != NavigationBarStyle.IconOnly && (style != NavigationBarStyle.PillLabel || selected)) {
                if (style != NavigationBarStyle.Compact) Spacer(Modifier.height(4.dp))
                Text(
                    text = tr(destination.label),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    color = labelTint,
                    // Normal readable label in the user's chosen font theme;
                    // narrower tabs step down slightly so "Downloads" fits.
                    style = MaterialTheme.typography.labelMedium,
                    // Auto-fit: shrink the label so long names ("Downloads")
                    // are never truncated ("Downlo...") on narrow tabs or at
                    // large font scales / high DPI.
                    fontSize = run {
                        val base = when {
                            style == NavigationBarStyle.Compact -> 10f
                            style == NavigationBarStyle.Signature && width >= 68.dp -> 12f
                            else -> 11f
                        }
                        val labelLength = tr(destination.label).length.coerceAtLeast(1)
                        val fit = (width.value - 10f) / (labelLength * 0.60f)
                        val fontScale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                        minOf(base, fit / fontScale).coerceIn(8.5f, base).sp
                    },
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    lineHeight = 13.sp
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

private fun navigationSlideGesture(view: View, destinations: List<TopDestinationV2>, onDestinationSelected: (TopDestinationV2) -> Unit): Modifier = Modifier.pointerInput(destinations) {
    var lastIndex = -1
    var totalX = 0f
    var totalY = 0f
    detectDragGesturesAfterLongPress(
        onDragStart = {
            lastIndex = -1
            totalX = 0f
            totalY = 0f
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        },
        onDragEnd = { lastIndex = -1 },
        onDragCancel = { lastIndex = -1 },
        onDrag = { change, dragAmount ->
            if (size.width <= 0) return@detectDragGesturesAfterLongPress
            totalX += dragAmount.x
            totalY += dragAmount.y
            if (kotlin.math.abs(totalX) < 16f || kotlin.math.abs(totalX) <= kotlin.math.abs(totalY)) return@detectDragGesturesAfterLongPress
            change.consume()
            val index = (change.position.x / size.width * destinations.size).toInt().coerceIn(0, destinations.lastIndex)
            if (index != lastIndex) {
                lastIndex = index
                onDestinationSelected(destinations[index])
            }
        }
    )
}
