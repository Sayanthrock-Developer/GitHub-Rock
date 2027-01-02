package com.sayanthrock.githubrock.ui.motion

import android.content.Context
import android.graphics.Shader
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.TargetedFlingBehavior
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.ScrollScope
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.sayanthrock.githubrock.core.translation.tr
import com.sayanthrock.githubrock.ui.icons.RockIcon
import com.sayanthrock.githubrock.ui.icons.vector
import com.sayanthrock.githubrock.ui.theme.LocalLiquidGlass
import com.sayanthrock.githubrock.ui.theme.LocalReduceMotion
import com.sayanthrock.githubrock.ui.theme.RockRadius
import com.sayanthrock.githubrock.ui.theme.RockSpacing
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// 6. Phone tilt sensor specular highlight
// ---------------------------------------------------------------------------

/** Normalized device tilt vector `(-1..1, -1..1)` driving glass highlights. */
val LocalTiltSpecular = compositionLocalOf<State<Offset>> { mutableStateOf(Offset(0.18f, -0.22f)) }

/**
 * Registers one lifecycle-aware gravity/accelerometer listener at the app root
 * and publishes a smoothed specular light offset via [LocalTiltSpecular].
 * Falls back gracefully on devices without motion sensors or when motion is reduced.
 */
@Composable
fun ProvideTiltSpecular(
    enabled: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val reduceMotion = LocalReduceMotion.current || LocalRockMotion.current.reduceMotion
    val active = enabled && !reduceMotion
    val tiltState = remember { mutableStateOf(Offset(0.18f, -0.22f)) }

    DisposableEffect(context, lifecycleOwner, active) {
        if (!active) {
            tiltState.value = Offset(0.18f, -0.22f)
            return@DisposableEffect onDispose {}
        }
        val manager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
            ?: manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (manager == null || sensor == null) {
            return@DisposableEffect onDispose {}
        }

        var smoothX = tiltState.value.x
        var smoothY = tiltState.value.y
        var registered = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val (nx, ny) = FluidDesignMath.normalizedTilt(
                    accelX = event.values.getOrElse(0) { 0f },
                    accelY = event.values.getOrElse(1) { 0f },
                )
                val nextX = FluidDesignMath.smoothTilt(smoothX, nx)
                val nextY = FluidDesignMath.smoothTilt(smoothY, ny)
                if (abs(nextX - smoothX) > 0.01f || abs(nextY - smoothY) > 0.01f) {
                    smoothX = nextX
                    smoothY = nextY
                    tiltState.value = Offset(nextX, nextY)
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun register() {
            if (!registered) {
                registered = runCatching {
                    manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)
                }.getOrDefault(false)
            }
        }

        fun unregister() {
            if (registered) {
                runCatching { manager.unregisterListener(listener) }
                registered = false
            }
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> unregister()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    CompositionLocalProvider(LocalTiltSpecular provides tiltState, content = content)
}

/** Draw-phase specular glass sheen that glides with the phone's tilt sensor. */
fun Modifier.tiltGlassHighlight(
    enabled: Boolean = true,
    strength: Float = 1f,
): Modifier = composed {
    if (!enabled) return@composed this
    val tiltState = LocalTiltSpecular.current
    val liquid = LocalLiquidGlass.current
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val glintColor = if (dark) Color.White else scheme.primary
    val baseAlpha = (if (liquid) 0.22f else 0.10f) * strength
    drawWithContent {
        drawContent()
        if (size.width <= 0f || size.height <= 0f) return@drawWithContent
        val tilt = tiltState.value
        val cx = size.width * (0.5f + tilt.x * 0.42f)
        val cy = size.height * (0.34f + tilt.y * 0.34f)
        val radius = size.maxDimension * 0.82f
        if (radius <= 0f) return@drawWithContent
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    glintColor.copy(alpha = baseAlpha),
                    scheme.tertiary.copy(alpha = baseAlpha * 0.28f),
                    Color.Transparent,
                ),
                center = Offset(cx, cy),
                radius = radius,
            )
        )
    }
}

