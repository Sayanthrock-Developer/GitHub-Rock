package com.sayanthrock.githubrock.ui.components

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.ui.theme.LocalLoadingStyle
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import kotlin.math.cos
import kotlin.math.sin

/** Consistent loader used by production screens and the customization preview. */
@Composable
fun AppLoadingIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    compact: Boolean = false,
    style: LoadingStyle = LocalLoadingStyle.current,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val normalizedProgress = progress?.coerceIn(0f, 1f)
    val height = if (compact) 32.dp else 44.dp
    val loadingSemantics = Modifier.clearAndSetSemantics {
        progressBarRangeInfo = normalizedProgress?.let {
            ProgressBarRangeInfo(current = it, range = 0f..1f)
        } ?: ProgressBarRangeInfo.Indeterminate
        stateDescription = normalizedProgress?.let {
            "${(it * 100).toInt()} percent loaded"
        } ?: "Loading"
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .then(loadingSemantics),
        contentAlignment = Alignment.Center
    ) {
        when (style) {
            LoadingStyle.Spinner -> {
                if (reduceMotion || normalizedProgress != null) {
                    CircularProgressIndicator(
                        progress = { normalizedProgress ?: .72f },
                        modifier = Modifier.size(if (compact) 22.dp else 30.dp),
                        strokeWidth = if (compact) 2.dp else 3.dp
                    )
                } else {
                    CircularProgressIndicator(
                        modifier = Modifier.size(if (compact) 22.dp else 30.dp),
                        strokeWidth = if (compact) 2.dp else 3.dp
                    )
                }
            }

            LoadingStyle.Linear -> {
                if (reduceMotion || normalizedProgress != null) {
                    LinearProgressIndicator(
                        progress = { normalizedProgress ?: .45f },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            LoadingStyle.Pulse -> {
                if (reduceMotion) {
                    PulseDot(compact = compact, scale = 1f, alpha = 1f)
                } else {
                    val transition = rememberInfiniteTransition(label = "app-loading-pulse")
                    val pulse by transition.animateFloat(
                        initialValue = .72f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 700),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "app-loading-pulse-scale"
                    )
                    val alpha by transition.animateFloat(
                        initialValue = 0.5f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 700),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "app-loading-pulse-alpha"
                    )
                    PulseDot(compact = compact, scale = pulse, alpha = alpha)
                }
            }

            LoadingStyle.Skeleton -> {
                SkeletonLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.Liquid -> {
                LiquidLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.Orbit -> {
                OrbitLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.Shimmer -> {
                ShimmerLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.Morph -> {
                MorphLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.RockRing -> {
                RockRingLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.AuroraWave -> {
                AuroraWaveLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.CometTrail -> {
                CometTrailLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.Ripple -> {
                RippleLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.Helix -> {
                HelixLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.Prism -> {
                PrismLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.SignatureDots -> {
                SignatureDotsLoader(compact = compact, reduceMotion = reduceMotion)
            }

            LoadingStyle.WaveRing -> {
                WaveRingLoader(compact = compact, reduceMotion = reduceMotion)
            }
            LoadingStyle.FinishRing -> FinishRingLoader(compact, reduceMotion)
            LoadingStyle.LeapfrogDots -> LeapfrogDotsLoader(compact, reduceMotion)
            LoadingStyle.InchwormBar -> InchwormBarLoader(compact, reduceMotion)
            LoadingStyle.SkeletonReveal -> SkeletonRevealLoader(compact, reduceMotion)
        }
    }
}


/**
 * Repository-specific loading surface. It keeps the repository context visible while
 * GitHub operations are in flight and never invents progress.
 */
@Composable
fun RepositoryOperationLoader(
    modifier: Modifier = Modifier,
    label: String = "Loading repository",
    compact: Boolean = false,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val size = if (compact) 44.dp else 56.dp
    val iconSize = if (compact) 20.dp else 26.dp
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(if (compact) 18.dp else 22.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = .42f)
        )
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 16.dp,
                vertical = if (compact) 10.dp else 12.dp
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(size),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.size(size),
                    shape = RoundedCornerShape(if (compact) 14.dp else 18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = .10f)
                ) {}
                Icon(
                    imageVector = Icons.Default.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(iconSize),
                    tint = MaterialTheme.colorScheme.primary
                )
                if (!reduceMotion) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(size - 2.dp),
                        strokeWidth = if (compact) 2.dp else 2.5.dp
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                androidx.compose.material3.Text(
                    label,
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold
                )
                androidx.compose.material3.Text(
                    tr("Syncing with GitHub"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun RepositoryOperationSkeleton(modifier: Modifier = Modifier, reduceMotion: Boolean = LocalReduceMotion.current) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .28f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = .32f)
        )
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AppLoadingIndicator(
                modifier = Modifier.fillMaxWidth(),
                compact = true,
                style = LoadingStyle.Skeleton,
                reduceMotion = reduceMotion
            )
            AppLoadingIndicator(
                modifier = Modifier.fillMaxWidth(),
                compact = true,
                style = LoadingStyle.Skeleton,
                reduceMotion = reduceMotion
            )
            AppLoadingIndicator(
                modifier = Modifier.fillMaxWidth(0.62f),
                compact = true,
                style = LoadingStyle.Skeleton,
                reduceMotion = reduceMotion
            )
        }
    }
}

/** Compatibility overload for callers using style and reduce-motion as the leading arguments. */
@Composable
fun AppLoadingIndicator(
    style: LoadingStyle,
    reduceMotion: Boolean
) {
    AppLoadingIndicator(
        modifier = Modifier,
        progress = null,
        compact = false,
        style = style,
        reduceMotion = reduceMotion
    )
}

@Composable
private fun SkeletonLoader(compact: Boolean, reduceMotion: Boolean) {
    if (reduceMotion) {
        SkeletonBars(shimmerOffset = 0f, compact = compact)
        return
    }

    val transition = rememberInfiniteTransition(label = "app-loading-skeleton")
    val offset by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100),
            repeatMode = RepeatMode.Restart
        ),
        label = "app-loading-skeleton-offset"
    )
    SkeletonBars(shimmerOffset = offset, compact = compact)
}

@Composable
private fun SkeletonBars(shimmerOffset: Float, compact: Boolean) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 12.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val phase = ((shimmerOffset + index * .42f).coerceIn(0f, 1f))
            val alpha = .72f + (.28f * phase)
            Box(
                modifier = Modifier
                    .weight(if (index == 0) 1.3f else 1f)
                    .height(if (compact) 8.dp else 10.dp)
                    .graphicsLayer { this.alpha = alpha }
                    .background(
                        color = if (phase > .35f && phase < .8f) highlight else base,
                        shape = RoundedCornerShape(50)
                    )
            )
        }
    }
}

@Composable
private fun LiquidLoader(compact: Boolean, reduceMotion: Boolean) {
    if (reduceMotion) {
        LiquidBar(offset = 0f, compact = compact)
        return
    }
    val transition = rememberInfiniteTransition(label = "app-loading-liquid")
    val offset by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "app-loading-liquid-offset"
    )
    LiquidBar(offset = offset, compact = compact)
}

