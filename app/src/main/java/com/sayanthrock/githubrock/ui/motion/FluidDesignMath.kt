package com.sayanthrock.githubrock.ui.motion

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * Pure, JVM-unit-testable physics and optics math powering GitHub Rock's
 * 2027 Material 3 Expressive + Liquid Glass design language.
 *
 * Every function handles non-finite inputs cleanly and avoids Compose
 * dependencies so the entire motion model is verifiable in fast unit tests.
 */
object FluidDesignMath {

    const val MAX_HEADER_BLUR_PX = 20f
    const val HEADER_BLUR_BANDS = 4
    const val DEFAULT_OVERSCROLL_RESISTANCE = 0.5f
    const val DEFAULT_MAX_OVERSCROLL_PX = 320f
    const val HOLD_BOOK_DURATION_MS = 1_000L
    const val HOLD_DRAIN_FULL_MS = 380L
    const val LIVE_ISLAND_HOLD_MS = 3_400L

    /** Optical lens transform applied to one tab icon as the glass lens slides across it. */
    data class LensIconTransform(
        /** 0f when far from the lens, 1f when dead-center inside the lens. */
        val focus: Float,
        /** Magnification factor (1f..1f + maxScaleBoost). */
        val scale: Float,
        /** Radial horizontal refraction bend in pixels away from the lens center edge. */
        val shiftXPx: Float,
        /** Subtle upward lift in pixels inside the convex lens dome. */
        val liftYPx: Float,
        /** Slight skew/tilt in degrees simulating curved glass refraction. */
        val rotationZDeg: Float,
    )

    /**
     * Computes optical refraction bend for a tab icon centered at [itemCenterX]
     * under a clear glass lens centered at [lensCenterX] with width [lensWidth].
     */
    fun lensTransformForItem(
        itemCenterX: Float,
        lensCenterX: Float,
        lensWidth: Float,
        maxShiftPx: Float = 7f,
        maxScaleBoost: Float = 0.22f,
        maxLiftPx: Float = 3.5f,
        maxRotationDeg: Float = 6f,
    ): LensIconTransform {
        if (!itemCenterX.isFinite() || !lensCenterX.isFinite() || !lensWidth.isFinite() || lensWidth <= 0f) {
            return LensIconTransform(0f, 1f, 0f, 0f, 0f)
        }
        val radius = lensWidth * 0.62f
        val delta = itemCenterX - lensCenterX
        val normalized = (delta / radius).coerceIn(-1f, 1f)
        val distance = abs(normalized)
        // Smooth raised-cosine dome: 1 at center, 0 cleanly at the lens rim.
        val focus = if (distance >= 1f) 0f else 0.5f * (1f + cos(distance * PI.toFloat()))
        // Edge refraction peaks halfway from center to rim (sinusoidal lens curvature).
        val bend = if (distance >= 1f) 0f else normalized * focus
        return LensIconTransform(
            focus = focus,
            scale = 1f + maxScaleBoost * focus,
            shiftXPx = bend * maxShiftPx * 2f,
            liftYPx = -focus * maxLiftPx,
            rotationZDeg = -bend * maxRotationDeg * 1.4f,
        )
    }

    /**
     * Smoothly maps list scroll offset to progressive header blur radius in `[0f, maxBlurPx]`.
     */
    fun headerBlurRadiusPx(
        scrollOffsetPx: Float,
        fullBlurAtScrollPx: Float = 180f,
        maxBlurPx: Float = MAX_HEADER_BLUR_PX,
    ): Float {
        if (!scrollOffsetPx.isFinite() || !fullBlurAtScrollPx.isFinite() || fullBlurAtScrollPx <= 0f) return 0f
        if (!maxBlurPx.isFinite() || maxBlurPx <= 0f) return 0f
        val progress = (scrollOffsetPx / fullBlurAtScrollPx).coerceIn(0f, 1f)
        // Smoothstep ramp avoids an abrupt jump on the first pixel of scrolling.
        val eased = progress * progress * (3f - 2f * progress)
        return eased * maxBlurPx
    }

