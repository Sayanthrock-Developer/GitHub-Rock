package com.sayanthrock.githubrock.ui.components

import com.sayanthrock.githubrock.ui.theme.RockRadius

import com.sayanthrock.githubrock.core.translation.tr

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import com.sayanthrock.githubrock.data.settings.LoadingStyle
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import com.sayanthrock.githubrock.ui.motion.rockPressScale
import com.sayanthrock.githubrock.ui.theme.LocalLoadingStyle
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import com.sayanthrock.githubrock.ui.theme.tabular
import kotlin.math.cos
import kotlin.math.sin
import kotlinx.coroutines.delay

/** Consistent loader used by production screens and the customization preview. */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AppLoadingIndicator(
    modifier: Modifier = Modifier,
    progress: Float? = null,
    compact: Boolean = false,
    style: LoadingStyle = LocalLoadingStyle.current,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val normalizedProgress = progress?.coerceIn(0f, 1f)
    // Honour every reduce-motion source, not just the caller's flag: the app
    // setting (LocalReduceMotion, via the parameter default), the resolved
    // motion config (system animator scale 0) — and on low-performance
    // devices decorative loaders go static instead of burning frames.
    val motion = LocalRockMotion.current
    val effectiveReduceMotion = reduceMotion || motion.reduceMotion
    val staticDecorative = effectiveReduceMotion || motion.lowPerformance
    val height = if (compact) 36.dp else 48.dp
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
        if (normalizedProgress != null) {
            // Real progress always wins over the decorative style: bar-family
            // styles get a determinate bar, ring-family styles a determinate
            // ring, both with the true percentage. Never invented.
            DeterminateLoader(
                style = style,
                progress = normalizedProgress,
                compact = compact,
                reduceMotion = effectiveReduceMotion,
            )
        } else when (style) {
            LoadingStyle.Spinner -> {
                if (effectiveReduceMotion) {
                    CircularProgressIndicator(
                        progress = { .72f },
                        modifier = Modifier.size(if (compact) 22.dp else 30.dp),
                        strokeWidth = if (compact) 2.dp else 3.dp
                    )
                } else {
                    // Default style is the official Material 3 Expressive
                    // contained loading indicator: it morphs between
                    // shapes inside a tonal container. Reduce Motion above
                    // keeps a static ring instead.
                    ContainedLoadingIndicator(
                        modifier = Modifier.size(if (compact) 34.dp else 44.dp)
                    )
                }
            }

            LoadingStyle.Linear -> {
                if (effectiveReduceMotion) {
                    LinearProgressIndicator(
                        progress = { .45f },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    LinearWavyProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
            }

            LoadingStyle.Pulse -> {
                if (staticDecorative) {
                    PulseDot(compact = compact, scaleState = null, alphaState = null)
                } else {
                    val transition = rememberInfiniteTransition(label = "app-loading-pulse")
                    val pulse = transition.animateFloat(
                        initialValue = .72f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 700),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "app-loading-pulse-scale"
                    )
                    val alpha = transition.animateFloat(
                        initialValue = 0.5f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 700),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "app-loading-pulse-alpha"
                    )
                    PulseDot(compact = compact, scaleState = pulse, alphaState = alpha)
                }
            }

            LoadingStyle.Skeleton -> SkeletonLoader(compact, staticDecorative)
            LoadingStyle.Liquid -> LiquidLoader(compact, staticDecorative)
            LoadingStyle.Orbit -> OrbitLoader(compact, staticDecorative)
            LoadingStyle.Shimmer -> ShimmerLoader(compact, staticDecorative)
            LoadingStyle.Morph -> MorphLoader(compact, staticDecorative)
            LoadingStyle.RockRing -> RockRingLoader(compact, staticDecorative)
            LoadingStyle.AuroraWave -> AuroraWaveLoader(compact, staticDecorative)
            LoadingStyle.CometTrail -> CometTrailLoader(compact, staticDecorative)
            LoadingStyle.Ripple -> RippleLoader(compact, staticDecorative)
            LoadingStyle.Helix -> HelixLoader(compact, staticDecorative)
            LoadingStyle.Prism -> PrismLoader(compact, staticDecorative)
            LoadingStyle.SignatureDots -> SignatureDotsLoader(compact, staticDecorative)
            LoadingStyle.WaveRing -> WaveRingLoader(compact, staticDecorative)
            LoadingStyle.FinishRing -> FinishRingLoader(compact, staticDecorative)
            LoadingStyle.LeapfrogDots -> LeapfrogDotsLoader(compact, staticDecorative)
            LoadingStyle.InchwormBar -> InchwormBarLoader(compact, staticDecorative)
            LoadingStyle.SkeletonReveal -> SkeletonRevealLoader(compact, staticDecorative)
        }
    }
}


