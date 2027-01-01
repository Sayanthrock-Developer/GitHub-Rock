package com.sayanthrock.githubrock.ui.components

import android.content.res.Configuration
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.data.settings.DisplayBackgroundStyle
import com.sayanthrock.githubrock.data.settings.GlassBlur
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.RockMotion
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.LocalDisplayBackgroundStyle
import com.sayanthrock.githubrock.ui.theme.LocalGlassBlur
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlass
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlassBeta
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import com.sayanthrock.githubrock.ui.theme.RockShapes
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import com.sayanthrock.githubrock.ui.theme.rockSurfaceTokens

/**
 * GitHub Rock's primary content surface.
 *
 * The legacy GlassCard name is retained for source compatibility. Normally it
 * is a clean tonal surface; with the Liquid glass design style it becomes a
 * translucent glass surface with a diagonal sheen, a specular top edge and a
 * refractive border. A surface-coloured scrim sits under the sheen so text
 * keeps readable contrast however translucent the glass tokens get, and when
 * glass blur is off the surface falls back toward opaque instead of washing
 * out over busy backgrounds.
 *
 * [selected] lifts the card (brighter border, accent wash, deeper shadow,
 * full-width keyline) and is exposed to accessibility services; [enabled]
 * dims the card and disables its click. Clicks get the shared
 * [rockPressScale] bloom clipped to the card shape, and keyboard/TV focus
 * draws a clear primary ring in every mode.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    selected: Boolean = false,
    enabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit
) {
    val isTv = (LocalConfiguration.current.uiMode and Configuration.UI_MODE_TYPE_MASK) ==
        Configuration.UI_MODE_TYPE_TELEVISION
    val focused = remember { mutableStateOf(false) }
    val liquid = LocalLiquidGlass.current
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val shape = RoundedCornerShape(RockShapes.Card)
    val scheme = MaterialTheme.colorScheme

    val interactionModifier = if (onClick == null) {
        Modifier
    } else {
        Modifier
            .onFocusChanged { focused.value = it.isFocused }
            .focusable(enabled = enabled)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
    }

    val resolvedBorder = rockSurfaceBorder()
    val resolvedBorderColor = (resolvedBorder.brush as? SolidColor)?.value ?: scheme.outlineVariant
    val hasRestingBorder = resolvedBorder.width > 0.dp && resolvedBorderColor.alpha > 0.01f
    val borderColor by animateColorAsState(
        targetValue = when {
            onClick != null && focused.value -> scheme.primary
            selected -> scheme.primary.copy(alpha = 0.85f)
            else -> resolvedBorderColor
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else RockMotion.Fast),
        label = "glass card border",
    )
    val shadow by animateDpAsState(
        targetValue = when {
            liquid -> 0.dp
            selected -> 4.dp
            else -> 0.dp
        },
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else RockMotion.Standard),
        label = "glass card shadow",
    )

    // Translucent fallback: with blur off (or on a light background, where
    // white sheen disappears) raise the effective opacity toward the plain
    // surface colour so content never sits on a washed-out pane.
    val baseColor = rockSurfaceColor(RockSurfaceRole.Card)
    val cardColor = if (!liquid) {
        baseColor
    } else {
        val floor = when (LocalGlassBlur.current) {
            GlassBlur.Off -> 0.94f
            GlassBlur.Low -> 0.86f
            GlassBlur.Medium -> 0.78f
            GlassBlur.High -> 0.72f
        }
        baseColor.copy(alpha = maxOf(baseColor.alpha, floor))
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(interactionModifier)
            .then(if (selected) Modifier.semantics { this.selected = true } else Modifier)
            .graphicsLayer { alpha = if (enabled) 1f else 0.55f }
            .rockPressScale(enabled = onClick != null && enabled, shape = shape),
        shape = shape,
        color = cardColor,
        border = when {
            onClick != null && focused.value -> BorderStroke(if (isTv) 3.dp else 2.dp, borderColor)
            selected -> BorderStroke(1.5.dp, borderColor)
            liquid -> BorderStroke(1.2.dp, borderColor)
            hasRestingBorder -> BorderStroke(1.dp, borderColor)
            else -> null
        },
        tonalElevation = rockSurfaceTokens(RockSurfaceRole.Card).elevation,
        shadowElevation = shadow
    ) {
        Box(
            modifier = Modifier
                .clip(shape)
                // Contrast scrim: pulls the translucent pane back toward the
                // surface colour under the text, strongest in Liquid mode.
                .background(
                    scheme.surface.copy(
                        alpha = when {
                            selected -> 0.22f
                            liquid -> 0.16f
                            else -> 0f
                        }
                    )
                )
                .background(
                    // Rock 2.0 card wash: a soft accent-to-tertiary diagonal
                    // tint on every card, in every theme. Gradient only,
                    // never per-item blur, so lists stay smooth.
                    Brush.linearGradient(
                        colors = listOf(
                            scheme.primary.copy(alpha = if (selected) 0.11f else 0.05f),
                            Color.Transparent,
                            scheme.tertiary.copy(alpha = if (selected) 0.08f else 0.035f)
                        )
                    )
                )
                .then(
                    if (liquid) {
                        // Diagonal sheen: bright top-left highlight fading to a soft
                        // tint, giving the liquid-glass refraction feel without blur.
                        Modifier.background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = sheenAlpha()),
                                    scheme.primary.copy(alpha = sheenAlpha() * 0.45f),
                                    Color.Transparent,
                                    scheme.tertiary.copy(alpha = sheenAlpha() * 0.4f)
                                )
                            )
                        )
                    } else Modifier
                )
                .liquidGlassSpecular(shape = shape, selected = selected)
                .padding(contentPadding)
        ) {
            // Accent keyline along the top edge of every card; full width and
            // brighter when selected.
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(if (selected) 0.92f else 0.42f)
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                scheme.primary.copy(alpha = if (selected) 0.9f else 0.6f),
                                scheme.tertiary.copy(alpha = if (selected) 0.8f else 0.55f),
                                Color.Transparent
                            )
                        ),
                        RoundedCornerShape(50)
                    )
            )
            content()
        }
    }
}

/**
 * Liquid-glass specular edge for any rounded surface: a bright refractive
 * stroke (white at the top, fading through transparent to an accent tint at
 * the bottom), a soft top-edge highlight and a corner glow. Pure draw-phase
 * work with static brushes — no blur, no recomposition — so it is safe on
 * list items. Outside Liquid mode it degrades to a faint accent edge.
 */
