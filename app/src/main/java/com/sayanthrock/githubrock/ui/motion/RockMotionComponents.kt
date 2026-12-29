package com.sayanthrock.githubrock.ui.motion

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import kotlinx.coroutines.delay

/**
 * Lightweight entrance motion for cards, headers and list rows.
 *
 * Content is always composed (only alpha/offset/scale animate) so accessibility
 * semantics and UI tests never lose nodes while the reveal is in flight.
 * The stagger is capped at five steps to keep long feeds fast, and the spring
 * settle gives every row the same soft "land" without layout work: all three
 * properties are render-layer only.
 *
 * Reduced motion (app setting, system animator scale 0, battery saver or a
 * low-RAM device) skips the layer entirely and shows content at rest.
 */
@Composable
fun RockReveal(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = LocalRockMotion.current
    val animate = motion.animateReveals && !LocalReduceMotion.current
    var revealed by remember(animate) { mutableStateOf(!animate) }
    LaunchedEffect(animate) {
        if (!animate) {
            revealed = true
            return@LaunchedEffect
        }
        delay(motion.stagger(index).toLong())
        revealed = true
    }
    val progress by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = RockMotion.reveal(motion),
        label = "rock reveal",
    )
    // Skip the render layer entirely when motion is off (accessibility, battery
    // saver, low-RAM device). This keeps long feeds cheap on slow phones.
    val revealLayer = if (animate) {
        Modifier.graphicsLayer {
            // Spring overshoot (progress > 1) settles alpha at 1 and lifts the
            // row a fraction past rest before it lands.
            alpha = (0.25f + 0.75f * progress).coerceIn(0f, 1f)
            translationY = (1f - progress) * 12.dp.toPx()
            val scale = 0.985f + 0.015f * progress
            scaleX = scale
            scaleY = scale
        }
    } else {
        Modifier
    }
    Box(modifier = modifier.then(revealLayer)) {
        content()
    }
}

/**
 * Obvious, tactile click feedback for any clickable surface.
 *
 * On finger-down the element springs to [pressedScale] and [pressedAlpha]
 * while a ripple-like highlight blooms from the exact touch point, clipped to
 * [shape] (pass the surface's own shape for an exact fit; the default is a
 * generously rounded rect that stays inside pills, chips and cards). On
 * release the spring overshoots a hair past rest, so every tap visibly pops.
 *
 * The modifier only *observes* pointer events (`requireUnconsumed = false`),
 * so it composes with `clickable`, `combinedClickable`, `selectable` and
 * `Surface(onClick)` without changing their behaviour, ripple or semantics.
 *
 * Performance: progress lives in an [Animatable] read inside the graphics
 * layer and draw phase, so press frames invalidate only this element's layer
 * — no recomposition, no layout. Reduced motion / low-performance devices get
 * an instant static highlight with no scale or movement, so the tap is still
 * clearly acknowledged without animating anything.
 */