/** Bar-family styles render determinate progress as a bar; the rest as a ring. */
private fun LoadingStyle.isBarFamily(): Boolean = when (this) {
    LoadingStyle.Linear, LoadingStyle.Skeleton, LoadingStyle.Shimmer,
    LoadingStyle.Liquid, LoadingStyle.InchwormBar, LoadingStyle.SkeletonReveal -> true
    else -> false
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DeterminateLoader(
    style: LoadingStyle,
    progress: Float,
    compact: Boolean,
    reduceMotion: Boolean,
) {
    val animated by animateFloatAsState(
        targetValue = progress,
        animationSpec = if (reduceMotion) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)
        },
        label = "determinate progress",
    )
    if (style.isBarFamily()) {
        RockDeterminateProgress(
            progress = animated,
            compact = compact,
            showPercent = !compact,
            animate = false,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        )
    } else {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (reduceMotion) {
                CircularProgressIndicator(
                    progress = { animated },
                    modifier = Modifier.size(if (compact) 24.dp else 34.dp),
                    strokeWidth = if (compact) 2.5.dp else 3.5.dp,
                    trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                )
            } else {
                // Shape morphs with the measured progress value; the
                // percentage text beside it stays the exact real value.
                ContainedLoadingIndicator(
                    progress = { animated },
                    modifier = Modifier.size(if (compact) 34.dp else 44.dp),
                )
            }
            if (!compact) {
                Text(
                    text = "${(animated * 100).toInt()}%",
                    style = MaterialTheme.typography.labelLarge.tabular,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Real determinate progress: gradient fill on a tonal track with an optional
 * tabular percentage. [progress] is coerced to 0..1 and smoothed with a
 * spring unless [animate] is false (caller already animated it) or reduced
 * motion is on. Only ever call this with measured progress.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RockDeterminateProgress(
    progress: Float,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
    showPercent: Boolean = true,
    animate: Boolean = true,
    reduceMotion: Boolean = LocalReduceMotion.current,
) {
    val target = progress.coerceIn(0f, 1f)
    val effectiveReduce = reduceMotion || LocalRockMotion.current.reduceMotion
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = if (!animate || effectiveReduce) {
            tween(durationMillis = 0)
        } else {
            spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 380f)
        },
        label = "rock determinate progress",
    )
    val shown = if (animate) animated else target
    Column(
        modifier = modifier.clearAndSetSemantics {
            progressBarRangeInfo = ProgressBarRangeInfo(current = target, range = 0f..1f)
            stateDescription = "${(target * 100).toInt()} percent loaded"
        },
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (!effectiveReduce) {
            // Official Material 3 Expressive wavy determinate progress.
            // The wave flattens as measured progress approaches complete;
            // Reduce Motion keeps the flat bar below.
            LinearWavyProgressIndicator(
                progress = { shown },
                modifier = Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
            )
        } else Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (compact) 7.dp else 9.dp)
                .background(
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f),
                    RoundedCornerShape(50),
                )
        ) {
            if (shown > 0.005f) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(shown.coerceIn(0.02f, 1f))
                        .height(if (compact) 7.dp else 9.dp)
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary,
                                    MaterialTheme.colorScheme.tertiary,
                                )
                            ),
                            RoundedCornerShape(50),
                        )
                )
            }
        }
        if (showPercent) {
            Text(
                text = "${(shown * 100).toInt()}%",
                style = MaterialTheme.typography.labelMedium.tabular,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.End),
            )
        }
    }
}

/**
 * Liquid Glass loading card: the chosen loader, a label/detail pair and —
 * when [progress] is measured — a real determinate bar under them. Built on
 * [GlassCard], so it inherits the specular edge, contrast scrim and
 * translucent fallback in every theme.
 */