@Composable
private fun LiquidBar(offset: Float, compact: Boolean) {
    Box(
        modifier = Modifier
            .size(width = if (compact) 58.dp else 82.dp, height = if (compact) 12.dp else 16.dp)
            .graphicsLayer { translationX = offset * if (compact) 8f else 14f; scaleX = 0.88f + ((offset + 1f) * .06f) }
            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(50))
    )
}

@Composable
private fun OrbitLoader(compact: Boolean, reduceMotion: Boolean) {
    val size = if (compact) 22.dp else 30.dp
    if (reduceMotion) {
        Box(Modifier.size(size), contentAlignment = Alignment.TopCenter) {
            Surface(Modifier.size(if (compact) 6.dp else 8.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primary) {}
        }
        return
    }
    val transition = rememberInfiniteTransition(label = "app-loading-orbit")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000), repeatMode = RepeatMode.Restart),
        label = "app-loading-orbit-rotation"
    )
    Box(Modifier.size(size).graphicsLayer { rotationZ = rotation }, contentAlignment = Alignment.TopCenter) {
        Surface(Modifier.size(if (compact) 6.dp else 8.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primary) {}
    }
}

@Composable
private fun ShimmerLoader(compact: Boolean, reduceMotion: Boolean) {
    val base = MaterialTheme.colorScheme.surfaceVariant
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    if (reduceMotion) {
        Box(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 12.dp else 8.dp)
                .height(if (compact) 8.dp else 10.dp)
                .background(base, RoundedCornerShape(50))
        )
        return
    }
    val transition = rememberInfiniteTransition(label = "app-loading-shimmer")
    val offset by transition.animateFloat(
        initialValue = -1.2f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(tween(1050), repeatMode = RepeatMode.Restart),
        label = "app-loading-shimmer-offset"
    )
    val brush = Brush.linearGradient(
        colors = listOf(base, highlight, base),
        start = androidx.compose.ui.geometry.Offset(offset * 500f, 0f),
        end = androidx.compose.ui.geometry.Offset((offset + .8f) * 500f, 0f)
    )
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 12.dp else 8.dp)
            .height(if (compact) 8.dp else 10.dp)
            .background(brush, RoundedCornerShape(50))
    )
}