fun Modifier.rockPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.945f,
    pressedAlpha: Float = 0.86f,
    shape: Shape? = null,
    highlightColor: Color? = null,
): Modifier = composed {
    // Hooks must run unconditionally and in the same order on every
    // recomposition. Returning early when [enabled] was false changed the
    // slot table when a button became enabled/disabled (Send, refresh-rate
    // availability, clickable cards), which can close the app on that tap.
    // [enabled] now only gates the effect, never hook execution.
    val enabledNow by rememberUpdatedState(enabled)
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val animate = motion.animatePress && !reduceMotion
    val highlight = highlightColor ?: MaterialTheme.colorScheme.primary

    var pressed by remember { mutableStateOf(false) }
    var pressOrigin by remember { mutableStateOf<Offset?>(null) }
    val progress = remember { Animatable(0f) }
    LaunchedEffect(enabled) {
        if (!enabled) pressed = false
    }
    LaunchedEffect(pressed, animate, enabled) {
        if (!enabled) {
            progress.snapTo(0f)
        } else if (!animate) {
            progress.snapTo(if (pressed) 1f else 0f)
        } else {
            progress.animateTo(
                targetValue = if (pressed) 1f else 0f,
                animationSpec = if (pressed) RockMotion.pressIn(motion) else RockMotion.pressOut(motion),
            )
        }
    }

    this
        .graphicsLayer {
            if (animate && enabledNow) {
                val p = progress.value
                val scale = 1f - (1f - pressedScale) * p
                scaleX = scale
                scaleY = scale
                alpha = (1f - (1f - pressedAlpha) * p).coerceIn(0f, 1f)
            }
        }
        .drawWithContent {
            drawContent()
            if (!enabledNow) return@drawWithContent
            val p = progress.value.coerceIn(0f, 1f)
            if (p <= 0.01f) return@drawWithContent
            val inset = 1.dp.toPx()
            val rect = RoundRect(
                left = inset,
                top = inset,
                right = size.width - inset,
                bottom = size.height - inset,
                cornerRadius = pressCornerRadius(shape, size, layoutDirection),
            )
            val clip = Path().apply { addRoundRect(rect) }
            clipPath(clip) {
                // Ripple-like bloom from the touch point.
                val origin = pressOrigin ?: center
                val maxRadius = maxOf(size.width, size.height) * 0.75f
                drawCircle(
                    color = highlight.copy(alpha = 0.16f * p),
                    radius = maxRadius * (0.22f + 0.78f * p),
                    center = origin,
                )
                // Even wash so the whole surface reads as pressed, not just
                // the bloom, plus a bright inner edge for small controls.
                drawRect(color = highlight.copy(alpha = 0.07f * p))
                drawRoundRect(
                    color = highlight.copy(alpha = 0.38f * p),
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    cornerRadius = rect.topLeftCornerRadius,
                    style = Stroke(width = 1.5.dp.toPx()),
                )
            }
        }
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                if (!enabledNow) return@awaitEachGesture
                pressOrigin = down.position
                pressed = true
                try {
                    // Observe (never consume) until the finger lifts; dragging
                    // past touch slop — e.g. starting a scroll — releases the
                    // highlight so lists do not stay lit while scrolling.
                    var released = false
                    while (!released) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id }
                        when {
                            change == null || !change.pressed -> released = true
                            (change.position - down.position).getDistance() >
                                viewConfiguration.touchSlop -> pressed = false
                        }
                    }
                } finally {
                    pressed = false
                }
            }
        }
}

/** Corner radius of [shape] at [size], or a safe default that fits inside common surfaces. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.pressCornerRadius(
    shape: Shape?,
    size: Size,
    layoutDirection: LayoutDirection,
): CornerRadius {
    val outline = shape?.createOutline(size, layoutDirection, this)
    return when (outline) {
        is Outline.Rounded -> outline.roundRect.topLeftCornerRadius
        is Outline.Rectangle -> CornerRadius.Zero
        else -> {
            // No shape given (or a generic path): round generously but cap it
            // so large cards keep a card-like corner. A more-rounded overlay
            // inscribed in the same bounds can never spill past the surface.
            val radius = minOf(size.minDimension / 2f, 28.dp.toPx())
            CornerRadius(radius, radius)
        }
    }
}

/**
 * Direction-aware screen/content transition built on [RockMotion]'s screen
 * tokens. Use for in-screen page swaps; navigation graphs can pass
 * [RockMotion.screenEnter]/[RockMotion.screenExit] (and the pop pair)
 * directly to `NavHost`. Reduced motion collapses to an instant cut.
 */
@Composable
fun <T> RockScreenTransition(
    targetState: T,
    modifier: Modifier = Modifier,
    forward: Boolean = true,
    content: @Composable (T) -> Unit,
) {
    val motion = LocalRockMotion.current
    val config = if (LocalReduceMotion.current && !motion.reduceMotion) {
        motion.copy(reduceMotion = true)
    } else {
        motion
    }
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            val enter = if (forward) RockMotion.screenEnter(config) else RockMotion.screenPopEnter(config)
            val exit = if (forward) RockMotion.screenExit(config) else RockMotion.screenPopExit(config)
            enter togetherWith exit using SizeTransform(clip = false)
        },
        label = "rock screen transition",
    ) { state -> content(state) }
}

/** Fade-through swap for same-level content (tabs, filters, segmented modes). */
@Composable
fun <T> RockFadeThrough(
    targetState: T,
    modifier: Modifier = Modifier,
    content: @Composable (T) -> Unit,
) {
    val motion = LocalRockMotion.current
    val config = if (LocalReduceMotion.current && !motion.reduceMotion) {
        motion.copy(reduceMotion = true)
    } else {
        motion
    }
    AnimatedContent(
        targetState = targetState,
        modifier = modifier,
        transitionSpec = {
            RockMotion.fadeThroughEnter(config) togetherWith
                RockMotion.fadeThroughExit(config) using SizeTransform(clip = false)
        },
        label = "rock fade through",
    ) { state -> content(state) }
}

/** Convenience shape for press highlights on pill-shaped controls. */
val RockPillPressShape: Shape = RoundedCornerShape(percent = 50)