@Composable
fun RockLoadingCard(
    label: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    progress: Float? = null,
    compact: Boolean = false,
    style: LoadingStyle = LocalLoadingStyle.current,
    reduceMotion: Boolean = LocalReduceMotion.current,
) {
    GlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                AppLoadingIndicator(
                    modifier = Modifier.width(56.dp),
                    compact = true,
                    style = style,
                    reduceMotion = reduceMotion,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = label,
                        style = if (compact) {
                            MaterialTheme.typography.labelLarge
                        } else {
                            MaterialTheme.typography.titleMedium
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (detail != null) {
                        Text(
                            text = detail,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (progress != null) {
                RockDeterminateProgress(
                    progress = progress,
                    compact = compact,
                    reduceMotion = reduceMotion,
                )
            }
        }
    }
}

/**
 * Loading card that refuses to spin forever: after half of [timeoutMillis]
 * it admits it is taking a while, and at the timeout it swaps the spinner
 * for a clear retry state. [onRetry] should restart the underlying work;
 * tapping Retry also resets the timer. A non-positive timeout disables the
 * timeout (plain [RockLoadingCard]).
 */
@Composable
fun RockLoadingWithTimeout(
    label: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    progress: Float? = null,
    timeoutMillis: Long = 15_000L,
    onRetry: (() -> Unit)? = null,
    compact: Boolean = false,
    style: LoadingStyle = LocalLoadingStyle.current,
    reduceMotion: Boolean = LocalReduceMotion.current,
) {
    var attempt by remember { mutableIntStateOf(0) }
    var slow by remember { mutableStateOf(false) }
    var timedOut by remember { mutableStateOf(false) }
    LaunchedEffect(attempt, timeoutMillis) {
        slow = false
        timedOut = false
        if (timeoutMillis > 0L) {
            val slowAt = minOf(timeoutMillis / 2, 6_000L)
            delay(slowAt)
            slow = true
            delay(timeoutMillis - slowAt)
            timedOut = true
        }
    }
    if (!timedOut) {
        RockLoadingCard(
            label = label,
            modifier = modifier,
            detail = if (slow) tr("Still loading…") else detail,
            progress = progress,
            compact = compact,
            style = style,
            reduceMotion = reduceMotion,
        )
        return
    }
    GlassCard(modifier = modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Surface(
                    modifier = Modifier.size(46.dp),
                    shape = RoundedCornerShape(RockRadius.md),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = tr("Taking longer than usual"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = tr("Check your connection and try again."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (onRetry != null) {
                FilledTonalButton(
                    onClick = {
                        attempt++
                        onRetry()
                    },
                    shape = CircleShape,
                    modifier = Modifier.rockPressScale(pressedScale = 0.94f, shape = CircleShape),
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Retry"), fontWeight = FontWeight.SemiBold)
                }
            }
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
    reduceMotion: Boolean = LocalReduceMotion.current,
    progress: Float? = null,
    onRetry: (() -> Unit)? = null
) {
    val size = if (compact) 44.dp else 56.dp
    val iconSize = if (compact) 20.dp else 26.dp
    val effectiveReduce = reduceMotion || LocalRockMotion.current.reduceMotion
    val shape = RoundedCornerShape(if (compact) 18.dp else 22.dp)
    Surface(
        modifier = modifier.liquidGlassSpecular(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .42f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = .42f)
        )
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = if (compact) 12.dp else 16.dp,
                vertical = if (compact) 10.dp else 12.dp
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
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
                    when {
                        progress != null -> CircularProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.size(size - 2.dp),
                            strokeWidth = if (compact) 2.dp else 2.5.dp,
                            trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        )
                        !effectiveReduce -> CircularProgressIndicator(
                            modifier = Modifier.size(size - 2.dp),
                            strokeWidth = if (compact) 2.dp else 2.5.dp
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        label,
                        style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        tr("Syncing with GitHub"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (onRetry != null) {
                    FilledTonalButton(
                        onClick = onRetry,
                        shape = CircleShape,
                        modifier = Modifier.rockPressScale(pressedScale = 0.94f, shape = CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(tr("Retry"), fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            if (progress != null) {
                RockDeterminateProgress(
                    progress = progress,
                    compact = compact,
                    reduceMotion = effectiveReduce
                )
            }
        }
    }
}

@Composable
fun RepositoryOperationSkeleton(
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current,
    rows: Int = 3
) {
    val effectiveReduce = reduceMotion || LocalRockMotion.current.reduceMotion ||
        LocalRockMotion.current.lowPerformance
    val shape = RoundedCornerShape(RockRadius.xl)
    Surface(
        modifier = modifier.liquidGlassSpecular(shape),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = .28f),
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outline.copy(alpha = .32f)
        )
    ) {
        val phaseState = shimmerPhaseState(effectiveReduce)
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            repeat(rows.coerceIn(1, 6)) { index ->
                SkeletonRow(
                    phaseState = phaseState,
                    titleFraction = when (index % 3) {
                        0 -> 0.72f
                        1 -> 0.58f
                        else -> 0.66f
                    },
                    subtitleFraction = when (index % 3) {
                        0 -> 0.48f
                        1 -> 0.62f
                        else -> 0.40f
                    }
                )
            }
        }
    }
}

/**
 * One skeleton list row (avatar + title/subtitle bones) with a shared
 * shimmer sweep. Static bones when reduced motion is on.
 */
@Composable
fun RockSkeletonListItem(
    modifier: Modifier = Modifier,
    reduceMotion: Boolean = LocalReduceMotion.current,
    showAvatar: Boolean = true
) {
    val effectiveReduce = reduceMotion || LocalRockMotion.current.reduceMotion ||
        LocalRockMotion.current.lowPerformance
    val phaseState = shimmerPhaseState(effectiveReduce)
    Box(modifier = modifier) {
        SkeletonRow(phaseState = phaseState, showAvatar = showAvatar)
    }
}

/** Card of skeleton rows for whole-screen loading states. */
@Composable
fun RockSkeletonCard(
    modifier: Modifier = Modifier,
    rows: Int = 3,
    reduceMotion: Boolean = LocalReduceMotion.current
) {
    val effectiveReduce = reduceMotion || LocalRockMotion.current.reduceMotion ||
        LocalRockMotion.current.lowPerformance
    GlassCard(modifier = modifier) {
        val phaseState = shimmerPhaseState(effectiveReduce)
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            repeat(rows.coerceIn(1, 8)) { index ->
                SkeletonRow(
                    phaseState = phaseState,
                    titleFraction = 0.72f - (index % 3) * 0.09f,
                    subtitleFraction = 0.48f + (index % 2) * 0.14f
                )
            }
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

/**
 * Shared shimmer sweep phase, -1 (band off-screen left) to 2 (off-screen
 * right). One infinite transition drives every bone in a skeleton, so a
 * whole screen of placeholders costs a single animation. Reduced motion
 * parks the band off-screen, leaving static bones.
 */
@Composable
private fun shimmerPhaseState(reduceMotion: Boolean): State<Float>? {
    if (reduceMotion) return null
    val transition = rememberInfiniteTransition(label = "rock-shimmer")
    return transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rock-shimmer-phase"
    )
}

@Composable
private fun SkeletonBone(
    modifier: Modifier,
    phaseState: State<Float>?,
    shape: RoundedCornerShape = RoundedCornerShape(50)
) {
    val base = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    val highlight = MaterialTheme.colorScheme.surfaceContainerHighest
    Box(
        modifier = modifier
            .clip(shape)
            .drawWithCache {
                if (size.width <= 0f || size.height <= 0f) {
                    onDrawBehind {}
                } else if (phaseState == null) {
                    onDrawBehind {
                        drawRect(color = base)
                    }
                } else {
                    val band = size.width.coerceAtLeast(1f)
                    val shimmerWidth = band * 0.9f
                    val shimmerSize = Size(shimmerWidth, size.height)
                    val highlightBrush = Brush.horizontalGradient(
                        colors = listOf(highlight.copy(alpha = 0f), highlight, highlight.copy(alpha = 0f)),
                        startX = 0f,
                        endX = shimmerWidth
                    )
                    onDrawBehind {
                        drawRect(color = base)
                        val startX = (phaseState.value - 0.55f) * band
                        translate(left = startX) {
                            drawRect(brush = highlightBrush, size = shimmerSize)
                        }
                    }
                }
            }
    )
}

/** Avatar + two text bones, sized like a real list row. */
@Composable
private fun SkeletonRow(
    phaseState: State<Float>?,
    showAvatar: Boolean = true,
    titleFraction: Float = 0.72f,
    subtitleFraction: Float = 0.48f
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showAvatar) {
            SkeletonBone(
                modifier = Modifier.size(42.dp),
                phaseState = phaseState,
                shape = RoundedCornerShape(50)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SkeletonBone(
                modifier = Modifier.fillMaxWidth(titleFraction).height(13.dp),
                phaseState = phaseState
            )
            SkeletonBone(
                modifier = Modifier.fillMaxWidth(subtitleFraction).height(11.dp),
                phaseState = phaseState
            )
        }
    }
}

@Composable
private fun SkeletonLoader(compact: Boolean, reduceMotion: Boolean) {
    val phaseState = shimmerPhaseState(reduceMotion)
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = if (compact) 10.dp else 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SkeletonBone(
            modifier = Modifier.size(if (compact) 26.dp else 36.dp),
            phaseState = phaseState,
            shape = RoundedCornerShape(50)
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
        ) {
            SkeletonBone(
                modifier = Modifier.fillMaxWidth(0.78f).height(if (compact) 9.dp else 11.dp),
                phaseState = phaseState
            )
            SkeletonBone(
                modifier = Modifier.fillMaxWidth(0.52f).height(if (compact) 8.dp else 10.dp),
                phaseState = phaseState
            )
        }
    }
}

@Composable
private fun LiquidLoader(compact: Boolean, reduceMotion: Boolean) {
    if (reduceMotion) {
        LiquidBar(offsetState = null, compact = compact)
        return
    }
    val transition = rememberInfiniteTransition(label = "app-loading-liquid")
    val offset = transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "app-loading-liquid-offset"
    )
    LiquidBar(offsetState = offset, compact = compact)
}

@Composable
private fun LiquidBar(offsetState: State<Float>?, compact: Boolean) {
    val travel = if (compact) 8f else 14f
    Box(
        modifier = Modifier
            .size(width = if (compact) 58.dp else 82.dp, height = if (compact) 12.dp else 16.dp)
            .graphicsLayer {
                val offset = offsetState?.value ?: 0f
                translationX = offset * travel
                scaleX = 0.88f + ((offset + 1f) * .06f)
            }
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
    val rotation = transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000), repeatMode = RepeatMode.Restart),
        label = "app-loading-orbit-rotation"
    )
    Box(Modifier.size(size).graphicsLayer { rotationZ = rotation.value }, contentAlignment = Alignment.TopCenter) {
        Surface(Modifier.size(if (compact) 6.dp else 8.dp), shape = MaterialTheme.shapes.extraLarge, color = MaterialTheme.colorScheme.primary) {}
    }
}

@Composable
private fun ShimmerLoader(compact: Boolean, reduceMotion: Boolean) {
    SkeletonBone(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = if (compact) 12.dp else 8.dp)
            .height(if (compact) 9.dp else 11.dp),
        phaseState = shimmerPhaseState(reduceMotion),
        shape = RoundedCornerShape(50)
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
    val scale = transition.animateFloat(
        initialValue = .72f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "app-loading-morph-scale"
    )
    val rotation = transition.animateFloat(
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
            val s = scale.value
            scaleX = s
            scaleY = s
            rotationZ = rotation.value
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
    val rotationState = if (reduceMotion) null else {
        val transition = rememberInfiniteTransition(label = "app-loading-rock-ring")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Restart
            ),
            label = "app-loading-rock-ring-rotation"
        )
    }

    Spacer(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = rotationState?.value ?: 0f }
            .drawWithCache {
                val trackColor = primary.copy(alpha = if (reduceMotion) .18f else .16f)
                val style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = stroke.toPx(),
                    cap = StrokeCap.Round
                )
                onDrawBehind {
                    drawArc(
                        color = trackColor,
                        startAngle = -90f,
                        sweepAngle = 300f,
                        useCenter = false,
                        style = style
                    )
                    drawArc(
                        color = primary,
                        startAngle = -90f,
                        sweepAngle = 95f,
                        useCenter = false,
                        style = style
                    )
                }
            }
    )
}


