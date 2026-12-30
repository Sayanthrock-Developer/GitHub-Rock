package com.sayanthrock.githubrock.ui.components

import com.sayanthrock.githubrock.ui.theme.RockRadius

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.FlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sayanthrock.githubrock.ui.motion.LocalRockMotion
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Pure scrollbar maths for [RockScrollArea] / [RockLazyScrollArea].
 * Kept free of Compose types so the thumb size, position and fade timing
 * can be unit tested on the JVM.
 */
object RockScrollbarLogic {
    /** Smallest thumb, as a fraction of the track, so very long content stays visible. */
    const val MinThumbFraction = 0.08f

    /** How long the thumb stays fully visible after scrolling stops. */
    const val IdleDelayMillis = 900L

    /** Brief hint flash when scrollable content first appears. */
    const val HintDelayMillis = 1_200L

    data class Thumb(
        /** Thumb height as a fraction (0..1) of the track height. */
        val sizeFraction: Float,
        /** Thumb top as a fraction (0..1 - sizeFraction) of the track height. */
        val offsetFraction: Float,
    )

    /**
     * Thumb for exact scroll metrics, or null when the content fits the
     * viewport and no scrollbar should be shown at all.
     */
    fun thumb(
        viewportPx: Float,
        contentPx: Float,
        scrollPx: Float,
        minThumbFraction: Float = MinThumbFraction,
    ): Thumb? {
        if (viewportPx <= 0f || contentPx <= viewportPx) return null
        val size = (viewportPx / contentPx)
            .coerceIn(minThumbFraction.coerceIn(0f, 1f), 1f)
        val progress = (scrollPx / (contentPx - viewportPx)).coerceIn(0f, 1f)
        return Thumb(sizeFraction = size, offsetFraction = progress * (1f - size))
    }

    /**
     * Thumb for a lazy list, whose total height is not known up front.
     * Content height is estimated from the average visible item height,
     * which is exact for uniform rows (language pickers, log lines).
     */
    fun lazyThumb(
        totalItems: Int,
        firstVisibleIndex: Int,
        firstVisibleOffsetPx: Int,
        averageItemPx: Float,
        viewportPx: Float,
        minThumbFraction: Float = MinThumbFraction,
    ): Thumb? {
        if (totalItems <= 0 || averageItemPx <= 0f) return null
        return thumb(
            viewportPx = viewportPx,
            contentPx = averageItemPx * totalItems,
            scrollPx = firstVisibleIndex.coerceAtLeast(0) * averageItemPx +
                firstVisibleOffsetPx.coerceAtLeast(0),
            minThumbFraction = minThumbFraction,
        )
    }

    /** Fade duration; reduced motion removes the animation entirely. */
    fun fadeDurationMillis(reduceMotion: Boolean): Int = if (reduceMotion) 0 else 260
}

/**
 * Native Compose scroll area: a vertically scrolling column with a thin,
 * themed scrollbar thumb that appears while scrolling (and briefly when
 * scrollable content first appears), then fades out when idle.
 *
 * Scrolling itself is the platform [verticalScroll] with its default smooth
 * fling/momentum — no custom physics and no per-item effects, so long text
 * stays cheap. The thumb is drawn in the draw phase only; scrolling does
 * not recompose the content.
 *
 * @param maxHeight caps the visible height (the classic scroll-area
 * behaviour); null lets the parent constraints decide.
 * @param shape rounded clipping applied to the whole area, thumb included.
 */
