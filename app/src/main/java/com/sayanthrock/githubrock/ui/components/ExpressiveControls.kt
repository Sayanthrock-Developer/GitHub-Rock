package com.sayanthrock.githubrock.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlass
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import com.sayanthrock.githubrock.ui.theme.RockBorderWidth
import com.sayanthrock.githubrock.ui.theme.RockElevation
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import kotlinx.coroutines.delay

/**
 * Responsive layout metrics for fixed full-screen Material 3 Expressive (2027)
 * entry screens. Computes balanced gutters, vertical rhythm, row heights and
 * button heights from actual viewport bounds + font scale so nothing clips,
 * overlaps or leaves awkward dead voids on compact phones, tall flagships,
 * large font scales or tablets.
 */
@Immutable
data class ExpressiveLayoutScale(
    val compactHeight: Boolean,
    val veryCompact: Boolean,
    val narrow: Boolean,
    val wide: Boolean,
    val spacious: Boolean,
    val gutter: Dp,
    val verticalPad: Dp,
    val sectionGap: Dp,
    val groupItemGap: Dp,
    val trayPadding: Dp,
    val rowMinHeight: Dp,
    val loginRowMinHeight: Dp,
    val primaryButtonHeight: Dp,
    val secondaryButtonHeight: Dp,
    val iconWellSize: Dp,
    val heroBadgeSize: Dp,
    val contentMaxWidth: Dp
)

fun rememberExpressiveLayoutScale(
    maxWidth: Dp,
    maxHeight: Dp,
    fontScale: Float
): ExpressiveLayoutScale {
    val safeFontScale = if (fontScale.isFinite()) fontScale.coerceAtLeast(0.8f) else 1f
    val compactHeight = maxHeight < 640.dp || safeFontScale > 1.18f
    val veryCompact = maxHeight < 500.dp
    val narrow = maxWidth < 360.dp
    val wide = maxWidth >= 600.dp
    val spacious = maxHeight >= 760.dp && safeFontScale <= 1.15f

    return ExpressiveLayoutScale(
        compactHeight = compactHeight,
        veryCompact = veryCompact,
        narrow = narrow,
        wide = wide,
        spacious = spacious,
        gutter = when {
            narrow -> 14.dp
            wide -> 24.dp
            else -> RockSpacing.screen
        },
        verticalPad = when {
            veryCompact -> RockSpacing.xs
            compactHeight -> RockSpacing.xs + 2.dp
            spacious -> RockSpacing.md + 2.dp
            else -> RockSpacing.md
        },
        sectionGap = when {
            veryCompact -> 6.dp
            compactHeight -> RockSpacing.xs
            spacious -> RockSpacing.md
            else -> RockSpacing.sm
        },
        groupItemGap = if (compactHeight) 2.dp else 3.dp,
        trayPadding = if (compactHeight) 0.dp else RockSpacing.xxs,
        rowMinHeight = when {
            compactHeight -> 48.dp
            spacious -> 56.dp
            else -> 52.dp
        },
        loginRowMinHeight = when {
            compactHeight -> 54.dp
            spacious -> 76.dp
            else -> 68.dp
        },
        primaryButtonHeight = when {
            compactHeight -> 48.dp
            spacious -> 58.dp
            else -> 54.dp
        },
        secondaryButtonHeight = when {
            compactHeight -> 48.dp
            else -> 52.dp
        },
        iconWellSize = when {
            compactHeight -> 32.dp
            narrow -> 34.dp
            spacious -> 40.dp
            else -> 36.dp
        },
        heroBadgeSize = when {
            compactHeight -> 52.dp
            spacious -> 84.dp
            else -> 70.dp
        },
        contentMaxWidth = if (wide) 560.dp else 520.dp
    )
}

/**
 * 2027 Material 3 tonal layering depth levels.
 * Every surface sits on an intentional elevation step:
 *  - Tray: recessed container deck grouping related controls (Layer 1)
 *  - Item: interactive card/row lifted above its tray (Layer 2)
 *  - Elevated: featured hero/preview/badge focus plane (Layer 3)
 */
enum class ExpressiveLayer {
    Tray, Item, Elevated
}

/** Returns true when continuous decorative animations may run safely. */
@Composable
fun rememberExpressiveAmbientEnabled(): Boolean {
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    return motion.animateReveals && !reduceMotion
}