@Composable
private fun AuroraWaveLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val colors = remember(primary, secondary, tertiary) {
        listOf(primary, secondary, tertiary, secondary, primary)
    }
    val phaseState = if (reduceMotion) null else {
        val transition = rememberInfiniteTransition(label = "app-loading-aurora-wave")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1100), repeatMode = RepeatMode.Restart),
            label = "app-loading-aurora-wave-phase"
        )
    }
    val barWidth = if (compact) 5.dp else 7.dp
    val spacing = if (compact) 4.dp else 6.dp
    val minHeight = if (compact) 10.dp else 14.dp
    val ampHeight = if (compact) 12.dp else 18.dp
    val totalWidth = barWidth * 5 + spacing * 4
    val totalHeight = minHeight + ampHeight
    Canvas(Modifier.size(width = totalWidth, height = totalHeight)) {
        val barW = barWidth.toPx()
        val gapW = spacing.toPx()
        val minPx = minHeight.toPx()
        val ampPx = ampHeight.toPx()
        val radius = CornerRadius(barW / 2f, barW / 2f)
        val phase = phaseState?.value ?: 0f
        colors.forEachIndexed { index, color ->
            val wave = (sin(phase + index * .85f) + 1f) / 2f
            val barH = minPx + wave * ampPx
            val x = index * (barW + gapW)
            val y = (this.size.height - barH) / 2f
            drawRoundRect(
                color = color.copy(alpha = .55f + wave * .45f),
                topLeft = Offset(x, y),
                size = Size(barW, barH),
                cornerRadius = radius
            )
        }
    }
}