// ---------------------------------------------------------------------------
// 2. Variable top-edge header blur (0 to 20px, strongest near top edge)
// ---------------------------------------------------------------------------

/**
 * Wraps scrollable screen content and pins a floating header whose backdrop
 * blurs progressively from `0px` (at rest / lower edge) to `20px` (scrolled /
 * top edge). Uses true Compose `GraphicsLayer` + `RenderEffect` on Android 12+
 * with a multi-stop frosted gradient fallback on API 29-30.
 */
@Composable
fun RockProgressiveBlurHeaderBox(
    scrollOffsetPx: () -> Float,
    modifier: Modifier = Modifier,
    headerContent: @Composable BoxScope.() -> Unit,
    bodyContent: @Composable BoxScope.() -> Unit,
) {
    val motion = LocalRockMotion.current
    val density = LocalDensity.current
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val liquidGlass = LocalLiquidGlass.current
    val canHardwareBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !motion.lowPerformance && !motion.reduceMotion && liquidGlass
    val bands = 2
    val blurEffects = remember {
        listOf(5f, 10f, 15f, 20f).associateWith { radius ->
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                android.graphics.RenderEffect
                    .createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
                    .asComposeRenderEffect()
            } else {
                null
            }
        }
    }

    var headerHeightPx by remember { mutableFloatStateOf(0f) }
    val contentLayer = if (canHardwareBlur) androidx.compose.runtime.key(canHardwareBlur) { rememberGraphicsLayer() } else null
    val bandLayers = if (canHardwareBlur) {
        androidx.compose.runtime.key(canHardwareBlur) {
            List(bands) { rememberGraphicsLayer() }
        }
    } else {
        emptyList()
    }
    val tiltState = LocalTiltSpecular.current

    Box(modifier = modifier.fillMaxSize()) {
        // Scrollable screen body (recorded into contentLayer for API 31+ progressive blur).
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (contentLayer != null) {
                        Modifier.drawWithContent {
                            contentLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(contentLayer)
                        }
                    } else {
                        Modifier
                    }
                ),
            content = bodyContent,
        )

        // Progressive blurred top-edge backdrop: strongest at the top edge, 0px below header.
        if (headerHeightPx > 0f) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(with(density) { headerHeightPx.toDp() })
                    .drawBehind {
                        val maxBlurPx = FluidDesignMath.headerBlurRadiusPx(scrollOffsetPx())
                        if (maxBlurPx <= 0.25f) return@drawBehind
                        val scrollProgress = (maxBlurPx / FluidDesignMath.MAX_HEADER_BLUR_PX).coerceIn(0f, 1f)
                        val bandRadii = FluidDesignMath.headerBlurBandRadii(maxBlurPx, bands)

                        if (canHardwareBlur && contentLayer != null && bandLayers.size == bands) {
                            val bandHeight = size.height / bands.toFloat()
                            for (i in 0 until bands) {
                                val r = bandRadii[i]
                                if (r < 0.5f) continue
                                val top = i * bandHeight
                                val sliceLayer = bandLayers[i]
                                sliceLayer.clip = true
                                val quantizedRadius = when {
                                    r <= 7.5f -> 5f
                                    r <= 12.5f -> 10f
                                    r <= 17.5f -> 15f
                                    else -> 20f
                                }
                                sliceLayer.renderEffect = blurEffects[quantizedRadius]
                                clipRect(left = 0f, top = top, right = size.width, bottom = top + bandHeight + 1f) {
                                    sliceLayer.record {
                                        drawLayer(contentLayer)
                                    }
                                    drawLayer(sliceLayer)
                                }
                            }
                        }

                        // Soft tonal progressive wash fading toward transparent at the lower edge.
                        val washTop = scheme.background.copy(alpha = (if (dark) 0.78f else 0.84f) * scrollProgress)
                        val washMid = scheme.background.copy(alpha = (if (dark) 0.36f else 0.42f) * scrollProgress)
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(washTop, washMid, Color.Transparent),
                            )
                        )
                        // Subtle bottom specular hairline driven by tilt light.
                        val tilt = tiltState.value
                        val hairlineCenter = (0.5f + tilt.x * 0.35f).coerceIn(0.15f, 0.85f)
                        drawLine(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    (if (dark) Color.White else scheme.primary).copy(alpha = 0.20f * scrollProgress),
                                    Color.Transparent,
                                ),
                                startX = size.width * (hairlineCenter - 0.38f),
                                endX = size.width * (hairlineCenter + 0.38f),
                            ),
                            start = Offset(0f, size.height - 0.75.dp.toPx()),
                            end = Offset(size.width, size.height - 0.75.dp.toPx()),
                            strokeWidth = 0.75.dp.toPx(),
                        )
                    }
            )
        }

        // Pinned crisp header controls rendered cleanly above the progressive blur layer.
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { headerHeightPx = it.height.toFloat() }
                .zIndex(2f),
            content = headerContent,
        )
    }
}