@Composable
private fun MorphLoader(compact: Boolean, reduceMotion: Boolean) {
    val baseSize = if (compact) 18.dp else 24.dp
    if (reduceMotion) {
        Surface(Modifier.size(baseSize), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primary) {}
        return
    }
    val transition = rememberInfiniteTransition(label = "app-loading-morph")
    val scale by transition.animateFloat(
        initialValue = .72f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "app-loading-morph-scale"
    )
    val rotation by transition.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "app-loading-morph-rotation"
    )
    Surface(
        Modifier.size(baseSize).graphicsLayer {
            scaleX = scale
            scaleY = scale
            rotationZ = rotation
        },
        shape = RoundedCornerShape(38),
        color = MaterialTheme.colorScheme.primary
    ) {}
}

@Composable
private fun RockRingLoader(compact: Boolean, reduceMotion: Boolean) {
    val size = if (compact) 32.dp else 58.dp
    val stroke = if (compact) 4.dp else 6.dp
    val primary = MaterialTheme.colorScheme.primary
    if (reduceMotion) {
        Canvas(
            modifier = Modifier.size(size),
            onDraw = {
                drawArc(
                    color = primary.copy(alpha = .18f),
                    startAngle = -90f,
                    sweepAngle = 300f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = stroke.toPx(),
                        cap = StrokeCap.Round
                    )
                )
                drawArc(
                    color = primary,
                    startAngle = -90f,
                    sweepAngle = 95f,
                    useCenter = false,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = stroke.toPx(),
                        cap = StrokeCap.Round
                    )
                )
            }
        )
        return
    }

    val transition = rememberInfiniteTransition(label = "app-loading-rock-ring")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900),
            repeatMode = RepeatMode.Restart
        ),
        label = "app-loading-rock-ring-rotation"
    )

    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = rotation }
    ) {
        drawArc(
            color = primary.copy(alpha = .16f),
            startAngle = -90f,
            sweepAngle = 300f,
            useCenter = false,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke.toPx(),
                cap = StrokeCap.Round
            )
        )
        drawArc(
            color = primary,
            startAngle = -90f,
            sweepAngle = 95f,
            useCenter = false,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = stroke.toPx(),
                cap = StrokeCap.Round
            )
        )
    }
}


@Composable
private fun AuroraWaveLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val colors = listOf(primary, secondary, tertiary, secondary, primary)
    val phase = if (reduceMotion) 0f else {
        val transition = rememberInfiniteTransition(label = "app-loading-aurora-wave")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1100), repeatMode = RepeatMode.Restart),
            label = "app-loading-aurora-wave-phase"
        )
        value
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 4.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        colors.forEachIndexed { index, color ->
            val wave = (sin(phase + index * .85f) + 1f) / 2f
            Box(
                Modifier
                    .size(width = if (compact) 5.dp else 7.dp, height = ((if (compact) 10f else 14f) + wave * (if (compact) 12f else 18f)).dp)
                    .background(color.copy(alpha = .55f + wave * .45f), RoundedCornerShape(50))
            )
        }
    }
}

@Composable
private fun CometTrailLoader(compact: Boolean, reduceMotion: Boolean) {
    val loaderSize = if (compact) 30.dp else 42.dp
    val primary = MaterialTheme.colorScheme.primary
    val rotation = if (reduceMotion) 0f else {
        val transition = rememberInfiniteTransition(label = "app-loading-comet")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1050), repeatMode = RepeatMode.Restart),
            label = "app-loading-comet-rotation"
        )
        value
    }
    Canvas(Modifier.size(loaderSize).graphicsLayer { rotationZ = rotation }) {
        val radius = size.minDimension / 2f
        repeat(7) { index ->
            val angle = Math.toRadians((-index * 24).toDouble())
            val dotRadius = (if (compact) 4.5f else 6f) * (1f - index * .11f)
            drawCircle(
                color = primary.copy(alpha = 1f - index * .13f),
                radius = dotRadius,
                center = androidx.compose.ui.geometry.Offset(
                    x = center.x + (cos(angle) * radius * .78f).toFloat(),
                    y = center.y + (sin(angle) * radius * .78f).toFloat()
                )
            )
        }
    }
}