@Composable
private fun CometTrailLoader(compact: Boolean, reduceMotion: Boolean) {
    val loaderSize = if (compact) 30.dp else 42.dp
    val primary = MaterialTheme.colorScheme.primary
    val rotationState = if (reduceMotion) null else {
        val transition = rememberInfiniteTransition(label = "app-loading-comet")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(tween(1050), repeatMode = RepeatMode.Restart),
            label = "app-loading-comet-rotation"
        )
    }
    Canvas(Modifier.size(loaderSize).graphicsLayer { rotationZ = rotationState?.value ?: 0f }) {
        val radius = size.minDimension / 2f
        repeat(7) { index ->
            val angle = Math.toRadians((-index * 24).toDouble())
            val dotRadius = (if (compact) 4.5f else 6f) * (1f - index * .11f)
            drawCircle(
                color = primary.copy(alpha = 1f - index * .13f),
                radius = dotRadius,
                center = Offset(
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
    val progressState = if (reduceMotion) null else {
        val transition = rememberInfiniteTransition(label = "app-loading-ripple")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1400), repeatMode = RepeatMode.Restart),
            label = "app-loading-ripple-progress"
        )
    }
    Spacer(
        Modifier.size(loaderSize).drawWithCache {
            val strokeStyle = androidx.compose.ui.graphics.drawscope.Stroke(width = if (compact) 2f else 3f)
            val centerRadius = if (compact) 4f else 5.5f
            onDrawBehind {
                val progress = progressState?.value ?: .45f
                val maxRadius = size.minDimension / 2f
                repeat(3) { index ->
                    val ring = (progress + index / 3f) % 1f
                    drawCircle(
                        color = primary.copy(alpha = (1f - ring) * .75f),
                        radius = maxRadius * (.18f + ring * .82f),
                        style = strokeStyle
                    )
                }
                drawCircle(color = primary, radius = centerRadius)
            }
        }
    )
}