/** Compact Material 3 Expressive pinned header bar paired with [RockProgressiveBlurHeaderBox]. */
@Composable
fun RockFloatingHeaderBar(
    title: String,
    scrollOffsetPx: () -> Float,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val density = LocalDensity.current
    val compactProgress = (FluidDesignMath.headerBlurRadiusPx(scrollOffsetPx()) / FluidDesignMath.MAX_HEADER_BLUR_PX)
        .coerceIn(0f, 1f)
    val verticalPad by animateDpAsState(
        targetValue = if (compactProgress > 0.35f) RockSpacing.xs else RockSpacing.sm,
        animationSpec = tween(160),
        label = "floatingHeaderPad",
    )
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = RockSpacing.screen, vertical = verticalPad),
        horizontalArrangement = Arrangement.spacedBy(RockSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(if (compactProgress > 0.5f) 0.dp else 2.dp),
        ) {
            if (!eyebrow.isNullOrBlank() && compactProgress < 0.7f) {
                Text(
                    text = eyebrow.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = (1f - compactProgress * 1.4f).coerceIn(0f, 1f)),
                    maxLines = 1,
                )
            }
            Text(
                text = title,
                style = if (compactProgress > 0.45f) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank() && compactProgress < 0.5f) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(
                        alpha = (1f - compactProgress * 2f).coerceIn(0f, 1f),
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.heightIn(max = with(density) { (18f * (1f - compactProgress)).dp }),
                )
            }
        }
        trailing?.invoke()
    }
}

// ---------------------------------------------------------------------------
// 5. Half-speed elastic overscroll past the edge + spring back
// ---------------------------------------------------------------------------

/**
 * Intercepts drag past the edge of a scrollable list or carousel, pulls at
 * half speed (`0.5x`) with asymptotic damping, and springs smoothly back to
 * `0` when the user lets go. Uses render-layer translation only (zero relayout).
 */