@Composable
private fun RippleLoader(compact: Boolean, reduceMotion: Boolean) {
    val loaderSize = if (compact) 32.dp else 44.dp
    val primary = MaterialTheme.colorScheme.primary
    val progress = if (reduceMotion) .45f else {
        val transition = rememberInfiniteTransition(label = "app-loading-ripple")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400), repeatMode = RepeatMode.Restart),
            label = "app-loading-ripple-progress"
        )
        value
    }
    Canvas(Modifier.size(loaderSize)) {
        repeat(3) { index ->
            val ring = (progress + index / 3f) % 1f
            drawCircle(
                color = primary.copy(alpha = (1f - ring) * .75f),
                radius = size.minDimension / 2f * (.18f + ring * .82f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = if (compact) 2f else 3f)
            )
        }
        drawCircle(color = primary, radius = if (compact) 4f else 5.5f)
    }
}

@Composable
private fun HelixLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val phase = if (reduceMotion) 0f else {
        val transition = rememberInfiniteTransition(label = "app-loading-helix")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1200), repeatMode = RepeatMode.Restart),
            label = "app-loading-helix-phase"
        )
        value
    }
    Canvas(Modifier.size(width = if (compact) 58.dp else 82.dp, height = if (compact) 26.dp else 36.dp)) {
        repeat(7) { index ->
            val x = size.width * (index + .5f) / 7f
            val offset = sin(phase + index * .9f) * size.height * .32f
            val depth = (cos(phase + index * .9f) + 1f) / 2f
            drawCircle(
                color = primary.copy(alpha = .45f + depth * .55f),
                radius = (if (compact) 3.5f else 5f) * (.7f + depth * .5f),
                center = androidx.compose.ui.geometry.Offset(x, center.y + offset)
            )
            drawCircle(
                color = tertiary.copy(alpha = .45f + (1f - depth) * .55f),
                radius = (if (compact) 3.5f else 5f) * (1.2f - depth * .5f),
                center = androidx.compose.ui.geometry.Offset(x, center.y - offset)
            )
        }
    }
}

@Composable
private fun PrismLoader(compact: Boolean, reduceMotion: Boolean) {
    val baseSize = if (compact) 20.dp else 28.dp
    val brush = Brush.linearGradient(
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.tertiary,
            MaterialTheme.colorScheme.secondary
        )
    )
    if (reduceMotion) {
        Box(Modifier.size(baseSize).graphicsLayer { rotationZ = 45f }.background(brush, RoundedCornerShape(28)))
        return
    }
    val transition = rememberInfiniteTransition(label = "app-loading-prism")
    val rotation by transition.animateFloat(
        initialValue = 45f,
        targetValue = 405f,
        animationSpec = infiniteRepeatable(tween(1500), repeatMode = RepeatMode.Restart),
        label = "app-loading-prism-rotation"
    )
    val scale by transition.animateFloat(
        initialValue = .82f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(750), repeatMode = RepeatMode.Reverse),
        label = "app-loading-prism-scale"
    )
    Box(
        Modifier.size(baseSize).graphicsLayer {
            rotationZ = rotation
            scaleX = scale
            scaleY = scale
        }.background(brush, RoundedCornerShape(28))
    )
}

@Composable
private fun PulseDot(compact: Boolean, scale: Float, alpha: Float) {
    Surface(
        modifier = Modifier
            .size(if (compact) 20.dp else 28.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primary
    ) {}
}


/** iPhone-style three-dot loading effect; static when reduce-motion is on. */
@Composable
private fun SignatureDotsLoader(compact: Boolean, reduceMotion: Boolean) {
    val dotSize = if (compact) 8.dp else 11.dp
    val phase = if (reduceMotion) 0f else {
        val transition = rememberInfiniteTransition(label = "signature-dots")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Restart
            ),
            label = "signature-dots-phase"
        )
        value
    }
    Row(
        horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(3) { index ->
            val local = ((phase * 3f) - index).coerceIn(0f, 1f)
            val scale = if (reduceMotion) 1f else 0.72f + (0.28f * sin(local * 3.14159f))
            val alpha = if (reduceMotion) 1f else 0.45f + (0.55f * sin(local * 3.14159f))
            Box(
                Modifier
                    .size(dotSize)
                    .graphicsLayer(scaleX = scale, scaleY = scale, alpha = alpha)
                    .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(percent = 50))
            )
        }
    }
}