@Composable
private fun HelixLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val phaseState = if (reduceMotion) null else {
        val transition = rememberInfiniteTransition(label = "app-loading-helix")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(tween(1200), repeatMode = RepeatMode.Restart),
            label = "app-loading-helix-phase"
        )
    }
    Canvas(Modifier.size(width = if (compact) 58.dp else 82.dp, height = if (compact) 26.dp else 36.dp)) {
        val phase = phaseState?.value ?: 0f
        repeat(7) { index ->
            val x = size.width * (index + .5f) / 7f
            val offset = sin(phase + index * .9f) * size.height * .32f
            val depth = (cos(phase + index * .9f) + 1f) / 2f
            drawCircle(
                color = primary.copy(alpha = .45f + depth * .55f),
                radius = (if (compact) 3.5f else 5f) * (.7f + depth * .5f),
                center = Offset(x, center.y + offset)
            )
            drawCircle(
                color = tertiary.copy(alpha = .45f + (1f - depth) * .55f),
                radius = (if (compact) 3.5f else 5f) * (1.2f - depth * .5f),
                center = Offset(x, center.y - offset)
            )
        }
    }
}

@Composable
private fun PrismLoader(compact: Boolean, reduceMotion: Boolean) {
    val baseSize = if (compact) 20.dp else 28.dp
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val secondary = MaterialTheme.colorScheme.secondary
    val brush = remember(primary, tertiary, secondary) {
        Brush.linearGradient(listOf(primary, tertiary, secondary))
    }
    if (reduceMotion) {
        Box(Modifier.size(baseSize).graphicsLayer { rotationZ = 45f }.background(brush, RoundedCornerShape(28)))
        return
    }
    val transition = rememberInfiniteTransition(label = "app-loading-prism")
    val rotation = transition.animateFloat(
        initialValue = 45f,
        targetValue = 405f,
        animationSpec = infiniteRepeatable(tween(1500), repeatMode = RepeatMode.Restart),
        label = "app-loading-prism-rotation"
    )
    val scale = transition.animateFloat(
        initialValue = .82f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(750), repeatMode = RepeatMode.Reverse),
        label = "app-loading-prism-scale"
    )
    Box(
        Modifier.size(baseSize).graphicsLayer {
            rotationZ = rotation.value
            val s = scale.value
            scaleX = s
            scaleY = s
        }.background(brush, RoundedCornerShape(28))
    )
}

@Composable
private fun PulseDot(compact: Boolean, scaleState: State<Float>?, alphaState: State<Float>?) {
    Surface(
        modifier = Modifier
            .size(if (compact) 20.dp else 28.dp)
            .graphicsLayer {
                val scale = scaleState?.value ?: 1f
                scaleX = scale
                scaleY = scale
                alpha = alphaState?.value ?: 1f
            },
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.primary
    ) {}
}


