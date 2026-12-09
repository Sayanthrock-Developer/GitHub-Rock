package com.sayanthrock.githubrock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.data.settings.GlassBlur
import com.sayanthrock.githubrock.data.settings.RockShapePreset
import com.sayanthrock.githubrock.data.settings.RockSurfaceStyle

/**
 * Rock Adaptive is the single visual contract for GitHub Rock.
 *
 * Screens choose semantic roles; they do not choose their own surface treatment.
 * Theme, surface and shape preferences are resolved here so the whole app changes
 * together instead of accumulating screen-specific styling.
 */
data class RockSurfaceTokens(
    val opacity: Float,
    val borderAlpha: Float,
    val elevation: Dp,
    val blur: Dp,
    val contrast: Float,
    val backgroundDepth: Float
)

val LocalRockSurfaceStyle = staticCompositionLocalOf { RockSurfaceStyle.Adaptive }
/** True when the Liquid glass design style is selected: app-wide visible glass. */
val LocalLiquidGlass = staticCompositionLocalOf { false }
val LocalLiquidGlassBeta = staticCompositionLocalOf { false }
val LocalGlassBlur = staticCompositionLocalOf { GlassBlur.Medium }
val LocalDisplayBackgroundStyle = staticCompositionLocalOf { DisplayBackgroundStyle.Auto }
val LocalGlowAnimated = staticCompositionLocalOf { false }
val LocalRockShapeScale = staticCompositionLocalOf { RockShapePreset.Rounded.scale }
val LocalRockSurfaceCustomization = staticCompositionLocalOf {
    RockSurfaceTokens(
        opacity = 1f,
        borderAlpha = 0.38f,
        elevation = 2.dp,
        blur = 0.dp,
        contrast = 1f,
        backgroundDepth = 0.08f
    )
}

private fun resolvedSurfaceStyle(style: RockSurfaceStyle, dark: Boolean): RockSurfaceStyle =
    when (style) {
        RockSurfaceStyle.Adaptive -> if (dark) RockSurfaceStyle.Soft else RockSurfaceStyle.Solid
        else -> style
    }

/**
 * Resolves one semantic surface role into a stable token set.
 *
 * Blur is a simulated glass treatment (translucency, sheen and background
 * softness), never per-item real-time blur, so lists stay smooth.
 */
