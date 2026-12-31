package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.ui.screens.SetupNavigationChoice
import com.sayanthrock.githubrock.ui.screens.SetupStep
import com.sayanthrock.githubrock.ui.screens.formatAuthCountdown
import com.sayanthrock.githubrock.ui.screens.nextQuickStartTab
import com.sayanthrock.githubrock.ui.screens.nextQuickThemeOption
import com.sayanthrock.githubrock.ui.screens.quickStartTabLabel
import com.sayanthrock.githubrock.ui.screens.quickThemeLabel
import com.sayanthrock.githubrock.ui.screens.quickThemeOptions
import com.sayanthrock.githubrock.ui.screens.setupNavigationChoiceFor
import com.sayanthrock.githubrock.ui.screens.setupNextIndex
import com.sayanthrock.githubrock.ui.screens.setupPreviousIndex
import com.sayanthrock.githubrock.ui.screens.setupStepAt
import com.sayanthrock.githubrock.ui.screens.setupUsesDarkPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SetupExperienceTest {

    @Test
    fun stepsRunWelcomeToCompleteInOrder() {
        assertEquals(
            listOf(
                SetupStep.Welcome,
                SetupStep.Connect,
                SetupStep.Appearance,
                SetupStep.Permissions,
                SetupStep.Complete
            ),
            SetupStep.entries
        )
    }

    @Test
    fun stepIndexIsClampedAtBothEnds() {
        assertEquals(SetupStep.Welcome, setupStepAt(-3))
        assertEquals(SetupStep.Complete, setupStepAt(99))
        assertEquals(SetupStep.entries.lastIndex, setupNextIndex(SetupStep.entries.lastIndex))
        assertEquals(0, setupPreviousIndex(0))
        assertEquals(1, setupNextIndex(0))
        assertEquals(0, setupPreviousIndex(1))
    }

    @Test
    fun navigationChoicesMapToRealPersistedStyles() {
        assertEquals(NavigationBarStyle.Signature, SetupNavigationChoice.Signature.style)
        assertEquals(NavigationBarStyle.Classic, SetupNavigationChoice.Classic.style)
        assertEquals(NavigationBarStyle.DotIndicator, SetupNavigationChoice.DotIndicator.style)
        assertEquals(NavigationBarStyle.GlassDock, SetupNavigationChoice.GlassDock.style)
        assertEquals(NavigationBarStyle.Compact, SetupNavigationChoice.Compact.style)
        SetupNavigationChoice.entries.forEach { choice ->
            assertEquals(choice, setupNavigationChoiceFor(choice.style))
        }
        assertEquals(SetupNavigationChoice.NeonGlow, setupNavigationChoiceFor(NavigationBarStyle.NeonGlow))
    }

    @Test
    fun darkPaletteFollowsThemeMode() {
        assertFalse(setupUsesDarkPalette(ThemeMode.Light, systemDark = true))
        assertTrue(setupUsesDarkPalette(ThemeMode.Dark, systemDark = false))
        assertTrue(setupUsesDarkPalette(ThemeMode.System, systemDark = true))
        assertFalse(setupUsesDarkPalette(ThemeMode.System, systemDark = false))
    }

    @Test
    fun quickThemeCyclesThroughSystemLightDarkAndAmoled() {
        val system = quickThemeOptions[0]
        val light = nextQuickThemeOption(system.mode, system.trueBlack)
        val dark = nextQuickThemeOption(light.mode, light.trueBlack)
        val amoled = nextQuickThemeOption(dark.mode, dark.trueBlack)
        val wrapped = nextQuickThemeOption(amoled.mode, amoled.trueBlack)

        assertEquals("System", quickThemeLabel(system.mode, system.trueBlack))
        assertEquals("Light", quickThemeLabel(light.mode, light.trueBlack))
        assertEquals("Dark", quickThemeLabel(dark.mode, dark.trueBlack))
        assertEquals("AMOLED", quickThemeLabel(amoled.mode, amoled.trueBlack))
        assertEquals(system, wrapped)
    }

    @Test
    fun quickStartTabCyclesAndFallsBackToHome() {
        assertEquals("repositories", nextQuickStartTab("home"))
        assertEquals("home", nextQuickStartTab("profile"))
        assertEquals("Home", quickStartTabLabel("unknown"))
        assertEquals("Repos", quickStartTabLabel("repositories"))
    }

    @Test
    fun authCountdownFormatsMinutesAndClampsNegatives() {
        assertEquals("00:00", formatAuthCountdown(-5L))
        assertEquals("00:00", formatAuthCountdown(0L))
        assertEquals("00:09", formatAuthCountdown(9L))
        assertEquals("14:59", formatAuthCountdown(899L))
    }
}
