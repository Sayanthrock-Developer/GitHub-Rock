package com.sayanthrock.githubrock.ui.motion

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Lightweight entrance motion for cards, headers and list rows.
 *
 * Content is always composed (only alpha/offset animate) so accessibility
 * semantics and UI tests never lose nodes while the reveal is in flight.
 * The stagger is capped at six steps to keep long feeds fast.
 */
@Composable
fun RockReveal(
    index: Int = 0,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val motion = LocalRockMotion.current
    val animate = motion.animateReveals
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
        animationSpec = tween(
            durationMillis = if (animate) motion.duration(RockMotion.Standard) else 0,
            easing = FastOutSlowInEasing,
        ),
        label = "rock reveal",
    )
    // Skip the render layer entirely when motion is off (accessibility, battery
    // saver, low-RAM device). This keeps long feeds cheap on slow phones.
    val revealLayer = if (animate) {
        Modifier.graphicsLayer {
            alpha = 0.35f + 0.65f * progress
            translationY = (1f - progress) * 10.dp.toPx()
        }
    } else {
        Modifier
    }
    Box(modifier = modifier.then(revealLayer)) {
        content()
    }
}

/**
 * Subtle press-down feedback that observes pointer events without consuming
 * them, so it composes with `clickable`, `combinedClickable` and `Surface`
 * click handlers without changing their behaviour.
 */
fun Modifier.rockPressScale(
    enabled: Boolean = true,
    pressedScale: Float = 0.975f,
): Modifier = composed {
    val motion = LocalRockMotion.current
    val animate = enabled && motion.animatePress
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (pressed && animate) pressedScale else 1f,
        animationSpec = RockMotion.press(motion),
        label = "rock press scale",
    )
    if (!animate) {
        this
    } else {
        this
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
        .pointerInput(animate) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false)
                pressed = true
                waitForUpOrCancellation()
                pressed = false
            }
        }
    }
}