@Composable
fun RockScrollArea(
    modifier: Modifier = Modifier,
    state: ScrollState = rememberScrollState(),
    maxHeight: Dp? = null,
    shape: Shape = RoundedCornerShape(RockRadius.md),
    scrollbarColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    flingBehavior: FlingBehavior? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val color = scrollbarColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val alpha = rememberRockScrollbarAlpha(
        key = state,
        isScrollInProgress = { state.isScrollInProgress },
        hasScrollableContent = { state.maxValue in 1 until Int.MAX_VALUE },
    )
    Box(
        modifier = modifier
            .then(if (maxHeight != null) Modifier.heightIn(max = maxHeight) else Modifier)
            .clip(shape)
            .rockScrollbarThumb(color = color, alpha = alpha) {
                val max = state.maxValue
                if (max <= 0 || max == Int.MAX_VALUE) {
                    null
                } else {
                    RockScrollbarLogic.thumb(
                        viewportPx = size.height,
                        contentPx = size.height + max,
                        scrollPx = state.value.toFloat(),
                    )
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(state = state, flingBehavior = flingBehavior)
                .padding(contentPadding)
                // Keep text clear of the overlay thumb.
                .padding(end = 8.dp),
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

/**
 * Lazy-list twin of [RockScrollArea] for long dialog/sheet lists and log
 * lines, where composing every row up front would be wasteful. Same thin
 * fading thumb; size/position are estimated from visible rows (see
 * [RockScrollbarLogic.lazyThumb]).
 *
 * @param listModifier extra modifiers for the inner list itself, e.g. a
 * horizontal scroll or fillMaxSize inside a full-screen dialog.
 */
@Composable
fun RockLazyScrollArea(
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    maxHeight: Dp? = null,
    shape: Shape = RoundedCornerShape(RockRadius.md),
    scrollbarColor: Color? = null,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    verticalArrangement: Arrangement.Vertical = Arrangement.Top,
    listModifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    val color = scrollbarColor ?: MaterialTheme.colorScheme.onSurfaceVariant
    val alpha = rememberRockScrollbarAlpha(
        key = state,
        isScrollInProgress = { state.isScrollInProgress },
        hasScrollableContent = { state.canScrollForward || state.canScrollBackward },
    )
    Box(
        modifier = modifier
            .then(if (maxHeight != null) Modifier.heightIn(max = maxHeight) else Modifier)
            .clip(shape)
            .rockScrollbarThumb(color = color, alpha = alpha) {
                val info = state.layoutInfo
                val visible = info.visibleItemsInfo
                if (visible.isEmpty()) {
                    null
                } else {
                    RockScrollbarLogic.lazyThumb(
                        totalItems = info.totalItemsCount,
                        firstVisibleIndex = state.firstVisibleItemIndex,
                        firstVisibleOffsetPx = state.firstVisibleItemScrollOffset,
                        averageItemPx = visible.sumOf { it.size }.toFloat() / visible.size,
                        viewportPx = info.viewportSize.height.toFloat(),
                    )
                }
            },
    ) {
        LazyColumn(
            state = state,
            modifier = listModifier.padding(end = 8.dp),
            contentPadding = contentPadding,
            verticalArrangement = verticalArrangement,
            content = content,
        )
    }
}

/**
 * Thumb opacity: visible while scrolling, fading out after an idle delay.
 * A short hint flash runs once scrollable content first appears so users
 * can tell the area scrolls. Reduced motion makes the fade instant.
 */
@Composable
private fun rememberRockScrollbarAlpha(
    key: Any,
    isScrollInProgress: () -> Boolean,
    hasScrollableContent: () -> Boolean,
): State<Float> {
    val reduceMotion = LocalRockMotion.current.reduceMotion
    var active by remember(key) { mutableStateOf(false) }
    LaunchedEffect(key) {
        coroutineScope {
            launch {
                snapshotFlow { isScrollInProgress() }.collect { scrolling ->
                    if (scrolling) {
                        active = true
                    } else {
                        delay(RockScrollbarLogic.IdleDelayMillis)
                        if (!isScrollInProgress()) active = false
                    }
                }
            }
            launch {
                snapshotFlow { hasScrollableContent() }.first { it }
                active = true
                delay(RockScrollbarLogic.HintDelayMillis)
                if (!isScrollInProgress()) active = false
            }
        }
    }
    return animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(
            durationMillis = RockScrollbarLogic.fadeDurationMillis(reduceMotion),
        ),
        label = "rockScrollbarAlpha",
    )
}

/** Draws the thin rounded thumb over the content; reads scroll state in the draw phase only. */
private fun Modifier.rockScrollbarThumb(
    color: Color,
    alpha: State<Float>,
    thumb: androidx.compose.ui.graphics.drawscope.DrawScope.() -> RockScrollbarLogic.Thumb?,
): Modifier = drawWithContent {
    drawContent()
    val opacity = alpha.value
    if (opacity <= 0.01f) return@drawWithContent
    val metrics = thumb() ?: return@drawWithContent
    val trackInset = 4.dp.toPx()
    val trackHeight = (size.height - trackInset * 2).coerceAtLeast(0f)
    if (trackHeight <= 0f) return@drawWithContent
    val thumbWidth = 4.dp.toPx()
    val thumbHeight = (trackHeight * metrics.sizeFraction).coerceAtLeast(thumbWidth)
    drawRoundRect(
        color = color.copy(alpha = 0.55f * opacity),
        topLeft = Offset(
            x = size.width - thumbWidth - 2.dp.toPx(),
            y = trackInset + trackHeight * metrics.offsetFraction,
        ),
        size = Size(width = thumbWidth, height = thumbHeight),
        cornerRadius = CornerRadius(thumbWidth / 2f, thumbWidth / 2f),
    )
}