@Composable
fun rockSurfaceTokens(role: RockSurfaceRole): RockSurfaceTokens {
    val background = MaterialTheme.colorScheme.background
    val dark = (background.red * 0.2126f + background.green * 0.7152f + background.blue * 0.0722f) < 0.5f
    val style = resolvedSurfaceStyle(LocalRockSurfaceStyle.current, dark)

    val base = when (style) {
        RockSurfaceStyle.Solid -> when (role) {
            RockSurfaceRole.Background -> RockSurfaceTokens(1f, 0f, 0.dp, 0.dp, 1f, 0f)
            RockSurfaceRole.Card -> RockSurfaceTokens(1f, 0.32f, 0.dp, 0.dp, 1f, 0.02f)
            RockSurfaceRole.Elevated -> RockSurfaceTokens(1f, 0.38f, 3.dp, 0.dp, 1f, 0.03f)
            RockSurfaceRole.Interactive -> RockSurfaceTokens(1f, 0.42f, 1.dp, 0.dp, 1f, 0.04f)
            RockSurfaceRole.Selected -> RockSurfaceTokens(1f, 0.50f, 1.dp, 0.dp, 1f, 0.06f)
            RockSurfaceRole.Navigation -> RockSurfaceTokens(1f, 0.44f, 2.dp, 0.dp, 1f, 0.04f)
            RockSurfaceRole.Sheet -> RockSurfaceTokens(1f, 0.44f, 4.dp, 0.dp, 1f, 0.05f)
            RockSurfaceRole.Code -> RockSurfaceTokens(1f, 0.28f, 0.dp, 0.dp, 1f, 0.02f)
        }

        RockSurfaceStyle.Soft -> when (role) {
            RockSurfaceRole.Background -> RockSurfaceTokens(1f, 0f, 0.dp, 0.dp, 1f, 0.05f)
            RockSurfaceRole.Card -> RockSurfaceTokens(0.98f, 0.36f, 1.dp, 0.dp, 1f, 0.08f)
            RockSurfaceRole.Elevated -> RockSurfaceTokens(0.99f, 0.42f, 4.dp, 0.dp, 1f, 0.10f)
            RockSurfaceRole.Interactive -> RockSurfaceTokens(0.98f, 0.46f, 2.dp, 0.dp, 1f, 0.10f)
            RockSurfaceRole.Selected -> RockSurfaceTokens(0.99f, 0.52f, 2.dp, 0.dp, 1f, 0.12f)
            RockSurfaceRole.Navigation -> RockSurfaceTokens(0.97f, 0.46f, 3.dp, 0.dp, 1f, 0.10f)
            RockSurfaceRole.Sheet -> RockSurfaceTokens(0.99f, 0.48f, 5.dp, 0.dp, 1f, 0.12f)
            RockSurfaceRole.Code -> RockSurfaceTokens(0.98f, 0.30f, 0.dp, 0.dp, 1f, 0.06f)
        }

        RockSurfaceStyle.Glass -> when (role) {
            RockSurfaceRole.Background -> RockSurfaceTokens(1f, 0f, 0.dp, 0.dp, 1f, 0.08f)
            RockSurfaceRole.Card -> RockSurfaceTokens(0.90f, 0.44f, 1.dp, 0.dp, 1f, 0.12f)
            RockSurfaceRole.Elevated -> RockSurfaceTokens(0.94f, 0.50f, 4.dp, 0.dp, 1f, 0.15f)
            RockSurfaceRole.Interactive -> RockSurfaceTokens(0.92f, 0.52f, 2.dp, 0.dp, 1f, 0.14f)
            RockSurfaceRole.Selected -> RockSurfaceTokens(0.96f, 0.58f, 2.dp, 0.dp, 1f, 0.16f)
            RockSurfaceRole.Navigation -> RockSurfaceTokens(0.90f, 0.54f, 3.dp, 0.dp, 1f, 0.14f)
            RockSurfaceRole.Sheet -> RockSurfaceTokens(0.95f, 0.54f, 5.dp, 0.dp, 1f, 0.16f)
            RockSurfaceRole.Code -> RockSurfaceTokens(0.88f, 0.36f, 0.dp, 0.dp, 1f, 0.10f)
        }

        RockSurfaceStyle.Frosted -> when (role) {
            RockSurfaceRole.Background -> RockSurfaceTokens(1f, 0f, 0.dp, 0.dp, 1.02f, 0.10f)
            RockSurfaceRole.Card -> RockSurfaceTokens(0.94f, 0.48f, 2.dp, 0.dp, 1.02f, 0.14f)
            RockSurfaceRole.Elevated -> RockSurfaceTokens(0.97f, 0.56f, 5.dp, 0.dp, 1.02f, 0.18f)
            RockSurfaceRole.Interactive -> RockSurfaceTokens(0.95f, 0.58f, 2.dp, 0.dp, 1.02f, 0.16f)
            RockSurfaceRole.Selected -> RockSurfaceTokens(0.98f, 0.62f, 2.dp, 0.dp, 1.02f, 0.20f)
            RockSurfaceRole.Navigation -> RockSurfaceTokens(0.94f, 0.60f, 4.dp, 0.dp, 1.02f, 0.18f)
            RockSurfaceRole.Sheet -> RockSurfaceTokens(0.97f, 0.60f, 6.dp, 0.dp, 1.02f, 0.20f)
            RockSurfaceRole.Code -> RockSurfaceTokens(0.92f, 0.40f, 0.dp, 0.dp, 1.02f, 0.12f)
        }

        RockSurfaceStyle.Adaptive -> error("Adaptive must resolve before token selection")
    }

    val customization = LocalRockSurfaceCustomization.current
    val blur = LocalGlassBlur.current
    if (LocalLiquidGlass.current) {
        // Liquid glass must be clearly visible app-wide, not a near-opaque tint:
        // translucent surfaces over the themed gradient/glow background, bright
        // refractive borders and soft depth. No real-time blur is used, so lists
        // stay smooth; readability is kept by the alpha floor per role.
        val glass = liquidGlassSurfaceTokens(role, LocalLiquidGlassBeta.current)
        return glass.copy(
            opacity = (glass.opacity * customization.opacity + glassBlurOpacityDelta(blur)).coerceIn(0.62f, 1f),
            blur = glassBlurDp(blur),
            borderAlpha = maxOf(glass.borderAlpha * customization.borderAlpha, 0.75f).coerceIn(0f, 1f),
            contrast = customization.contrast,
            backgroundDepth = customization.backgroundDepth
        )
    }
    return base.copy(
        opacity = (base.opacity * customization.opacity + glassBlurOpacityDelta(blur) / 2f).coerceIn(0.62f, 1f),
        borderAlpha = (base.borderAlpha * customization.borderAlpha).coerceIn(0f, 1f),
        elevation = customization.elevation,
        blur = glassBlurDp(blur),
        contrast = customization.contrast,
        backgroundDepth = customization.backgroundDepth
    )
}