/**
 * Wavy/scalloped circular ring spinner with a trailing arc and dot, matching the
 * reference screenshots. Indeterminate only; static when reduce-motion is on.
 * Colour comes from the theme primary, so it stays readable in light and dark.
 */
@Composable
private fun WaveRingLoader(compact: Boolean, reduceMotion: Boolean) {
    val size = if (compact) 28.dp else 40.dp
    val stroke = if (compact) 3.dp else 4.dp
    val primary = MaterialTheme.colorScheme.primary
    val rotation = if (reduceMotion) 0f else {
        val transition = rememberInfiniteTransition(label = "app-loading-wave-ring")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "app-loading-wave-ring-rotation"
        )
        value
    }
    Canvas(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = rotation }
    ) {
        val strokePx = stroke.toPx()
        val centerX = this.size.width / 2f
        val centerY = this.size.height / 2f
        val baseRadius = (minOf(this.size.width, this.size.height) / 2f) - strokePx
        val amplitude = baseRadius * 0.10f
        val scallops = 9
        val sweepDegrees = 292f
        val startDegrees = -90f
        val steps = 180
        val path = androidx.compose.ui.graphics.Path()
        for (i in 0..steps) {
            val fraction = i.toFloat() / steps
            val angleDegrees = startDegrees + (sweepDegrees * fraction)
            val angleRadians = Math.toRadians(angleDegrees.toDouble())
            val radius = baseRadius + (amplitude * sin(scallops * angleRadians).toFloat())
            val x = centerX + (radius * cos(angleRadians).toFloat())
            val y = centerY + (radius * sin(angleRadians).toFloat())
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = primary,
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = strokePx,
                cap = StrokeCap.Round
            )
        )
        // Trailing arc fading into the gap, plus its end dot.
        val trailStart = startDegrees + sweepDegrees + 14f
        drawArc(
            color = primary.copy(alpha = 0.38f),
            startAngle = trailStart,
            sweepAngle = 34f,
            useCenter = false,
            topLeft = androidx.compose.ui.geometry.Offset(centerX - baseRadius, centerY - baseRadius),
            size = androidx.compose.ui.geometry.Size(baseRadius * 2f, baseRadius * 2f),
            style = androidx.compose.ui.graphics.drawscope.Stroke(
                width = strokePx,
                cap = StrokeCap.Round
            )
        )
        val dotAngle = Math.toRadians((trailStart + 48f).toDouble())
        drawCircle(
            color = primary.copy(alpha = 0.55f),
            radius = strokePx * 0.55f,
            center = androidx.compose.ui.geometry.Offset(
                centerX + (baseRadius * cos(dotAngle).toFloat()),
                centerY + (baseRadius * sin(dotAngle).toFloat())
            )
        )
    }
}


/** Phase 0..1 loop; last quarter is the finish, then it replays. */
@Composable
private fun loaderPhase(label: String, durationMs: Int, reduceMotion: Boolean): Float {
    if (reduceMotion) return 0.9f
    val transition = rememberInfiniteTransition(label = label)
    val value by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMs), repeatMode = RepeatMode.Restart),
        label = "$label-phase"
    )
    return value
}

/** Arc spins, then closes into a full ring while a check draws inside it. */
@Composable
private fun FinishRingLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val phase = loaderPhase("finish-ring", 2200, reduceMotion)
    val finish = ((phase - 0.68f) / 0.18f).coerceIn(0f, 1f)
    val spin = if (phase < 0.68f) phase / 0.68f * 720f else 720f
    Canvas(Modifier.size(if (compact) 28.dp else 40.dp)) {
        val strokePx = if (compact) 5f else 7f
        val r = size.minDimension / 2f - strokePx
        val tl = androidx.compose.ui.geometry.Offset(center.x - r, center.y - r)
        val sz = androidx.compose.ui.geometry.Size(r * 2, r * 2)
        val style = androidx.compose.ui.graphics.drawscope.Stroke(strokePx, cap = StrokeCap.Round)
        drawArc(primary.copy(alpha = .15f), 0f, 360f, false, tl, sz, style = style)
        drawArc(primary, -90f + spin, 90f + finish * 270f, false, tl, sz, style = style)
        if (finish > 0f) {
            val c = ((finish - .35f) / .65f).coerceIn(0f, 1f)
            val p1 = androidx.compose.ui.geometry.Offset(center.x - r * .42f, center.y)
            val p2 = androidx.compose.ui.geometry.Offset(center.x - r * .12f, center.y + r * .34f)
            val p3 = androidx.compose.ui.geometry.Offset(center.x + r * .48f, center.y - r * .36f)
            if (c < .4f) drawLine(primary, p1, androidx.compose.ui.geometry.Offset(p1.x + (p2.x-p1.x)*(c/.4f), p1.y + (p2.y-p1.y)*(c/.4f)), strokePx*.8f, StrokeCap.Round)
            else { drawLine(primary, p1, p2, strokePx*.8f, StrokeCap.Round)
                   val t=(c-.4f)/.6f; drawLine(primary, p2, androidx.compose.ui.geometry.Offset(p2.x+(p3.x-p2.x)*t, p2.y+(p3.y-p2.y)*t), strokePx*.8f, StrokeCap.Round) }
        }
    }
}