@Composable
fun Modifier.liquidGlassSpecular(shape: Shape, selected: Boolean = false): Modifier {
    val liquid = LocalLiquidGlass.current
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val strength = when {
        selected && liquid -> 1f
        liquid -> 0.8f
        selected -> 0.45f
        else -> 0.22f
    }
    // White specular reads on dark glass; on light glass a surface-tinted
    // highlight keeps the edge visible without blowing out contrast.
    val specular = if (dark) Color.White else scheme.surfaceContainerHighest
    val tiltState = com.sayanthrock.githubrock.ui.motion.LocalTiltSpecular.current
    return this.drawWithCache {
        val edgeBrush = Brush.verticalGradient(
            colors = listOf(
                specular.copy(alpha = 0.58f * strength),
                specular.copy(alpha = 0.12f * strength),
                Color.Transparent,
                scheme.primary.copy(alpha = 0.30f * strength),
            )
        )
        val topGlow = Brush.verticalGradient(
            colors = listOf(
                specular.copy(alpha = 0.15f * strength),
                Color.Transparent,
            )
        )
        val outline = shape.createOutline(size, layoutDirection, this)
        val clip = Path().apply {
            when (outline) {
                is Outline.Rounded -> addRoundRect(outline.roundRect)
                is Outline.Rectangle -> addRect(outline.rect)
                is Outline.Generic -> addPath(outline.path)
            }
        }
        val bloomCenter = Offset(
            size.width * (0.5f + tiltState.x * 0.44f).coerceIn(0.02f, 0.98f),
            size.height * (0.14f + tiltState.y * 0.28f).coerceIn(0f, 0.65f),
        )
        val bloomRadius = size.minDimension * 0.95f
        val bloomBrush = if (bloomRadius > 0f) {
            Brush.radialGradient(
                colors = listOf(
                    specular.copy(alpha = (if (liquid) 0.26f else 0.16f) * strength),
                    scheme.primary.copy(alpha = (if (liquid) 0.08f else 0.04f) * strength),
                    Color.Transparent,
                ),
                center = bloomCenter,
                radius = bloomRadius,
            )
        } else {
            null
        }
        // Refractive edge stroke, inset half its width so it sits on the rim.
        val strokeWidth = if (liquid) 1.4.dp.toPx() else 1.dp.toPx()
        val strokeStyle = Stroke(width = strokeWidth)
        val insetTopLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
        val insetSize = androidx.compose.ui.geometry.Size(
            (size.width - strokeWidth).coerceAtLeast(0f),
            (size.height - strokeWidth).coerceAtLeast(0f),
        )
        onDrawWithContent {
            drawContent()
            if (size.width <= 0f || size.height <= 0f) return@onDrawWithContent
            clipPath(clip) {
                // Top-edge light falloff.
                drawRect(brush = topGlow, size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.24f))
                // Tilt-reactive specular bloom gliding across the glass pane.
                if (bloomBrush != null) {
                    drawCircle(
                        brush = bloomBrush,
                        radius = bloomRadius,
                        center = bloomCenter,
                    )
                }
            }
            when (outline) {
                is Outline.Rounded -> drawRoundRect(
                    brush = edgeBrush,
                    topLeft = insetTopLeft,
                    size = insetSize,
                    cornerRadius = outline.roundRect.topLeftCornerRadius,
                    style = strokeStyle,
                )
                is Outline.Rectangle -> drawRect(
                    brush = edgeBrush,
                    topLeft = insetTopLeft,
                    size = insetSize,
                    style = strokeStyle,
                )
                is Outline.Generic -> drawPath(path = outline.path, brush = edgeBrush, style = strokeStyle)
            }
        }
    }
}

/** Applies the standard Rock background used by every screen. */
@Composable
fun Modifier.rockBackground(): Modifier {
    val liquid = LocalLiquidGlass.current
    val style = LocalDisplayBackgroundStyle.current
    if (style == DisplayBackgroundStyle.Plain || (!liquid && style == DisplayBackgroundStyle.Auto)) {
        return this
    }
    val scheme = MaterialTheme.colorScheme
    return this.background(
        Brush.linearGradient(
            colors = listOf(
                scheme.background,
                scheme.primary.copy(alpha = if (liquid) 0.14f else 0.10f),
                scheme.background,
                scheme.tertiary.copy(alpha = if (liquid) 0.08f else 0.04f),
                scheme.background
            )
        )
    )
}

@Composable
private fun sheenAlpha(): Float {
    val betaBoost = if (LocalLiquidGlassBeta.current) 0.05f else 0f
    // On light backgrounds white sheen is invisible; keep a floor of accent
    // tint instead by not dropping below the Low step.
    val lightFloor = if (MaterialTheme.colorScheme.background.luminance() >= 0.5f) 0.04f else 0f
    return when (LocalGlassBlur.current) {
        GlassBlur.Off -> 0.05f
        GlassBlur.Low -> 0.11f
        GlassBlur.Medium -> 0.16f
        GlassBlur.High -> 0.22f
    } + betaBoost + lightFloor
}
