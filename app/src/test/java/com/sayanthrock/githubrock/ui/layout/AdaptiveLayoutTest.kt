package com.sayanthrock.githubrock.ui.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveLayoutTest {
    @Test fun curvedEdgeGuardKeepsContentOffTheGlassCurve() {
        assertEquals(4, curvedEdgeGuardDp(320, isTv = false))
        assertEquals(8, curvedEdgeGuardDp(360, isTv = false))
        assertEquals(10, curvedEdgeGuardDp(412, isTv = false))
        assertEquals(0, curvedEdgeGuardDp(412, isTv = true))
        assertEquals(0, curvedEdgeGuardDp(1024, isTv = false))
    }

    @Test fun densityScaleNeverSqueezesLayoutBelow320Dp() {
        assertEquals(0.941f, adaptiveDensityScale(1.12f, 320), 0.001f)
        assertEquals(1.12f, adaptiveDensityScale(1.12f, 412), 0.001f)
        assertEquals(0.90f, adaptiveDensityScale(0.90f, 320), 0.001f)
        assertTrue(adaptiveDensityScale(Float.NaN, 360) == 1f)
        assertEquals(0.706f, adaptiveDensityScale(1.12f, 240), 0.001f)
    }

    @Test fun fontScaleIsCappedForFitButSmallTextIsPreserved() {
        assertEquals(1.15f, adaptiveFontScale(1.51f, 320), 0.001f)
        assertEquals(1.25f, adaptiveFontScale(1.51f, 360), 0.001f)
        assertEquals(1.35f, adaptiveFontScale(1.51f, 412), 0.001f)
        assertEquals(0.90f, adaptiveFontScale(0.90f, 360), 0.001f)
    }

    @Test fun wideScreensCentreContent() {
        assertEquals(840, contentMaxWidthDp(1280, isTv = false))
        assertEquals(720, contentMaxWidthDp(700, isTv = false))
        assertEquals(10000, contentMaxWidthDp(412, isTv = false))
        assertEquals(10000, contentMaxWidthDp(1920, isTv = true))
    }
}