/**
 * Visible liquid-glass surface tokens per role. Pure and unit-testable.
 * Alpha is low enough for the background gradient/glows to show through
 * (the blur/glass look) while staying readable over that background.
 */
internal fun glassBlurOpacityDelta(blur: GlassBlur): Float = when (blur) {
    GlassBlur.Off -> 0.18f
    GlassBlur.Low -> 0.08f
    GlassBlur.Medium -> 0f
    GlassBlur.High -> -0.06f
}

internal fun glassBlurDp(blur: GlassBlur): Dp = when (blur) {
    GlassBlur.Off -> 0.dp
    GlassBlur.Low -> 6.dp
    GlassBlur.Medium -> 12.dp
    GlassBlur.High -> 20.dp
}

internal fun liquidGlassSurfaceTokens(role: RockSurfaceRole, beta: Boolean = false): RockSurfaceTokens {
    val base = when (role) {
    RockSurfaceRole.Background -> RockSurfaceTokens(1f, 0f, 0.dp, 0.dp, 1f, 0.16f)
    RockSurfaceRole.Card -> RockSurfaceTokens(0.72f, 0.85f, 2.dp, 0.dp, 1f, 0.16f)
    RockSurfaceRole.Elevated -> RockSurfaceTokens(0.80f, 0.90f, 5.dp, 0.dp, 1f, 0.18f)
    RockSurfaceRole.Interactive -> RockSurfaceTokens(0.76f, 0.92f, 3.dp, 0.dp, 1f, 0.18f)
    RockSurfaceRole.Selected -> RockSurfaceTokens(0.88f, 1f, 3.dp, 0.dp, 1f, 0.20f)
    RockSurfaceRole.Navigation -> RockSurfaceTokens(0.74f, 0.95f, 6.dp, 0.dp, 1f, 0.18f)
    RockSurfaceRole.Sheet -> RockSurfaceTokens(0.86f, 0.92f, 8.dp, 0.dp, 1f, 0.20f)
    RockSurfaceRole.Code -> RockSurfaceTokens(0.88f, 0.70f, 0.dp, 0.dp, 1f, 0.14f)
    }
    return if (!beta || role == RockSurfaceRole.Background) base else base.copy(
        opacity = (base.opacity - 0.05f).coerceAtLeast(0.64f),
        borderAlpha = (base.borderAlpha + 0.05f).coerceAtMost(1f),
        backgroundDepth = base.backgroundDepth + 0.04f
    )
}
