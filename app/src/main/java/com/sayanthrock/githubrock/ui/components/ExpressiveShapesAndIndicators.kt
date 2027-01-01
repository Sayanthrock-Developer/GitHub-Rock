package com.sayanthrock.githubrock.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.ui.motion.tiltGlassHighlight
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSurfaceRole
import com.sayanthrock.githubrock.ui.theme.rockSurfaceBorder
import com.sayanthrock.githubrock.ui.theme.rockSurfaceColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 2027 Material 3 Expressive organic shape primitives.
 * Pure Compose geometry so badges, avatars, and hero icons adopt scalloped,
 * clover, and arch silhouettes with zero external asset overhead.
 */
enum class M3OrganicStyle(val lobes: Int, val depthFraction: Float, val rotationOffsetRad: Double) {
    Cookie8(lobes = 8, depthFraction = 0.085f, rotationOffsetRad = 0.0),
    Clover4(lobes = 4, depthFraction = 0.14f, rotationOffsetRad = PI / 4.0),
    SoftStar6(lobes = 6, depthFraction = 0.11f, rotationOffsetRad = 0.0),
}

class M3OrganicShape(
    private val style: M3OrganicStyle = M3OrganicStyle.Cookie8
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val path = Path()
        val cx = size.width / 2f
        val cy = size.height / 2f
        val baseRadius = minOf(cx, cy) * (1f - style.depthFraction)
        val amp = minOf(cx, cy) * style.depthFraction
        val steps = 72
        for (i in 0..steps) {
            val angle = (i.toDouble() / steps.toDouble()) * 2.0 * PI
            val wave = cos(style.lobes * (angle + style.rotationOffsetRad))
            val r = baseRadius + amp * wave.toFloat()
            val x = cx + (r * cos(angle)).toFloat()
            val y = cy + (r * sin(angle)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return Outline.Generic(path)
    }
}

/**
 * Computes Material 3 Expressive segmented group card corners:
 * generous 28.dp outer corners at list boundaries and crisp 6.dp inner corners
 * between stacked sibling cards.
 */
fun m3GroupedItemShape(
    index: Int,
    count: Int,
    outerRadius: Dp = RockRadius.lg,
    innerRadius: Dp = 6.dp
): RoundedCornerShape = when {
    count <= 1 -> RoundedCornerShape(outerRadius)
    index <= 0 -> RoundedCornerShape(
        topStart = outerRadius,
        topEnd = outerRadius,
        bottomStart = innerRadius,
        bottomEnd = innerRadius
    )
    index >= count - 1 -> RoundedCornerShape(
        topStart = innerRadius,
        topEnd = innerRadius,
        bottomStart = outerRadius,
        bottomEnd = outerRadius
    )
    else -> RoundedCornerShape(innerRadius)
}

/**
 * Borderless tonal container for 2027 Material 3 Expressive grouped lists.
 * Falls back cleanly to a subtle border when Liquid Glass or GitHub Primer
 * requires visible outlines.
 */
@Composable
fun M3ExpressiveGroupedCard(
    index: Int,
    count: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = rockSurfaceColor(RockSurfaceRole.Card),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = m3GroupedItemShape(index, count)
    val border = rockSurfaceBorder(RockSurfaceRole.Card)
    val resolvedBorder = if (border.width > 0.dp) border else null
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier.fillMaxWidth().tiltGlassHighlight(enabled = true),
            shape = shape,
            color = containerColor,
            border = resolvedBorder
        ) {
            Box(content = content)
        }
    } else {
        Surface(
            modifier = modifier.fillMaxWidth().tiltGlassHighlight(enabled = true),
            shape = shape,
            color = containerColor,
            border = resolvedBorder
        ) {
            Box(content = content)
        }
    }
}

/** Organic tonal badge container for avatars, featured icons, and KPI highlights. */
@Composable
fun M3ExpressiveOrganicBadge(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    style: M3OrganicStyle = M3OrganicStyle.Cookie8,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = M3OrganicShape(style)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center,
        content = content
    )
}

/**
 * Signature 2027 Material 3 Expressive sinusoidal wavy progress indicator.
 * Renders an animated undulating active track and rounded resting track,
 * flattening gracefully when Reduce Motion is enabled.
 */
@Composable
fun M3ExpressiveWavyProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    activeColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    strokeWidth: Dp = 4.dp,
    waveAmplitude: Dp = 3.dp,
    wavelength: Dp = 20.dp
) {
    val reduceMotion = LocalReduceMotion.current
    val safeProgress = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
    val infinite = rememberInfiniteTransition(label = "m3 wavy progress")
    val phase by if (reduceMotion || safeProgress <= 0f || safeProgress >= 1f) {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(tween(1000)),
            label = "m3 static phase"
        )
    } else {
        infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "m3 wave phase"
        )
    }

    Canvas(modifier = modifier.fillMaxWidth().height(strokeWidth + waveAmplitude * 2)) {
        val strokePx = strokeWidth.toPx()
        val ampPx = if (reduceMotion || safeProgress >= 0.999f) 0f else waveAmplitude.toPx()
        val wavePx = wavelength.toPx().coerceAtLeast(10f)
        val centerY = size.height / 2f
        val activeEnd = size.width * safeProgress
        val gapPx = if (safeProgress in 0.01f..0.99f) strokePx * 1.8f else 0f

        // Resting flat track on the remaining portion
        val trackStart = (activeEnd + gapPx).coerceAtMost(size.width)
        if (trackStart < size.width) {
            drawLine(
                color = trackColor,
                start = Offset(trackStart, centerY),
                end = Offset(size.width, centerY),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
        }

        // Active undulating sinusoidal wave track
        if (activeEnd > 1f) {
            val path = Path()
            val stepPx = 3f
            var x = 0f
            var first = true
            while (x <= activeEnd) {
                val y = centerY + sin((x / wavePx) * 2.0 * PI + phase).toFloat() * ampPx
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += stepPx
            }
            val endY = centerY + sin((activeEnd / wavePx) * 2.0 * PI + phase).toFloat() * ampPx
            path.lineTo(activeEnd, endY)
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }
    }
}
