package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.settings.NavigationBarStyle
import com.sayanthrock.githubrock.data.settings.ThemeMode
import com.sayanthrock.githubrock.ui.screens.SetupNavigationChoice
import com.sayanthrock.githubrock.ui.screens.SetupStep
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
}