    /**
     * Returns blur radii from top edge (index 0, strongest) down to the header bottom
     * edge (index bands - 1, weakest), scaled by [currentMaxBlurPx].
     */
    fun headerBlurBandRadii(
        currentMaxBlurPx: Float,
        bands: Int = HEADER_BLUR_BANDS,
    ): List<Float> {
        if (bands <= 0 || !currentMaxBlurPx.isFinite() || currentMaxBlurPx <= 0f) {
            return List(bands.coerceAtLeast(0)) { 0f }
        }
        return List(bands) { index ->
            // Top strip gets 100%, lower strips step nonlinearly toward 0 at the bottom edge.
            val t = 1f - (index.toFloat() / bands.toFloat())
            val curved = t * t
            (currentMaxBlurPx * curved).coerceIn(0f, MAX_HEADER_BLUR_PX)
        }
    }

    /**
     * Decides which card index a flick should land on using the user's release velocity.
     *
     * Fast flicks skip across multiple cards proportionally to speed (capped safely to
     * `[0, pageCount - 1]`); slow drags snap to the nearest page based on current drag offset.
     */
    fun velocityTargetPage(
        currentPage: Int,
        pageCount: Int,
        currentPageOffsetFraction: Float,
        velocityPxPerSec: Float,
        pageWidthPx: Float,
        velocityThresholdPxPerSec: Float = 450f,
    ): Int {
        if (pageCount <= 1) return 0
        val safePage = currentPage.coerceIn(0, pageCount - 1)
        val safeOffset = if (currentPageOffsetFraction.isFinite()) currentPageOffsetFraction else 0f
        val safeVelocity = if (velocityPxPerSec.isFinite()) velocityPxPerSec else 0f
        val safeWidth = if (pageWidthPx.isFinite() && pageWidthPx > 0f) pageWidthPx else 1080f

        // Positive velocity = scrolling toward next page (or drag left).
        val fractionalPage = (safePage + safeOffset).coerceIn(0f, (pageCount - 1).toFloat())
        if (abs(safeVelocity) < velocityThresholdPxPerSec) {
            return fractionalPage.roundToInt().coerceIn(0, pageCount - 1)
        }

        val direction = safeVelocity.sign
        // Kinetic projection tuned so ~1200 px/s steps 1 card, ~2800 px/s steps 2 cards,
        // ~4800 px/s steps 3-4 cards smoothly.
        val speedPagesPerSec = abs(safeVelocity) / safeWidth
        val projectedDelta = (0.55f + speedPagesPerSec * 0.58f).coerceAtMost(pageCount.toFloat())
        val rawTarget = if (direction > 0f) {
            fractionalPage + projectedDelta
        } else {
            fractionalPage - projectedDelta
        }
        val rounded = rawTarget.roundToInt()
        val guaranteedStep = if (rounded == safePage && abs(safeVelocity) >= velocityThresholdPxPerSec) {
            safePage + direction.toInt()
        } else {
            rounded
        }
        return guaranteedStep.coerceIn(0, pageCount - 1)
    }

    /**
     * Pulls past the scroll edge at [resistance] (default 0.5x half speed) and tapers
     * asymptotically near [maxPullPx] so it never stretches off-screen.
     */
    fun elasticOverscrollOffset(
        rawPullPx: Float,
        maxPullPx: Float = DEFAULT_MAX_OVERSCROLL_PX,
        resistance: Float = DEFAULT_OVERSCROLL_RESISTANCE,
    ): Float {
        if (!rawPullPx.isFinite() || rawPullPx == 0f) return 0f
        if (!maxPullPx.isFinite() || maxPullPx <= 0f) return 0f
        val safeResistance = if (resistance.isFinite()) resistance.coerceIn(0.1f, 1f) else DEFAULT_OVERSCROLL_RESISTANCE
        val sign = rawPullPx.sign
        val halfSpeed = abs(rawPullPx) * safeResistance
        // Starts at exact slope = resistance (0.5x), smoothly saturates below maxPullPx.
        val damped = maxPullPx * (1f - exp(-halfSpeed / maxPullPx))
        return sign * damped
    }