/**
 * Resolves a sculpted top-lit border that respects dark, light, liquid glass
 * and pure-black AMOLED themes. On AMOLED, tonal fills collapse to pure black,
 * so the border strengthens slightly to preserve crisp layer separation.
 */
@Composable
fun expressiveLayerBorder(
    layer: ExpressiveLayer,
    highlighted: Boolean = false,
    error: Boolean = false
): BorderStroke {
    val colors = MaterialTheme.colorScheme
    val isAmoled = colors.background == Color.Black
    val isDark = colors.background.luminance() < 0.5f
    val isLiquid = LocalLiquidGlass.current

    if (error) {
        return BorderStroke(
            width = if (isLiquid) 1.3.dp else RockBorderWidth,
            color = colors.error.copy(alpha = if (isDark) 0.58f else 0.45f)
        )
    }
    if (highlighted) {
        return BorderStroke(
            width = if (isLiquid) 1.35.dp else RockBorderWidth,
            color = colors.primary.copy(alpha = if (isDark) 0.56f else 0.40f)
        )
    }

    val topAlpha = when {
        isLiquid -> 0.30f
        isAmoled -> if (layer == ExpressiveLayer.Tray) 0.55f else 0.78f
        isDark -> when (layer) {
            ExpressiveLayer.Tray -> 0.11f
            ExpressiveLayer.Item -> 0.14f
            ExpressiveLayer.Elevated -> 0.20f
        }
        else -> when (layer) {
            ExpressiveLayer.Tray -> 0.42f
            ExpressiveLayer.Item -> 0.58f
            ExpressiveLayer.Elevated -> 0.72f
        }
    }
    val bottomAlpha = when {
        isLiquid -> 0.10f
        isAmoled -> if (layer == ExpressiveLayer.Tray) 0.35f else 0.52f
        isDark -> when (layer) {
            ExpressiveLayer.Tray -> 0.04f
            ExpressiveLayer.Item -> 0.06f
            ExpressiveLayer.Elevated -> 0.09f
        }
        else -> when (layer) {
            ExpressiveLayer.Tray -> 0.22f
            ExpressiveLayer.Item -> 0.38f
            ExpressiveLayer.Elevated -> 0.48f
        }
    }

    val topColor = if (isDark) colors.onSurface.copy(alpha = topAlpha) else colors.outlineVariant.copy(alpha = topAlpha)
    val bottomColor = colors.outlineVariant.copy(alpha = bottomAlpha)
    return BorderStroke(
        width = if (isLiquid && layer != ExpressiveLayer.Tray) 1.25.dp else RockBorderWidth,
        brush = Brush.verticalGradient(colors = listOf(topColor, bottomColor))
    )
}

/**
 * Fluid 2027 wave entrance for headers, cards, trays and rows.
 * All nodes remain composed from frame 0 with readable starting alpha so
 * accessibility and UI tests never lose nodes during choreography.
 */
@Composable
fun ExpressiveWaveEntrance(
    index: Int,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val motion = LocalRockMotion.current
    val animate = motion.animateReveals && !LocalReduceMotion.current && !motion.reduceMotion
    val progress = remember(animate) { Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(animate, index) {
        if (!animate) {
            progress.snapTo(1f)
            return@LaunchedEffect
        }
        delay((index.coerceIn(0, 4) * 18L))
        progress.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.78f, stiffness = 780f)
        )
    }

    val layerModifier = if (animate) {
        Modifier.graphicsLayer {
            val p = progress.value
            alpha = (0.72f + 0.28f * p).coerceIn(0f, 1f)
            translationY = (1f - p) * 10.dp.toPx()
            val scale = 0.965f + 0.035f * p
            scaleX = scale
            scaleY = scale
        }
    } else {
        Modifier
    }
    Box(modifier = modifier.then(layerModifier)) {
        content()
    }
}

/**
 * Ambient specular shimmer sweep across a pill or card surface.
 * Reads animation phase strictly in the draw phase (zero recomposition).
 */
