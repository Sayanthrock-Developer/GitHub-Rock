package com.sayanthrock.githubrock.core.util

import com.sayanthrock.githubrock.data.settings.DisplayRefreshRate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DisplayRefreshRateTest {
    @Test fun storedValuesSupportLegacyAndDynamicRatesWithSafeFallback() {
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.fromStored(null))
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.fromStored(""))
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.fromStored("Automatic"))
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.fromStored("unknown"))
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.fromStored("Hz0"))
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.fromStored("Hz-90"))

        assertEquals(DisplayRefreshRate.Hz120, DisplayRefreshRate.fromStored("Hz120"))
        assertEquals(DisplayRefreshRate.Hz90, DisplayRefreshRate.fromStored("Hz90"))
        assertEquals(DisplayRefreshRate.Hz60, DisplayRefreshRate.fromStored("Hz60"))
        assertEquals(DisplayRefreshRate.Hz144, DisplayRefreshRate.fromStored("Hz144"))
        assertEquals(DisplayRefreshRate.Hz165, DisplayRefreshRate.fromStored("Hz165"))
        assertEquals(DisplayRefreshRate.Fixed(24), DisplayRefreshRate.fromStored("Hz24"))
        assertEquals(DisplayRefreshRate.Fixed(144), DisplayRefreshRate.fromStored("144"))
        assertEquals(DisplayRefreshRate.Fixed(120), DisplayRefreshRate.fromStored("hz120"))

        assertEquals("Automatic", DisplayRefreshRate.Automatic.storageKey)
        assertEquals("Hz165", DisplayRefreshRate.Hz165.storageKey)
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.forHz(null))
        assertEquals(DisplayRefreshRate.Automatic, DisplayRefreshRate.forHz(0))
        assertEquals(DisplayRefreshRate.Fixed(144), DisplayRefreshRate.forHz(144))
    }

    @Test fun snapshotDiscoversAllRatesIncludingHighHzAndSeamlessLtpoRates() {
        val current = DisplayModeInfo(
            modeId = 2,
            physicalWidth = 1080,
            physicalHeight = 2400,
            refreshRate = 120f,
            alternativeRefreshRates = listOf(90f, 60f, 48f, 24f),
        )
        val modes = listOf(
            DisplayModeInfo(1, 1080, 2400, 165f),
            current,
            DisplayModeInfo(3, 1080, 2400, 144f),
            DisplayModeInfo(4, 1080, 2400, 60f),
            DisplayModeInfo(5, 1080, 2400, 59.94f),
        )

        val snapshot = buildDisplayRefreshSnapshot(current, modes, DisplayRefreshRate.Automatic)

        assertEquals(listOf(null, 165, 144, 120, 90, 60, 48, 24), snapshot.options.map { it.rate.hz })
        assertEquals(165, snapshot.highestSupportedHz)
        assertEquals(120, snapshot.currentHz)

        val option60 = snapshot.options.first { it.rate.hz == 60 }
        assertFalse(option60.isSeamless)
        assertEquals(4, option60.matchedMode?.modeId)
        assertEquals(60f, option60.actualHz, 0.001f)

        val option90 = snapshot.options.first { it.rate.hz == 90 }
        assertTrue(option90.supported)
        assertTrue(option90.isSeamless)
        assertEquals(1080, option90.matchedMode?.physicalWidth)

        val option120 = snapshot.options.first { it.rate.hz == 120 }
        assertTrue(option120.isCurrent)
    }

    @Test fun snapshotAndTargetPreferCurrentResolutionAcrossMultiResolutionModes() {
        val fhd60 = DisplayModeInfo(10, 1080, 2400, 60f)
        val fhd120 = DisplayModeInfo(11, 1080, 2400, 119.88f)
        val qhd60 = DisplayModeInfo(20, 1440, 3200, 60f)
        val qhd120 = DisplayModeInfo(21, 1440, 3200, 120f)
        val modes = listOf(qhd60, qhd120, fhd60, fhd120)

        val snapshot = buildDisplayRefreshSnapshot(fhd60, modes, DisplayRefreshRate.Hz120)
        val option120 = snapshot.options.first { it.rate.hz == 120 }
        assertEquals(11, option120.matchedMode?.modeId)
        assertEquals(1080, option120.matchedMode?.physicalWidth)

        val target = resolveAppliedRefreshRateTarget(DisplayRefreshRate.Hz120, fhd60, modes)
        assertEquals(11, target.preferredDisplayModeId)
        assertEquals(0f, target.preferredRefreshRate, 0f)
        assertFalse(target.powerSavingsBalanced)
    }

    @Test fun targetHandlesAutomaticSeamlessAndUnsupportedRatesCleanly() {
        val current = DisplayModeInfo(1, 1080, 2400, 120f, listOf(80f, 60f))
        val modes = listOf(current, DisplayModeInfo(2, 1080, 2400, 60f))

        val autoTarget = resolveAppliedRefreshRateTarget(DisplayRefreshRate.Automatic, current, modes)
        assertEquals(0, autoTarget.preferredDisplayModeId)
        assertEquals(0f, autoTarget.preferredRefreshRate, 0f)
        assertTrue(autoTarget.powerSavingsBalanced)

        val seamlessTarget = resolveAppliedRefreshRateTarget(DisplayRefreshRate.Fixed(80), current, modes)
        assertEquals(0, seamlessTarget.preferredDisplayModeId)
        assertEquals(80f, seamlessTarget.preferredRefreshRate, 0.01f)
        assertFalse(seamlessTarget.powerSavingsBalanced)

        val snapshotWithUnsupported = buildDisplayRefreshSnapshot(current, modes, DisplayRefreshRate.Fixed(90))
        val unsupported90 = snapshotWithUnsupported.options.first { it.rate.hz == 90 }
        assertFalse(unsupported90.supported)
        assertNull(unsupported90.matchedMode)
        assertEquals(listOf(null, 120, 90, 80, 60), snapshotWithUnsupported.options.map { it.rate.hz })
    }

    @Test fun emptyDisplayModesFallBackWithoutCrashing() {
        val snapshot = buildDisplayRefreshSnapshot(null, emptyList(), DisplayRefreshRate.Automatic)
        assertEquals(1, snapshot.options.size)
        assertEquals(DisplayRefreshRate.Automatic, snapshot.options.first().rate)
        assertNull(snapshot.highestSupportedHz)
        assertNull(snapshot.currentHz)
    }
}