/** Three dots leapfrog; on finish they merge into one full stop. */
@Composable
private fun LeapfrogDotsLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val phase = loaderPhase("leapfrog-dots", 2400, reduceMotion)
    val finish = ((phase - 0.78f) / 0.16f).coerceIn(0f, 1f)
    Canvas(Modifier.size(width = if (compact) 54.dp else 76.dp, height = if (compact) 28.dp else 40.dp)) {
        val pitch = size.width / 4f
        val radius = if (compact) 5f else 7f
        repeat(3) { i ->
            val local = (phase * 3f + i) % 1f
            val hop = if (phase < 0.78f) sin(local * Math.PI.toFloat()) else 0f
            val slotX = pitch * (i + 1)
            val x = slotX + (center.x - slotX) * finish
            val y = center.y + size.height * .18f - hop * size.height * .38f * (1f - finish)
            drawCircle(primary.copy(alpha = .55f + .45f * hop), radius * (1f + finish * .25f),
                androidx.compose.ui.geometry.Offset(x, y))
        }
    }
}

/** Inchworm segment stretches along its track, then fills it completely. */
@Composable
private fun InchwormBarLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = .12f)
    val phase = loaderPhase("inchworm-bar", 2000, reduceMotion)
    Canvas(Modifier.size(width = if (compact) 76.dp else 110.dp, height = if (compact) 18.dp else 24.dp)) {
        val h = if (compact) 6f else 8f
        val y = center.y - h / 2f
        drawRoundRect(track, androidx.compose.ui.geometry.Offset(0f, y),
            androidx.compose.ui.geometry.Size(size.width, h), androidx.compose.ui.geometry.CornerRadius(h/2, h/2))
        val (start, end) = when {
            phase < 0.45f -> { val t = phase / 0.45f; 0f to (0.08f + 0.62f * t) }
            phase < 0.78f -> { val t = (phase - 0.45f) / 0.33f; (0.70f * t) to (0.70f + 0.30f * t) }
            else -> { val t = ((phase - 0.78f) / 0.14f).coerceIn(0f, 1f); (0.70f * (1f - t)) to 1f }
        }
        drawRoundRect(primary, androidx.compose.ui.geometry.Offset(size.width * start, y),
            androidx.compose.ui.geometry.Size(size.width * (end - start).coerceAtLeast(0.02f), h),
            androidx.compose.ui.geometry.CornerRadius(h/2, h/2))
    }
}

/** Shimmering skeleton bones cross-dissolve into the text they held. */
@Composable
private fun SkeletonRevealLoader(compact: Boolean, reduceMotion: Boolean) {
    val phase = loaderPhase("skeleton-reveal", 2600, reduceMotion)
    val reveal = ((phase - 0.62f) / 0.22f).coerceIn(0f, 1f)
    val bone = MaterialTheme.colorScheme.onSurface.copy(alpha = .14f)
    Box(Modifier.width(if (compact) 86.dp else 120.dp), contentAlignment = Alignment.CenterStart) {
        Column(Modifier.graphicsLayer { alpha = 1f - reveal }, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.fillMaxWidth().height(if (compact) 9.dp else 12.dp)
                .background(bone, RoundedCornerShape(50)))
            Box(Modifier.fillMaxWidth(.62f).height(if (compact) 8.dp else 10.dp)
                .background(bone, RoundedCornerShape(50)))
        }
        Column(Modifier.graphicsLayer { alpha = reveal; translationY = (1f - reveal) * 6f }) {
            Text("GitHub Rock", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Text(tr("Ready"), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