fun Modifier.expressiveShimmerSweep(
    enabled: Boolean,
    cornerRadiusDp: Dp,
    tint: Color = Color.White,
    durationMillis: Int = 3400,
    peakAlpha: Float = 0.22f
): Modifier = composed {
    val ambient = rememberExpressiveAmbientEnabled() && enabled
    val transition = if (ambient) rememberInfiniteTransition(label = "shimmer") else null
    val phase = transition?.animateFloat(
        initialValue = -0.55f,
        targetValue = 1.55f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = durationMillis, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmerPhase"
    )

    drawWithContent {
        drawContent()
        val p = phase?.value ?: return@drawWithContent
        if (p < -0.35f || p > 1.35f) return@drawWithContent
        val r = minOf(cornerRadiusDp.toPx(), size.minDimension / 2f)
        val clip = Path().apply {
            addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r)))
        }
        val beamWidth = size.width * 0.36f
        val startX = size.width * p - beamWidth / 2f
        clipPath(clip) {
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = peakAlpha),
                        Color.Transparent
                    ),
                    start = Offset(startX, 0f),
                    end = Offset(startX + beamWidth, size.height)
                )
            )
        }
    }
}

/**
 * Expanding live ping dot used next to labels like "LIVE PREVIEW" and
 * "Password-free GitHub sign-in". Pure draw-phase animation.
 */
@Composable
fun ExpressivePulseDot(
    color: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 8.dp
) {
    val ambient = rememberExpressiveAmbientEnabled()
    val transition = if (ambient) rememberInfiniteTransition(label = "pulseDot") else null
    val phase = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulsePhase"
    )

    Box(
        modifier = Modifier
            .size(size * 2.2f)
            .drawBehind {
                val rCore = size.toPx() / 2f
                val p = phase?.value
                if (p != null) {
                    val ringRadius = rCore + (this.size.minDimension / 2f - rCore) * p
                    drawCircle(
                        color = color.copy(alpha = (1f - p) * 0.45f),
                        radius = ringRadius,
                        center = center
                    )
                }
                drawCircle(
                    color = color,
                    radius = rCore,
                    center = center
                )
            }
    )
}

/**
 * Expanding concentric radar waves behind a waiting indicator (browser OAuth).
 * Runs purely in the draw phase for smooth 60–120 fps performance.
 */
fun Modifier.expressiveRadarWaves(
    color: Color,
    enabled: Boolean
): Modifier = composed {
    val ambient = rememberExpressiveAmbientEnabled() && enabled
    val transition = if (ambient) rememberInfiniteTransition(label = "radar") else null
    val phase = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "radarPhase"
    )

    drawBehind {
        val baseP = phase?.value ?: return@drawBehind
        val maxR = size.minDimension / 2f
        val minR = maxR * 0.42f
        listOf(0f, 0.33f, 0.66f).forEach { offset ->
            val p = (baseP + offset) % 1f
            val r = minR + (maxR - minR) * p
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.32f),
                radius = r,
                center = center,
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }
}

/**
 * Rotating gradient specular rim rendered around an expressive squircle hero
 * mark. Pauses cleanly on reduced motion or low-performance devices.
 */
fun Modifier.expressiveOrbitRim(
    primary: Color,
    tertiary: Color,
    cornerRadius: Dp,
    enabled: Boolean
): Modifier = composed {
    val ambient = rememberExpressiveAmbientEnabled() && enabled
    val transition = if (ambient) rememberInfiniteTransition(label = "orbitRim") else null
    val angle = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )

    drawWithContent {
        val deg = angle?.value ?: 0f
        val inset = 1.dp.toPx()
        val r = cornerRadius.toPx()
        val brush = Brush.sweepGradient(
            colors = listOf(
                Color.Transparent,
                primary.copy(alpha = 0.65f),
                tertiary.copy(alpha = 0.45f),
                Color.Transparent,
                primary.copy(alpha = 0.25f),
                Color.Transparent
            ),
            center = center
        )
        drawContent()
        rotate(degrees = deg, pivot = center) {
            drawRoundRect(
                brush = brush,
                topLeft = Offset(inset, inset),
                size = Size(size.width - inset * 2f, size.height - inset * 2f),
                cornerRadius = CornerRadius(r, r),
                style = Stroke(width = 1.6.dp.toPx())
            )
        }
    }
}

/**
 * Layer 1 tray grouping related interactive rows into one clear Material 3
 * visual plane. Collapses padding cleanly on compact heights so tight screens
 * stay scroll-free.
 */
