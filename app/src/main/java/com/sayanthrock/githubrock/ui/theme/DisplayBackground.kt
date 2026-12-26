package com.sayanthrock.githubrock.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.data.settings.GlassBlur
import kotlin.math.sin

internal fun resolvedDisplayBackgroundStyle(
    style: DisplayBackgroundStyle,
    liquidGlass: Boolean
): DisplayBackgroundStyle = when (style) {
    DisplayBackgroundStyle.Auto ->
        if (liquidGlass) DisplayBackgroundStyle.GlassCanvas else DisplayBackgroundStyle.Plain
    else -> style
}

/**
 * App-wide display background. Glow and glass-canvas treatments are static
 * radial gradients (one root canvas, no per-item blur), so they stay smooth.
 * Animated glow only reads the phase inside the draw phase so the root tree
 * never recomposes each frame.
 */
@Composable
fun RockDisplayBackground(
    style: DisplayBackgroundStyle,
    glowAnimated: Boolean,
    reduceMotion: Boolean,
    liquidGlass: Boolean,
    liquidGlassBeta: Boolean,
    blur: GlassBlur,
    darkTheme: Boolean,
    content: @Composable () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val resolved = resolvedDisplayBackgroundStyle(style, liquidGlass)
    val animate = glowAnimated && !reduceMotion &&
        (resolved == DisplayBackgroundStyle.Glow || resolved == DisplayBackgroundStyle.GlassCanvas)
    val phaseState: State<Float>? = if (animate) {
        val transition = rememberInfiniteTransition(label = "glowAnimated")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 18_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "glowPhase"
        )
    } else {
        null
    }
    val blurBoost = when (blur) {
        GlassBlur.Off -> 0.55f
        GlassBlur.Low -> 0.8f
        GlassBlur.Medium -> 1f
        GlassBlur.High -> 1.25f
    }
    val radiusScale = when (blur) {
        GlassBlur.Off -> 0.7f
        GlassBlur.Low -> 0.85f
        GlassBlur.Medium -> 1f
        GlassBlur.High -> 1.15f
    }
    val betaBoost = if (liquidGlassBeta) 1.18f else 1f
    val baseGlowAlpha = (if (darkTheme) 0.36f else 0.28f) * blurBoost * betaBoost
    val showGradient = resolved == DisplayBackgroundStyle.Gradient ||
        resolved == DisplayBackgroundStyle.GlassCanvas
    val showGlow = resolved == DisplayBackgroundStyle.Glow ||
        resolved == DisplayBackgroundStyle.GlassCanvas
    val bgOpaque = remember(colors.background) { colors.background.copy(alpha = 1f) }
    val gradientBrush = remember(showGradient, colors.background, colors.primary, colors.tertiary, darkTheme, betaBoost) {
        if (showGradient) {
            Brush.verticalGradient(
                colors = listOf(
                    colors.background.copy(alpha = 1f),
                    colors.primary.copy(alpha = (if (darkTheme) 0.22f else 0.16f) * betaBoost),
                    colors.background.copy(alpha = 1f),
                    colors.tertiary.copy(alpha = (if (darkTheme) 0.18f else 0.12f) * betaBoost)
                )
            )
        } else {
            null
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(bgOpaque)
            .then(if (gradientBrush != null) Modifier.background(gradientBrush) else Modifier)
            .drawBehind {
                if (!showGlow) return@drawBehind
                val phase = phaseState?.value ?: 0f
                val drift = sin(phase * Math.PI.toFloat()) * 0.045f
                val pulse = 1f + sin(phase * Math.PI.toFloat() * 2f) * 0.12f
                val glowAlpha = (baseGlowAlpha * pulse).coerceIn(0f, 0.54f)
                fun glow(color: Color, x: Float, y: Float, radius: Float, alpha: Float) {
                    val center = Offset(size.width * x, size.height * y)
                    val r = (size.minDimension * radius * radiusScale).coerceAtLeast(1f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(color.copy(alpha = alpha), Color.Transparent),
                            center = center,
                            radius = r
                        ),
                        radius = r,
                        center = center
                    )
                }
                glow(colors.secondary, 0.12f + drift, 0.08f, 0.85f, glowAlpha)
                glow(colors.tertiary, 0.92f - drift, 0.30f + drift / 2f, 0.80f, glowAlpha * 0.9f)
                glow(colors.primary, 0.55f + drift / 2f, 0.96f, 0.90f, glowAlpha * 0.85f)
            }
    ) { content() }
}

/**
 * Alpha for screen/scaffold/header backgrounds. Translucent enough for the
 * root glow/gradient/glass canvas to show through every screen, while the
 * root canvas itself stays opaque and text contrast is validated in theme.
 */
internal fun displayBackgroundAlpha(
    style: DisplayBackgroundStyle,
    liquidGlass: Boolean,
    liquidGlassBeta: Boolean,
    blur: GlassBlur
): Float {
    val resolved = resolvedDisplayBackgroundStyle(style, liquidGlass)
    if (resolved == DisplayBackgroundStyle.Plain) return 1f
    val base = when (blur) {
        GlassBlur.Off -> 0.92f
        GlassBlur.Low -> 0.84f
        GlassBlur.Medium -> 0.76f
        GlassBlur.High -> 0.68f
    }
    return (base - if (liquidGlassBeta) 0.06f else 0f).coerceIn(0.62f, 1f)
}

/** Surface alpha multiplier for cards, sheets, dialogs and navigation. */
internal fun glassSurfaceAlphaFactor(blur: GlassBlur, liquidGlassBeta: Boolean): Float {
    val blurFactor = when (blur) {
        GlassBlur.Off -> 1.18f
        GlassBlur.Low -> 1.08f
        GlassBlur.Medium -> 1f
        GlassBlur.High -> 0.92f
    }
    return blurFactor * if (liquidGlassBeta) 0.94f else 1f
}