fun Modifier.elasticOverscroll(
    orientation: Orientation = Orientation.Vertical,
    maxPullPx: Float = FluidDesignMath.DEFAULT_MAX_OVERSCROLL_PX,
    resistance: Float = FluidDesignMath.DEFAULT_OVERSCROLL_RESISTANCE,
): Modifier = composed {
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val scope = rememberCoroutineScope()
    val rawPull = remember { mutableFloatStateOf(0f) }
    val visualOffset = remember { Animatable(0f) }
    val connection = remember(orientation, maxPullPx, resistance, reduceMotion) {
        object : NestedScrollConnection {
            private fun axisValue(offset: Offset): Float =
                if (orientation == Orientation.Vertical) offset.y else offset.x

            private fun axisOffset(value: Float): Offset =
                if (orientation == Orientation.Vertical) Offset(0f, value) else Offset(value, 0f)

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (reduceMotion || source != NestedScrollSource.UserInput) return Offset.Zero
                val currentRaw = rawPull.floatValue
                if (currentRaw == 0f) return Offset.Zero
                val delta = axisValue(available)
                // Only intercept when pulling back toward the rest boundary.
                if (delta * currentRaw >= 0f) return Offset.Zero
                val nextRaw = if (abs(delta) >= abs(currentRaw)) 0f else currentRaw + delta
                val consumed = nextRaw - currentRaw
                rawPull.floatValue = nextRaw
                val mapped = FluidDesignMath.elasticOverscrollOffset(nextRaw, maxPullPx, resistance)
                scope.launch { visualOffset.snapTo(mapped) }
                return axisOffset(consumed)
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (reduceMotion || source != NestedScrollSource.UserInput) return Offset.Zero
                val delta = axisValue(available)
                if (abs(delta) < 0.01f) return Offset.Zero
                rawPull.floatValue += delta
                val mapped = FluidDesignMath.elasticOverscrollOffset(rawPull.floatValue, maxPullPx, resistance)
                scope.launch { visualOffset.snapTo(mapped) }
                return axisOffset(delta)
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                if (rawPull.floatValue != 0f || visualOffset.value != 0f) {
                    rawPull.floatValue = 0f
                    visualOffset.animateTo(
                        targetValue = 0f,
                        animationSpec = spring(
                            dampingRatio = 0.66f,
                            stiffness = 380f,
                        ),
                    )
                }
                return super.onPostFling(consumed, available)
            }
        }
    }

    this
        .nestedScroll(connection)
        .graphicsLayer {
            if (!reduceMotion) {
                val shift = visualOffset.value
                if (orientation == Orientation.Vertical) {
                    translationY = shift
                } else {
                    translationX = shift
                }
            }
        }
}

/** Disables platform stretch overscroll inside a scope so [elasticOverscroll] owns the pull cleanly. */
@Composable
fun ProvideNoPlatformOverscroll(content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalOverscrollFactory provides null, content = content)
}

// ---------------------------------------------------------------------------
// 4. Flick-velocity card snap fling behavior
// ---------------------------------------------------------------------------

/**
 * Custom [TargetedFlingBehavior] for horizontal card carousels that uses the user's
 * flick velocity to choose which card to land on (fast flick skips multiple
 * cards proportionally; gentle drag settles cleanly to the nearest card).
 */