@Composable
fun ExpressiveLayerTray(
    padding: Dp,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val isAmoled = colors.background == Color.Black
    val isDark = colors.background.luminance() < 0.5f

    if (padding <= 0.dp) {
        Column(modifier = modifier.fillMaxWidth(), content = content)
    } else {
        val trayColor = when {
            LocalLiquidGlass.current -> colors.surfaceContainerLowest.copy(alpha = 0.46f)
            isAmoled -> colors.background
            isDark -> colors.surfaceContainerLowest.copy(alpha = 0.80f)
            else -> colors.surfaceContainerLow.copy(alpha = 0.88f)
        }
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = RoundedCornerShape(RockRadius.lg + padding),
            color = trayColor,
            border = expressiveLayerBorder(ExpressiveLayer.Tray)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(padding),
                content = content
            )
        }
    }
}

/** Visual style of an [ExpressiveActionButton]. */
enum class ExpressiveButtonVariant {
    Primary, Tonal, Outlined
}

/**
 * 2027 Material 3 Expressive button with signature animation physics:
 *  - Spring scale compression + playful release bounce (`rockPressScale`)
 *  - Dramatic pill → squircle corner morph (`minHeight/2 → RockRadius.xs+4dp`)
 *  - Expanding radial click shockwave burst on every tap
 *  - Subtle specular shimmer sweep on active Primary CTAs
 *  - Trailing icon forward glide (`+5 dp`) on press
 *  - Click haptic feedback
 *  - Static instant fallback when reduced motion / low-performance is active
 */
@Composable
fun ExpressiveActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    variant: ExpressiveButtonVariant = ExpressiveButtonVariant.Primary,
    minHeight: Dp = 54.dp,
    shimmer: Boolean = variant == ExpressiveButtonVariant.Primary,
    contentPadding: PaddingValues = PaddingValues(horizontal = RockSpacing.lg, vertical = RockSpacing.xs),
    description: String? = null,
    content: @Composable RowScope.(iconNudgeDp: Dp) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val animate = motion.animatePress && !reduceMotion
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val effectivePressed = pressed && enabled && !loading
    val isAmoled = colors.background == Color.Black

    var burstToken by remember { mutableIntStateOf(0) }
    val burstProgress = remember { Animatable(0f) }
    LaunchedEffect(burstToken) {
        if (burstToken == 0 || !animate) return@LaunchedEffect
        burstProgress.snapTo(0f)
        burstProgress.animateTo(1f, tween(durationMillis = 420, easing = FastOutSlowInEasing))
    }

    val restRadius = (minHeight / 2f).coerceAtLeast(RockRadius.md)
    val targetRadius = if (effectivePressed && animate) RockRadius.sm else restRadius
    val cornerRadius by animateDpAsState(
        targetValue = targetRadius,
        animationSpec = if (effectivePressed) {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1150f)
        } else {
            spring(dampingRatio = 0.54f, stiffness = 420f)
        },
        label = "buttonCornerMorph"
    )
    val iconNudge by animateDpAsState(
        targetValue = if (effectivePressed && animate) 5.dp else 0.dp,
        animationSpec = if (effectivePressed) RockMotion.pressIn(motion) else RockMotion.pressOut(motion),
        label = "buttonIconNudge"
    )
    val morphedShape = RoundedCornerShape(cornerRadius)

    val containerColor by animateColorAsState(
        targetValue = when (variant) {
            ExpressiveButtonVariant.Primary -> if (enabled) colors.primary else colors.onSurface.copy(alpha = 0.12f)
            ExpressiveButtonVariant.Tonal -> if (enabled) {
                if (isAmoled) colors.surfaceContainerHigh else rockSurfaceColor(RockSurfaceRole.Elevated)
            } else {
                colors.onSurface.copy(alpha = 0.08f)
            }
            ExpressiveButtonVariant.Outlined -> Color.Transparent
        },
        animationSpec = RockMotion.content(motion),
        label = "buttonBg"
    )
    val contentColor = when (variant) {
        ExpressiveButtonVariant.Primary -> if (enabled) colors.onPrimary else colors.onSurface.copy(alpha = 0.38f)
        ExpressiveButtonVariant.Tonal -> if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)
        ExpressiveButtonVariant.Outlined -> if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)
    }
    val border = when (variant) {
        ExpressiveButtonVariant.Outlined -> expressiveLayerBorder(ExpressiveLayer.Item, highlighted = effectivePressed)
        ExpressiveButtonVariant.Tonal -> expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = effectivePressed)
        ExpressiveButtonVariant.Primary -> null
    }
    val shadow = if (variant == ExpressiveButtonVariant.Primary && enabled && !isAmoled && !effectivePressed) {
        RockElevation.raised
    } else {
        RockElevation.flat
    }
    val highlightColor = if (variant == ExpressiveButtonVariant.Primary) colors.onPrimary else colors.primary

    Surface(
        onClick = {
            burstToken++
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            onClick()
        },
        enabled = enabled && !loading,
        interactionSource = interactionSource,
        shape = morphedShape,
        color = containerColor,
        contentColor = contentColor,
        border = border,
        shadowElevation = shadow,
        modifier = modifier
            .heightIn(min = minHeight)
            .rockPressScale(
                enabled = enabled && !loading,
                interactionSource = interactionSource,
                pressedScale = 0.945f,
                pressedAlpha = 0.92f,
                shape = morphedShape,
                highlightColor = highlightColor
            )
            .expressiveShimmerSweep(
                enabled = shimmer && enabled && !loading && variant == ExpressiveButtonVariant.Primary,
                cornerRadiusDp = cornerRadius,
                tint = colors.onPrimary,
                peakAlpha = 0.24f
            )
            .drawWithContent {
                drawContent()
                val p = burstProgress.value
                if (burstToken > 0 && p > 0f && p < 1f) {
                    val r = cornerRadius.toPx()
                    val clip = Path().apply {
                        addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r)))
                    }
                    clipPath(clip) {
                        drawCircle(
                            color = highlightColor.copy(alpha = (1f - p) * 0.34f),
                            radius = maxOf(size.width, size.height) * (0.15f + 0.65f * p),
                            center = center
                        )
                    }
                }
            }
            .then(
                if (description != null) {
                    Modifier.semantics {
                        contentDescription = description
                        role = Role.Button
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
                Spacer(Modifier.width(RockSpacing.xs))
            }
            content(iconNudge)
        }
    }
}

