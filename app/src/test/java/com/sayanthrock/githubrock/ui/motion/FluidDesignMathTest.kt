package com.sayanthrock.githubrock.ui.motion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies every physics and optics equation behind the 2027 M3 Expressive UI. */
class FluidDesignMathTest {

    @Test
    fun lensTransformMagnifiesCenterAndBendsEdges() {
        val center = FluidDesignMath.lensTransformForItem(
            itemCenterX = 200f,
            lensCenterX = 200f,
            lensWidth = 100f,
        )
        assertEquals(1f, center.focus, 0.001f)
        assertEquals(1.22f, center.scale, 0.001f)
        assertEquals(0f, center.shiftXPx, 0.001f)
        assertTrue(center.liftYPx < 0f)

        val rightEdge = FluidDesignMath.lensTransformForItem(
            itemCenterX = 232f,
            lensCenterX = 200f,
            lensWidth = 100f,
        )
        assertTrue(rightEdge.focus in 0f..1f)
        assertTrue(rightEdge.shiftXPx > 0f)
        assertTrue(rightEdge.rotationZDeg < 0f)

        val far = FluidDesignMath.lensTransformForItem(
            itemCenterX = 500f,
            lensCenterX = 200f,
            lensWidth = 100f,
        )
        assertEquals(0f, far.focus, 0.001f)
        assertEquals(1f, far.scale, 0.001f)
        assertEquals(0f, far.shiftXPx, 0.001f)
    }

    @Test
    fun headerBlurRampsFromZeroToTwentyAndStrongestAtTopEdge() {
        assertEquals(0f, FluidDesignMath.headerBlurRadiusPx(0f), 0.001f)
        val mid = FluidDesignMath.headerBlurRadiusPx(90f, fullBlurAtScrollPx = 180f)
        assertTrue(mid in 5f..15f)
        assertEquals(20f, FluidDesignMath.headerBlurRadiusPx(300f, fullBlurAtScrollPx = 180f), 0.001f)

        val bands = FluidDesignMath.headerBlurBandRadii(20f, bands = 4)
        assertEquals(4, bands.size)
        assertEquals(20f, bands.first(), 0.001f)
        assertTrue(bands[0] > bands[1])
        assertTrue(bands[1] > bands[2])
        assertTrue(bands[2] > bands[3])
        assertTrue(bands.last() >= 0f)
    }

    @Test
    fun velocityTargetPageUsesFlickSpeedAndClampsBounds() {
        // Gentle drag snaps to nearest page.
        assertEquals(
            1,
            FluidDesignMath.velocityTargetPage(
                currentPage = 1,
                pageCount = 5,
                currentPageOffsetFraction = 0.2f,
                velocityPxPerSec = 100f,
                pageWidthPx = 1000f,
            ),
        )
        // Medium flick steps forward 1 card.
        val medium = FluidDesignMath.velocityTargetPage(
            currentPage = 0,
            pageCount = 5,
            currentPageOffsetFraction = 0.1f,
            velocityPxPerSec = 1200f,
            pageWidthPx = 1000f,
        )
        assertTrue(medium >= 1)
        // Fast flick jumps multiple cards.
        val fast = FluidDesignMath.velocityTargetPage(
            currentPage = 0,
            pageCount = 5,
            currentPageOffsetFraction = 0.1f,
            velocityPxPerSec = 3800f,
            pageWidthPx = 1000f,
        )
        assertTrue(fast > medium)
        // Bounds clamping.
        assertEquals(
            4,
            FluidDesignMath.velocityTargetPage(3, 5, 0.2f, 9000f, 1000f),
        )
        assertEquals(
            0,
            FluidDesignMath.velocityTargetPage(1, 5, -0.2f, -9000f, 1000f),
        )
    }

    @Test
    fun elasticOverscrollPullsAtHalfSpeedAndSaturatesSmoothly() {
        val smallPull = FluidDesignMath.elasticOverscrollOffset(20f, maxPullPx = 320f, resistance = 0.5f)
        // Slope near origin is 0.5 (half speed).
        assertTrue(smallPull in 9f..10.1f)
        val hugePull = FluidDesignMath.elasticOverscrollOffset(5000f, maxPullPx = 320f, resistance = 0.5f)
        assertTrue(hugePull > 0f && hugePull <= 320f)
        assertEquals(-smallPull, FluidDesignMath.elasticOverscrollOffset(-20f, maxPullPx = 320f, resistance = 0.5f), 0.001f)
        assertEquals(0f, FluidDesignMath.elasticOverscrollOffset(Float.NaN), 0.001f)
    }

    @Test
    fun tiltSpecularNormalizesAndSmoothsWithoutJitter() {
        val (nx, ny) = FluidDesignMath.normalizedTilt(0f, 5.1f)
        assertEquals(0f, nx, 0.001f)
        assertTrue(ny in -0.2f..0.2f)
        val (clampedX, _) = FluidDesignMath.normalizedTilt(-20f, 5f)
        assertEquals(1f, clampedX, 0.001f)
        val smoothed = FluidDesignMath.smoothTilt(0f, 1f, alpha = 0.2f)
        assertEquals(0.2f, smoothed, 0.001f)
    }

    @Test
    fun dropletKnobSquashesAndStretchesWhileSliding() {
        val rest = FluidDesignMath.dropletKnobMetrics(progress = 0f, velocity = 0f)
        assertEquals(1f, rest.scaleX, 0.001f)
        assertEquals(1f, rest.scaleY, 0.001f)
        val sliding = FluidDesignMath.dropletKnobMetrics(progress = 0.5f, velocity = 4.5f)
        assertTrue(sliding.scaleX > 1.2f)
        assertTrue(sliding.scaleY < 0.9f)
        assertTrue(sliding.stretchFactor > 0.5f)
    }

    @Test
    fun holdToBookFillsInOneSecondAndDrainsProportionallyWhenReleasedEarly() {
        assertEquals(0f, FluidDesignMath.holdFillProgress(0L), 0.001f)
        assertEquals(0.5f, FluidDesignMath.holdFillProgress(500L), 0.001f)
        assertEquals(1f, FluidDesignMath.holdFillProgress(1000L), 0.001f)
        assertEquals(1f, FluidDesignMath.holdFillProgress(2500L), 0.001f)

        assertEquals(0, FluidDesignMath.holdDrainDurationMs(0f))
        val halfDrain = FluidDesignMath.holdDrainDurationMs(0.5f, fullDrainMs = 400L)
        assertEquals(200, halfDrain)
        val tinyDrain = FluidDesignMath.holdDrainDurationMs(0.05f, fullDrainMs = 400L)
        assertTrue(tinyDrain >= 60)
    }
}