@Composable
fun rememberVelocitySnapFlingBehavior(pagerState: PagerState): TargetedFlingBehavior {
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    return remember(pagerState, reduceMotion) {
        object : TargetedFlingBehavior {
            override suspend fun ScrollScope.performFling(
                initialVelocity: Float,
                onRemainingDistanceUpdated: (Float) -> Unit,
            ): Float {
                val pageWidth = pagerState.layoutInfo.pageSize.toFloat().coerceAtLeast(1f)
                val targetPage = FluidDesignMath.velocityTargetPage(
                    currentPage = pagerState.currentPage,
                    pageCount = pagerState.pageCount,
                    currentPageOffsetFraction = pagerState.currentPageOffsetFraction,
                    velocityPxPerSec = initialVelocity,
                    pageWidthPx = pageWidth,
                )
                val distancePx = (targetPage - (pagerState.currentPage + pagerState.currentPageOffsetFraction)) * pageWidth
                onRemainingDistanceUpdated(distancePx)
                pagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = if (reduceMotion) {
                        tween(0)
                    } else {
                        spring(
                            dampingRatio = 0.80f,
                            stiffness = 390f,
                        )
                    },
                )
                onRemainingDistanceUpdated(0f)
                return 0f
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 7. Menu that grows out of the tapped button and closes back into it
// ---------------------------------------------------------------------------

/**
 * Material 3 Expressive popup menu that originates directly from the tapped
 * button anchor and springs back into that exact button corner when closed.
 */
@Composable
fun RockOriginMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    origin: TransformOrigin = TransformOrigin(0.18f, 0f),
    content: @Composable ColumnScope.() -> Unit,
) {
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val expandedState = remember { MutableTransitionState(false) }
    expandedState.targetState = expanded

    if (expandedState.currentState || expandedState.targetState) {
        Popup(
            alignment = Alignment.TopStart,
            offset = IntOffset(0, 8),
            onDismissRequest = onDismissRequest,
            properties = PopupProperties(focusable = true),
        ) {
            AnimatedVisibility(
                visibleState = expandedState,
                enter = if (reduceMotion) {
                    fadeIn(tween(0))
                } else {
                    scaleIn(
                        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
                        initialScale = 0.16f,
                        transformOrigin = origin,
                    ) + fadeIn(tween(110))
                },
                exit = if (reduceMotion) {
                    fadeOut(tween(0))
                } else {
                    scaleOut(
                        animationSpec = tween(150, easing = FastOutLinearInEasing),
                        targetScale = 0.14f,
                        transformOrigin = origin,
                    ) + fadeOut(tween(120))
                },
            ) {
                Surface(
                    modifier = modifier
                        .width(IntrinsicSize.Max)
                        .widthIn(min = 196.dp, max = 300.dp)
                        .clip(RoundedCornerShape(RockRadius.lg))
                        .tiltGlassHighlight(strength = 0.85f),
                    shape = RoundedCornerShape(RockRadius.lg),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                    shadowElevation = 12.dp,
                    tonalElevation = 4.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                        content = content,
                    )
                }
            }
        }
    }
}

@Composable
fun RockOriginMenuItem(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    selected: Boolean = false,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp),
        shape = RoundedCornerShape(RockRadius.md),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f) else Color.Transparent,
        contentColor = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (selected) {
                Icon(
                    imageVector = RockIcon.Check.vector(),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 8. Droplet switch knob (squash & stretch while sliding)
// ---------------------------------------------------------------------------

/**
 * Material 3 Expressive switch whose thumb squashes and stretches like a
 * liquid droplet as it slides between off and on. Exposes standard [Role.Switch]
 * semantics and a 48dp minimum touch target.
 */
@Composable
fun RockDropSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val tiltState = LocalTiltSpecular.current
    val scheme = MaterialTheme.colorScheme

    LaunchedEffect(checked, reduceMotion) {
        val target = if (checked) 1f else 0f
        if (reduceMotion) {
            progress.snapTo(target)
        } else {
            progress.animateTo(
                targetValue = target,
                animationSpec = spring(
                    dampingRatio = 0.62f,
                    stiffness = 380f,
                ),
            )
        }
    }

    val trackColor by animateColorAsState(
        targetValue = when {
            !enabled && checked -> scheme.onSurface.copy(alpha = 0.16f)
            !enabled -> scheme.surfaceContainerHighest.copy(alpha = 0.45f)
            checked -> scheme.primary
            else -> scheme.surfaceContainerHighest
        },
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "dropSwitchTrack",
    )
    val trackBorder by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.outlineVariant.copy(alpha = 0.35f)
            checked -> scheme.primary
            else -> scheme.outline.copy(alpha = 0.65f)
        },
        animationSpec = tween(if (reduceMotion) 0 else 180),
        label = "dropSwitchBorder",
    )
    val thumbColor by animateColorAsState(
        targetValue = when {
            !enabled -> scheme.onSurface.copy(alpha = 0.38f)
            checked -> scheme.onPrimary
            else -> scheme.outline
        },
        animationSpec = tween(if (reduceMotion) 0 else 160),
        label = "dropSwitchThumb",
    )

    val trackWidth = 54.dp
    val trackHeight = 32.dp
    val thumbBase = 24.dp
    val thumbPadding = 4.dp

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .widthIn(min = 54.dp)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = { next ->
                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                    onCheckedChange(next)
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(width = trackWidth, height = trackHeight)
                .clip(CircleShape)
                .background(trackColor)
                .border(BorderStroke(1.5.dp, trackBorder), CircleShape)
                .padding(thumbPadding),
            contentAlignment = Alignment.CenterStart,
        ) {
            val travelPx = with(LocalDensity.current) { (trackWidth - thumbBase - thumbPadding * 2).toPx() }
            Box(
                modifier = Modifier
                    .size(thumbBase)
                    .graphicsLayer {
                        val p = progress.value
                        val metrics = if (reduceMotion) {
                            FluidDesignMath.DropletKnobMetrics(1f, 1f, 0f)
                        } else {
                            FluidDesignMath.dropletKnobMetrics(p, progress.velocity)
                        }
                        translationX = p * travelPx
                        scaleX = metrics.scaleX
                        scaleY = metrics.scaleY
                    }
                    .clip(CircleShape)
                    .background(thumbColor)
                    .drawWithContent {
                        drawContent()
                        // Subtle droplet specular highlight tracking phone tilt.
                        val tilt = tiltState.value
                        val hx = size.width * (0.42f + tilt.x * 0.22f)
                        val hy = size.height * (0.34f + tilt.y * 0.22f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                                center = Offset(hx, hy),
                                radius = size.minDimension * 0.48f,
                            )
                        )
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (checked) {
                    Icon(
                        imageVector = RockIcon.Check.vector(),
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = scheme.primary,
                    )
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// 9. Hold-to-Book 1s liquid fill button (early release drains smoothly)
// ---------------------------------------------------------------------------

/**
 * Interactive pill button that fills smoothly over 1 second while held.
 * Releasing early drains the liquid fill proportionally back to zero.
 * Completing the 1s hold invokes [onBooked] and triggers the Live Island.
 */
@Composable
fun RockHoldBookButton(
    booked: Boolean,
    label: String = "Book",
    bookedLabel: String = "Booked",
    itemTitle: String,
    modifier: Modifier = Modifier,
    onToggleBook: (booked: Boolean) -> Unit,
    onViewBooked: (() -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val liveIsland = LocalLiveIslandController.current
    val scope = rememberCoroutineScope()

    val fill = remember { Animatable(if (booked) 1f else 0f) }
    var holding by remember { mutableStateOf(false) }
    var burstPulse by remember { mutableFloatStateOf(0f) }
    val bookedNow by rememberUpdatedState(booked)
    val onToggleNow by rememberUpdatedState(onToggleBook)
    val onViewNow by rememberUpdatedState(onViewBooked)

    LaunchedEffect(booked) {
        if (!holding) {
            fill.animateTo(
                targetValue = if (booked) 1f else 0f,
                animationSpec = tween(if (reduceMotion) 0 else 260, easing = FastOutSlowInEasing),
            )
        }
    }

    val scale by animateFloatAsState(
        targetValue = if (holding && !reduceMotion) 0.95f else 1f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
        label = "holdBookScale",
    )

    val scheme = MaterialTheme.colorScheme
    val bookedSubtitle = tr("Booked to Library · Ready offline")
    val removedSubtitle = tr("Removed from Bookmarks")
    val viewActionLabel = tr("View")
    val description = if (booked) "$bookedLabel $itemTitle. Tap or hold to remove." else "Hold 1 second to $label $itemTitle"

    Box(
        modifier = modifier
            .heightIn(min = 48.dp)
            .graphicsLayer {
                scaleX = scale + burstPulse * 0.06f
                scaleY = scale + burstPulse * 0.06f
            }
            .clip(CircleShape)
            .background(
                if (booked) scheme.primaryContainer.copy(alpha = 0.55f)
                else scheme.surfaceContainerHigh.copy(alpha = 0.88f)
            )
            .border(
                BorderStroke(
                    width = if (booked || holding) 1.4.dp else 1.dp,
                    color = if (booked || holding) scheme.primary.copy(alpha = 0.72f)
                    else scheme.outlineVariant.copy(alpha = 0.6f),
                ),
                CircleShape,
            )
            .semantics {
                contentDescription = description
            }
            .pointerInput(itemTitle, reduceMotion, bookedSubtitle, removedSubtitle, viewActionLabel) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    if (bookedNow) {
                        // Already booked: quick tap unbooks cleanly.
                        val up = waitForUpOrCancellation()
                        if (up != null) {
                            runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                            onToggleNow(false)
                            liveIsland?.show(
                                LiveIslandPayload(
                                    title = itemTitle,
                                    subtitle = removedSubtitle,
                                    actionLabel = null,
                                    isSuccess = false,
                                )
                            )
                        }
                        return@awaitEachGesture
                    }
                    holding = true
                    var completed = false
                    var halfHapticSent = false
                    val fillJob: Job = scope.launch {
                        if (reduceMotion) {
                            delay(FluidDesignMath.HOLD_BOOK_DURATION_MS)
                            fill.snapTo(1f)
                            completed = true
                        } else {
                            fill.snapTo(0f)
                            val startNanos = System.nanoTime()
                            while (isActive && !completed) {
                                val elapsedMs = (System.nanoTime() - startNanos) / 1_000_000L
                                val p = FluidDesignMath.holdFillProgress(elapsedMs)
                                fill.snapTo(p)
                                if (p >= 0.5f && !halfHapticSent) {
                                    halfHapticSent = true
                                    runCatching { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
                                }
                                if (p >= 1f) {
                                    completed = true
                                    break
                                }
                                androidx.compose.runtime.withFrameNanos { }
                            }
                        }
                        if (completed) {
                            runCatching { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
                            onToggleNow(true)
                            burstPulse = 1f
                            liveIsland?.show(
                                LiveIslandPayload(
                                    title = itemTitle,
                                    subtitle = bookedSubtitle,
                                    actionLabel = viewActionLabel,
                                    isSuccess = true,
                                    onAction = onViewNow,
                                )
                            )
                            delay(180)
                            burstPulse = 0f
                        }
                    }

                    // Watch for early release until either finger lifts or fill completes.
                    while (!completed) {
                        val event = awaitPointerEvent()
                        val stillDown = event.changes.any { it.pressed }
                        if (!stillDown) break
                    }
                    holding = false
                    if (!completed) {
                        fillJob.cancel()
                        val current = fill.value
                        val drainMs = FluidDesignMath.holdDrainDurationMs(current)
                        scope.launch {
                            fill.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(durationMillis = drainMs, easing = FastOutSlowInEasing),
                            )
                        }
                    }
                }
            }
            .drawWithContent {
                val p = fill.value.coerceIn(0f, 1f)
                if (p > 0.002f) {
                    val fillWidth = size.width * p
                    clipRect(left = 0f, top = 0f, right = fillWidth, bottom = size.height) {
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    scheme.primary,
                                    scheme.tertiary.copy(alpha = 0.92f),
                                ),
                                startX = 0f,
                                endX = size.width,
                            ),
                            size = size,
                            cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        )
                    }
                    if (holding && p < 0.99f) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.55f),
                            radius = size.height * 0.45f,
                            center = Offset(fillWidth, size.height / 2f),
                        )
                    }
                }
                drawContent()
            },
        contentAlignment = Alignment.Center,
    ) {
        val activeInk = fill.value > 0.52f
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = if (booked) RockIcon.Favorite.vector(selected = true) else RockIcon.Favorite.vector(selected = false),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (activeInk) scheme.onPrimary else scheme.primary,
            )
            Text(
                text = when {
                    booked -> tr(bookedLabel)
                    holding -> "${(fill.value * 100).roundToInt()}%"
                    else -> tr(label)
                },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (activeInk) scheme.onPrimary else scheme.onSurface,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

// ---------------------------------------------------------------------------
// 10. Dynamic Live Island (grows into live card after booking, then shrinks back)
// ---------------------------------------------------------------------------

@Immutable
data class LiveIslandPayload(
    val title: String,
    val subtitle: String,
    val actionLabel: String? = null,
    val isSuccess: Boolean = true,
    val onAction: (() -> Unit)? = null,
    val holdMillis: Long = FluidDesignMath.LIVE_ISLAND_HOLD_MS,
)

class LiveIslandController {
    var payload by mutableStateOf<LiveIslandPayload?>(null)
        private set
    var expanded by mutableStateOf(false)
        private set
    var sequence by mutableStateOf(0)
        private set

    fun show(next: LiveIslandPayload) {
        payload = next
        expanded = true
        sequence++
    }

    fun collapse() {
        expanded = false
    }

    fun dismiss() {
        expanded = false
        payload = null
    }
}

val LocalLiveIslandController = staticCompositionLocalOf<LiveIslandController?> { null }

/**
 * Provides a root [LiveIslandController] and renders the floating glass Live
 * Island pill at the top safe edge. After booking or a live action, it springs
 * open into a rich card and then smoothly shrinks back into the compact island.
 */
@Composable
fun ProvideLiveIsland(
    content: @Composable BoxScope.() -> Unit,
) {
    val controller = remember { LiveIslandController() }
    CompositionLocalProvider(LocalLiveIslandController provides controller) {
        Box(Modifier.fillMaxSize()) {
            content()
            RockLiveIsland(
                controller = controller,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .zIndex(50f),
            )
        }
    }
}

@Composable
private fun RockLiveIsland(
    controller: LiveIslandController,
    modifier: Modifier = Modifier,
) {
    val payload = controller.payload ?: return
    val expanded = controller.expanded
    val motion = LocalRockMotion.current
    val reduceMotion = LocalReduceMotion.current || motion.reduceMotion
    val scheme = MaterialTheme.colorScheme
    val countdown = remember(controller.sequence) { Animatable(1f) }

    LaunchedEffect(controller.sequence, expanded) {
        if (expanded) {
            countdown.snapTo(1f)
            if (!reduceMotion) {
                countdown.animateTo(
                    targetValue = 0f,
                    animationSpec = tween(
                        durationMillis = payload.holdMillis.toInt(),
                        easing = LinearEasing,
                    ),
                )
            } else {
                delay(payload.holdMillis)
            }
            controller.collapse()
            delay(1_100L)
            if (!controller.expanded) controller.dismiss()
        }
    }

    val widthTarget by animateDpAsState(
        targetValue = if (expanded) 344.dp else 132.dp,
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.72f, stiffness = 360f),
        label = "liveIslandWidth",
    )
    val radiusTarget by animateDpAsState(
        targetValue = if (expanded) RockRadius.lg else RockRadius.pill,
        animationSpec = if (reduceMotion) tween(0) else spring(dampingRatio = 0.76f, stiffness = 380f),
        label = "liveIslandRadius",
    )
    val dark = scheme.background.luminance() < 0.5f

    Box(
        modifier = modifier
            .statusBarsPadding()
            .padding(top = 6.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        Surface(
            onClick = {
                if (expanded && payload.onAction != null) {
                    payload.onAction.invoke()
                    controller.collapse()
                } else {
                    controller.collapse()
                }
            },
            modifier = Modifier
                .widthIn(max = widthTarget)
                .clip(RoundedCornerShape(radiusTarget))
                .tiltGlassHighlight(strength = 1.15f),
            shape = RoundedCornerShape(radiusTarget),
            color = if (dark) Color(0xFF0A0D12).copy(alpha = 0.92f) else scheme.inverseSurface.copy(alpha = 0.95f),
            contentColor = if (dark) Color.White else scheme.inverseOnSurface,
            border = BorderStroke(
                1.dp,
                (if (payload.isSuccess) scheme.primary else Color.White).copy(alpha = 0.35f),
            ),
            shadowElevation = 14.dp,
        ) {
            Column {
                if (expanded) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Surface(
                            modifier = Modifier.size(38.dp),
                            shape = CircleShape,
                            color = (if (payload.isSuccess) scheme.primary else scheme.secondary).copy(alpha = 0.24f),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (payload.isSuccess) RockIcon.Check.vector() else RockIcon.Favorite.vector(),
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = if (payload.isSuccess) scheme.primary else Color.White,
                                )
                            }
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = payload.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = payload.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.78f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        payload.actionLabel?.let { actionLabel ->
                            Surface(
                                onClick = {
                                    payload.onAction?.invoke()
                                    controller.collapse()
                                },
                                shape = CircleShape,
                                color = scheme.primary,
                                contentColor = scheme.onPrimary,
                            ) {
                                Text(
                                    text = actionLabel,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    // Shrinking live countdown ribbon inside the card.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(countdown.value.coerceIn(0f, 1f))
                            .height(2.5.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(scheme.primary, scheme.tertiary)
                                )
                            )
                    )
                } else {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(if (payload.isSuccess) scheme.primary else Color.White.copy(alpha = 0.7f))
                        )
                        Text(
                            text = if (payload.isSuccess) tr("Saved") else tr("Updated"),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