/**
 * Compact pill tonal button for inline row actions (e.g., "Allow", "Set up",
 * "Copy code") with bouncy corner morph and radial click burst.
 */
@Composable
fun ExpressiveInlinePillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: @Composable (() -> Unit)? = null,
    highlighted: Boolean = true,
    description: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val animate = motion.animatePress && !reduceMotion
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    var burstToken by remember { mutableIntStateOf(0) }
    val burstProgress = remember { Animatable(0f) }
    LaunchedEffect(burstToken) {
        if (burstToken == 0 || !animate) return@LaunchedEffect
        burstProgress.snapTo(0f)
        burstProgress.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
    }

    val cornerRadius by animateDpAsState(
        targetValue = if (pressed && animate) RockRadius.xs + 2.dp else 24.dp,
        animationSpec = if (pressed) RockMotion.pressIn(motion) else spring(dampingRatio = 0.52f, stiffness = 420f),
        label = "pillCornerMorph"
    )
    val morphedShape = RoundedCornerShape(cornerRadius)
    val bg by animateColorAsState(
        targetValue = if (highlighted) colors.primaryContainer else colors.surfaceContainerHighest,
        animationSpec = RockMotion.content(motion),
        label = "pillBg"
    )
    val fg = if (highlighted) colors.onPrimaryContainer else colors.onSurface

    Surface(
        onClick = {
            burstToken++
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            onClick()
        },
        interactionSource = interactionSource,
        shape = morphedShape,
        color = bg,
        contentColor = fg,
        border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = pressed || highlighted),
        modifier = modifier
            .heightIn(min = 48.dp)
            .rockPressScale(
                interactionSource = interactionSource,
                pressedScale = 0.915f,
                pressedAlpha = 0.88f,
                shape = morphedShape,
                highlightColor = colors.primary
            )
            .drawWithContent {
                drawContent()
                val p = burstProgress.value
                if (burstToken > 0 && p > 0f && p < 1f) {
                    val r = cornerRadius.toPx()
                    val clip = Path().apply {
                        addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r)))
                    }
                    clipPath(clip) {
                        drawCircle(
                            color = colors.primary.copy(alpha = (1f - p) * 0.30f),
                            radius = size.width * (0.20f + 0.72f * p),
                            center = center
                        )
                    }
                }
            }
            .then(
                if (description != null) {
                    Modifier.semantics {
                        contentDescription = description
                        role = Role.Button
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = RockSpacing.md,
                vertical = RockSpacing.xxs
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.xxs + 2.dp)
        ) {
            leadingIcon?.invoke()
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Tactile text action button (48 dp target) with subtle spring scale feedback.
 */
@Composable
fun ExpressiveTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    fontWeight: FontWeight = FontWeight.Medium,
    description: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(RockRadius.pill)

    Surface(
        onClick = {
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            onClick()
        },
        interactionSource = interactionSource,
        shape = shape,
        color = Color.Transparent,
        contentColor = color,
        modifier = modifier
            .heightIn(min = 48.dp)
            .rockPressScale(
                interactionSource = interactionSource,
                pressedScale = 0.93f,
                pressedAlpha = 0.78f,
                shape = shape,
                highlightColor = colors.primary
            )
            .then(
                if (description != null) {
                    Modifier.semantics {
                        contentDescription = description
                        role = Role.Button
                    }
                } else {
                    Modifier
                }
            )
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = RockSpacing.md, vertical = RockSpacing.xs)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = fontWeight,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Circular tonal icon button that morphs into a soft squircle with bouncy
 * spring pop on click.
 */
@Composable
fun ExpressiveIconButton(
    onClick: () -> Unit,
    description: String,
    modifier: Modifier = Modifier,
    icon: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val animate = motion.animatePress && !reduceMotion
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val corner by animateDpAsState(
        targetValue = if (pressed && animate) RockRadius.sm else 24.dp,
        animationSpec = if (pressed) RockMotion.pressIn(motion) else spring(dampingRatio = 0.50f, stiffness = 420f),
        label = "iconButtonMorph"
    )
    val shape = RoundedCornerShape(corner)

    Surface(
        onClick = {
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            onClick()
        },
        interactionSource = interactionSource,
        shape = shape,
        color = rockSurfaceColor(RockSurfaceRole.Elevated),
        border = expressiveLayerBorder(ExpressiveLayer.Elevated, highlighted = pressed),
        modifier = modifier
            .size(48.dp)
            .rockPressScale(
                interactionSource = interactionSource,
                pressedScale = 0.88f,
                pressedAlpha = 0.86f,
                shape = shape,
                highlightColor = colors.primary
            )
            .semantics {
                contentDescription = description
                role = Role.Button
            }
    ) {
        Box(contentAlignment = Alignment.Center) {
            icon()
        }
    }
}

/**
 * Connected Material 3 Expressive segmented row with 2027 animation physics:
 *  - Resting shape uses `RockRadius.lg` outer corners and `RockRadius.xs` inner
 *    corners so grouped items read as one cohesive module.
 *  - On press, all four corners morph toward `RockRadius.md`, the row bounces
 *    with spring compression, emits a radial click shockwave burst, and nudges
 *    its trailing indicator forward.
 *  - Ripple, clickability, enabled, role, selected and contentDescription live
 *    on the single outer `Surface` semantics node.
 */
@Composable
fun ExpressiveSegmentedRow(
    index: Int,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    selectedItem: Boolean = false,
    highlighted: Boolean = false,
    role: Role = Role.Button,
    description: String? = null,
    minHeight: Dp = 56.dp,
    contentPadding: PaddingValues = PaddingValues(horizontal = RockSpacing.md, vertical = RockSpacing.xs),
    containerColor: Color = rockSurfaceColor(RockSurfaceRole.Interactive),
    content: @Composable RowScope.(trailingNudgeDp: Dp) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val animate = motion.animatePress && !reduceMotion
    val haptics = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val effectivePressed = pressed && enabled

    var burstToken by remember { mutableIntStateOf(0) }
    val burstProgress = remember { Animatable(0f) }
    LaunchedEffect(burstToken) {
        if (burstToken == 0 || !animate) return@LaunchedEffect
        burstProgress.snapTo(0f)
        burstProgress.animateTo(1f, tween(durationMillis = 380, easing = FastOutSlowInEasing))
    }

    val restTop = if (count <= 1 || index == 0) RockRadius.lg else RockRadius.xs
    val restBottom = if (count <= 1 || index == count - 1) RockRadius.lg else RockRadius.xs
    val pressSpec = if (effectivePressed) {
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 1150f)
    } else {
        spring<Dp>(dampingRatio = 0.56f, stiffness = 420f)
    }

    val topRadius by animateDpAsState(
        targetValue = if (effectivePressed && animate) RockRadius.md else restTop,
        animationSpec = pressSpec,
        label = "segTopMorph"
    )
    val bottomRadius by animateDpAsState(
        targetValue = if (effectivePressed && animate) RockRadius.md else restBottom,
        animationSpec = pressSpec,
        label = "segBottomMorph"
    )
    val trailingNudge by animateDpAsState(
        targetValue = if (effectivePressed && animate) 5.dp else 0.dp,
        animationSpec = pressSpec,
        label = "segNudge"
    )
    val morphedShape = RoundedCornerShape(
        topStart = topRadius,
        topEnd = topRadius,
        bottomStart = bottomRadius,
        bottomEnd = bottomRadius
    )
    val rowAlpha = if (enabled) 1f else 0.54f
    val resolvedBg by animateColorAsState(
        targetValue = (if (selectedItem) colors.primaryContainer else containerColor)
            .let { it.copy(alpha = it.alpha * rowAlpha) },
        animationSpec = RockMotion.content(motion),
        label = "segBg"
    )

    Surface(
        onClick = {
            burstToken++
            runCatching { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
            onClick()
        },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = morphedShape,
        color = resolvedBg,
        border = expressiveLayerBorder(
            layer = if (selectedItem) ExpressiveLayer.Elevated else ExpressiveLayer.Item,
            highlighted = selectedItem || highlighted || effectivePressed
        ),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .rockPressScale(
                enabled = enabled,
                interactionSource = interactionSource,
                pressedScale = 0.968f,
                pressedAlpha = 0.94f,
                shape = morphedShape,
                highlightColor = colors.primary
            )
            .drawWithContent {
                drawContent()
                val p = burstProgress.value
                if (burstToken > 0 && p > 0f && p < 1f) {
                    val topR = topRadius.toPx()
                    val botR = bottomRadius.toPx()
                    val clip = Path().apply {
                        addRoundRect(
                            RoundRect(
                                left = 0f,
                                top = 0f,
                                right = size.width,
                                bottom = size.height,
                                topLeftCornerRadius = CornerRadius(topR, topR),
                                topRightCornerRadius = CornerRadius(topR, topR),
                                bottomRightCornerRadius = CornerRadius(botR, botR),
                                bottomLeftCornerRadius = CornerRadius(botR, botR)
                            )
                        )
                    }
                    clipPath(clip) {
                        drawCircle(
                            color = colors.primary.copy(alpha = (1f - p) * 0.22f),
                            radius = size.width * (0.14f + 0.72f * p),
                            center = center
                        )
                    }
                }
            }
            .semantics {
                if (description != null) contentDescription = description
                if (role == Role.RadioButton || selectedItem) selected = selectedItem
                this.role = role
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(contentPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm)
        ) {
            content(trailingNudge)
        }
    }
}

/**
 * Helper applying a subtle render-layer horizontal nudge (used by trailing
 * icons inside animated buttons and rows so they glide on press without
 * triggering layout passes).
 */
fun Modifier.pressNudgeX(nudgeDp: Dp): Modifier = graphicsLayer {
    translationX = nudgeDp.toPx()
}

/**
 * Subtle pop-in scale for badges, icons, and permission checkmarks.
 */
@Composable
fun ExpressivePopIcon(
    key: Any?,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val ambient = rememberExpressiveAmbientEnabled()
    val scale = remember(key) { Animatable(if (ambient) 0.55f else 1f) }
    LaunchedEffect(key, ambient) {
        if (!ambient) {
            scale.snapTo(1f)
            return@LaunchedEffect
        }
        scale.snapTo(0.55f)
        scale.animateTo(
            targetValue = 1f,
            animationSpec = spring(dampingRatio = 0.48f, stiffness = 420f)
        )
    }
    Box(
        modifier = modifier.graphicsLayer {
            val s = scale.value
            scaleX = s
            scaleY = s
        }
    ) {
        content()
    }
}