/** iPhone-style three-dot loading effect; static when reduce-motion is on. */
@Composable
private fun SignatureDotsLoader(compact: Boolean, reduceMotion: Boolean) {
    val dotSize = if (compact) 8.dp else 11.dp
    val spacing = if (compact) 6.dp else 8.dp
    val color = MaterialTheme.colorScheme.primary
    val phaseState = if (reduceMotion) null else {
        val transition = rememberInfiniteTransition(label = "signature-dots")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 900),
                repeatMode = RepeatMode.Restart
            ),
            label = "signature-dots-phase"
        )
    }
    Canvas(Modifier.size(width = dotSize * 3 + spacing * 2, height = dotSize)) {
        val dotPx = dotSize.toPx()
        val gapPx = spacing.toPx()
        val baseRadius = dotPx / 2f
        val phase = phaseState?.value ?: 0f
        repeat(3) { index ->
            val local = ((phase * 3f) - index).coerceIn(0f, 1f)
            val wave = if (reduceMotion) 1f else sin(local * Math.PI.toFloat())
            val scale = if (reduceMotion) 1f else 0.72f + (0.28f * wave)
            val alpha = if (reduceMotion) 1f else 0.45f + (0.55f * wave)
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = baseRadius * scale,
                center = Offset(index * (dotPx + gapPx) + baseRadius, center.y)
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
    val rotationState = if (reduceMotion) null else {
        val transition = rememberInfiniteTransition(label = "app-loading-wave-ring")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "app-loading-wave-ring-rotation"
        )
    }
    Spacer(
        modifier = Modifier
            .size(size)
            .graphicsLayer { rotationZ = rotationState?.value ?: 0f }
            .drawWithCache {
                val strokePx = stroke.toPx()
                val centerX = this.size.width / 2f
                val centerY = this.size.height / 2f
                val baseRadius = ((minOf(this.size.width, this.size.height) / 2f) - strokePx).coerceAtLeast(1f)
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
                val strokeStyle = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = strokePx,
                    cap = StrokeCap.Round
                )
                val trailStart = startDegrees + sweepDegrees + 14f
                val trailTopLeft = Offset(centerX - baseRadius, centerY - baseRadius)
                val trailSize = Size(baseRadius * 2f, baseRadius * 2f)
                val trailColor = primary.copy(alpha = 0.38f)
                val dotAngle = Math.toRadians((trailStart + 48f).toDouble())
                val dotCenter = Offset(
                    centerX + (baseRadius * cos(dotAngle).toFloat()),
                    centerY + (baseRadius * sin(dotAngle).toFloat())
                )
                val dotColor = primary.copy(alpha = 0.55f)
                val dotRadius = strokePx * 0.55f
                onDrawBehind {
                    drawPath(
                        path = path,
                        color = primary,
                        style = strokeStyle
                    )
                    // Trailing arc fading into the gap, plus its end dot.
                    drawArc(
                        color = trailColor,
                        startAngle = trailStart,
                        sweepAngle = 34f,
                        useCenter = false,
                        topLeft = trailTopLeft,
                        size = trailSize,
                        style = strokeStyle
                    )
                    drawCircle(
                        color = dotColor,
                        radius = dotRadius,
                        center = dotCenter
                    )
                }
            }
    )
}


/** Phase 0..1 loop; last quarter is the finish, then it replays. */
@Composable
private fun loaderPhaseState(label: String, durationMs: Int, reduceMotion: Boolean): State<Float>? {
    if (reduceMotion) return null
    val transition = rememberInfiniteTransition(label = label)
    return transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMs), repeatMode = RepeatMode.Restart),
        label = "$label-phase"
    )
}

/** Arc spins, then closes into a full ring while a check draws inside it. */
@Composable
private fun FinishRingLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val phaseState = loaderPhaseState("finish-ring", 2200, reduceMotion)
    Canvas(Modifier.size(if (compact) 28.dp else 40.dp)) {
        val phase = phaseState?.value ?: 0.9f
        val finish = ((phase - 0.68f) / 0.18f).coerceIn(0f, 1f)
        val spin = if (phase < 0.68f) phase / 0.68f * 720f else 720f
        val strokePx = if (compact) 5f else 7f
        val r = size.minDimension / 2f - strokePx
        val tl = Offset(center.x - r, center.y - r)
        val sz = Size(r * 2, r * 2)
        val style = androidx.compose.ui.graphics.drawscope.Stroke(strokePx, cap = StrokeCap.Round)
        drawArc(primary.copy(alpha = .15f), 0f, 360f, false, tl, sz, style = style)
        drawArc(primary, -90f + spin, 90f + finish * 270f, false, tl, sz, style = style)
        if (finish > 0f) {
            val c = ((finish - .35f) / .65f).coerceIn(0f, 1f)
            val p1 = Offset(center.x - r * .42f, center.y)
            val p2 = Offset(center.x - r * .12f, center.y + r * .34f)
            val p3 = Offset(center.x + r * .48f, center.y - r * .36f)
            if (c < .4f) drawLine(primary, p1, Offset(p1.x + (p2.x - p1.x) * (c / .4f), p1.y + (p2.y - p1.y) * (c / .4f)), strokePx * .8f, StrokeCap.Round)
            else {
                drawLine(primary, p1, p2, strokePx * .8f, StrokeCap.Round)
                val t = (c - .4f) / .6f
                drawLine(primary, p2, Offset(p2.x + (p3.x - p2.x) * t, p2.y + (p3.y - p2.y) * t), strokePx * .8f, StrokeCap.Round)
            }
        }
    }
}