    /** Inverse helper used when combining continuous drags into accumulated raw pull. */
    fun normalizedTilt(
        accelX: Float,
        accelY: Float,
        referenceG: Float = 9.81f,
    ): Pair<Float, Float> {
        if (!accelX.isFinite() || !accelY.isFinite() || referenceG <= 0f) return 0f to 0f
        // Phone tilt maps gravity vector to specular highlight shift in [-1, 1].
        val x = (-accelX / (referenceG * 0.65f)).coerceIn(-1f, 1f)
        val y = ((accelY - referenceG * 0.52f) / (referenceG * 0.65f)).coerceIn(-1f, 1f)
        return x to y
    }

    /** Exponential low-pass filter keeping tilt highlights silky without jitter. */
    fun smoothTilt(current: Float, target: Float, alpha: Float = 0.16f): Float {
        if (!current.isFinite()) return if (target.isFinite()) target else 0f
        if (!target.isFinite()) return current
        val safeAlpha = alpha.coerceIn(0.01f, 1f)
        return current + (target - current) * safeAlpha
    }

    /** Droplet squash-and-stretch geometry for a sliding switch knob. */
    data class DropletKnobMetrics(
        val scaleX: Float,
        val scaleY: Float,
        /** Extra pill horizontal stretch factor (0..1) while moving rapidly. */
        val stretchFactor: Float,
    )

    /**
     * Computes droplet volume-preserving squash & stretch from the switch animation's
     * instantaneous [velocity] (progress units per second) and mid-flight [progress].
     */
    fun dropletKnobMetrics(
        progress: Float,
        velocity: Float,
        maxStretch: Float = 0.44f,
    ): DropletKnobMetrics {
        val safeVelocity = if (velocity.isFinite()) abs(velocity) else 0f
        val safeProgress = if (progress.isFinite()) progress.coerceIn(0f, 1f) else 0f
        // Combine velocity burst with a gentle mid-slide bulge so slow/short toggles still feel fluid.
        val arc = 4f * safeProgress * (1f - safeProgress)
        val speedNorm = (safeVelocity / 5.5f).coerceIn(0f, 1f)
        val stretch = (speedNorm * 0.78f + arc * 0.32f).coerceIn(0f, 1f)
        val scaleX = 1f + maxStretch * stretch
        // Approximate area preservation: scaleX * scaleY ~ 1.
        val scaleY = (1f / (1f + maxStretch * stretch * 0.65f)).coerceIn(0.70f, 1f)
        return DropletKnobMetrics(
            scaleX = scaleX,
            scaleY = scaleY,
            stretchFactor = stretch,
        )
    }

    /** Fill progress `[0f, 1f]` after holding Book for [elapsedMs]. */
    fun holdFillProgress(elapsedMs: Long, holdDurationMs: Long = HOLD_BOOK_DURATION_MS): Float {
        if (holdDurationMs <= 0L) return 1f
        if (elapsedMs <= 0L) return 0f
        return (elapsedMs.toFloat() / holdDurationMs.toFloat()).coerceIn(0f, 1f)
    }

    /** Proportional drain duration when the user lets go early before reaching 1.0. */
    fun holdDrainDurationMs(currentProgress: Float, fullDrainMs: Long = HOLD_DRAIN_FULL_MS): Int {
        if (!currentProgress.isFinite() || currentProgress <= 0f) return 0
        return (currentProgress.coerceIn(0f, 1f) * fullDrainMs.coerceAtLeast(1L)).roundToInt().coerceAtLeast(60)
    }
}