/** Three dots leapfrog; on finish they merge into one full stop. */
@Composable
private fun LeapfrogDotsLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val phaseState = loaderPhaseState("leapfrog-dots", 2400, reduceMotion)
    Canvas(Modifier.size(width = if (compact) 54.dp else 76.dp, height = if (compact) 28.dp else 40.dp)) {
        val phase = phaseState?.value ?: 0.9f
        val finish = ((phase - 0.78f) / 0.16f).coerceIn(0f, 1f)
        val pitch = size.width / 4f
        val radius = if (compact) 5f else 7f
        repeat(3) { i ->
            val local = (phase * 3f + i) % 1f
            val hop = if (phase < 0.78f) sin(local * Math.PI.toFloat()) else 0f
            val slotX = pitch * (i + 1)
            val x = slotX + (center.x - slotX) * finish
            val y = center.y + size.height * .18f - hop * size.height * .38f * (1f - finish)
            drawCircle(
                primary.copy(alpha = .55f + .45f * hop),
                radius * (1f + finish * .25f),
                Offset(x, y)
            )
        }
    }
}

/** Inchworm segment stretches along its track, then fills it completely. */
@Composable
private fun InchwormBarLoader(compact: Boolean, reduceMotion: Boolean) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.onSurface.copy(alpha = .12f)
    val phaseState = loaderPhaseState("inchworm-bar", 2000, reduceMotion)
    Canvas(Modifier.size(width = if (compact) 76.dp else 110.dp, height = if (compact) 18.dp else 24.dp)) {
        val phase = phaseState?.value ?: 0.9f
        val h = if (compact) 6f else 8f
        val y = center.y - h / 2f
        drawRoundRect(
            track,
            Offset(0f, y),
            Size(size.width, h),
            CornerRadius(h / 2, h / 2)
        )
        val (start, end) = when {
            phase < 0.45f -> { val t = phase / 0.45f; 0f to (0.08f + 0.62f * t) }
            phase < 0.78f -> { val t = (phase - 0.45f) / 0.33f; (0.70f * t) to (0.70f + 0.30f * t) }
            else -> { val t = ((phase - 0.78f) / 0.14f).coerceIn(0f, 1f); (0.70f * (1f - t)) to 1f }
        }
        drawRoundRect(
            primary,
            Offset(size.width * start, y),
            Size(size.width * (end - start).coerceAtLeast(0.02f), h),
            CornerRadius(h / 2, h / 2)
        )
    }
}

/** Shimmering skeleton bones cross-dissolve into the text they held. */
@Composable
private fun SkeletonRevealLoader(compact: Boolean, reduceMotion: Boolean) {
    val phaseState = loaderPhaseState("skeleton-reveal", 2600, reduceMotion)
    val bone = MaterialTheme.colorScheme.onSurface.copy(alpha = .14f)
    Box(Modifier.width(if (compact) 86.dp else 120.dp), contentAlignment = Alignment.CenterStart) {
        Column(
            Modifier.graphicsLayer {
                val phase = phaseState?.value ?: 0.9f
                val reveal = ((phase - 0.62f) / 0.22f).coerceIn(0f, 1f)
                alpha = 1f - reveal
            },
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(if (compact) 9.dp else 12.dp)
                .background(bone, RoundedCornerShape(50)))
            Box(Modifier.fillMaxWidth(.62f).height(if (compact) 8.dp else 10.dp)
                .background(bone, RoundedCornerShape(50)))
        }
        Column(
            Modifier.graphicsLayer {
                val phase = phaseState?.value ?: 0.9f
                val reveal = ((phase - 0.62f) / 0.22f).coerceIn(0f, 1f)
                alpha = reveal
                translationY = (1f - reveal) * 6f
            }
        ) {
            Text("GitHub Rock", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary, maxLines = 1)
            Text(tr("Ready"), style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
    }
}
