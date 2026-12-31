package com.sayanthrock.githubrock.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.data.settings.AccentColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Material3ThemeTest {

    @Test fun completeRolesDeriveContainersAndInverseFromKeyColours() {
        val dark = darkColors(AccentColor.DefaultGitHubRock, null)
            .completeMaterial3Roles(dark = true)
            .ensureTextContrast()
        val light = lightColors(AccentColor.DefaultGitHubRock, null)
            .completeMaterial3Roles(dark = false)
            .ensureTextContrast()

        assertNotEquals(dark.primaryContainer, light.primaryContainer)
        assertEquals(dark.primary, dark.surfaceTint)
        assertEquals(Color.Black, dark.scrim)
        assertEquals(dark.onSurface, dark.inverseSurface)
        assertEquals(light.onSurface, light.inverseSurface)
        assertEquals(dark.surfaceContainerLowest, dark.surfaceDim)
        assertEquals(light.surfaceContainerHigh, light.surfaceDim)
        assertTrue(dark.primaryFixed != dark.primaryFixedDim)
        assertTrue(dark.secondaryFixed != dark.secondaryFixedDim)
        assertTrue(dark.tertiaryFixed != dark.tertiaryFixedDim)
        assertTrue(dark.errorContainer != light.errorContainer)
    }

    @Test fun defaultBrandSchemeUsesSlatePurpleAndCyan() {
        val dark = darkColors(AccentColor.DefaultGitHubRock, null)
        val light = lightColors(AccentColor.DefaultGitHubRock, null)

        assertEquals(Color(0xFF0F111A), dark.background)
        assertEquals(Color(0xFF181B28), dark.surface)
        assertEquals(Color(0xFFBB86FC), dark.primary)
        assertEquals(Color(0xFF00E5FF), dark.secondary)
        assertEquals(Color(0xFF7B2CBF), light.primary)
        assertEquals(dark.onSurface, dark.inverseSurface)
        assertEquals(RockShapeTokens.bottomSheet, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
    }

    @Test fun typographyDefinesCompleteCompactDisplayScale() {
        val type = rockTypography()
        assertEquals(36.sp, type.displayLarge.fontSize)
        assertEquals(32.sp, type.displayMedium.fontSize)
        assertEquals(27.sp, type.displaySmall.fontSize)
        assertTrue(type.displayLarge.fontSize > type.displayMedium.fontSize)
        assertTrue(type.displayMedium.fontSize > type.displaySmall.fontSize)
        assertTrue(type.bodyMedium.fontSize > type.bodySmall.fontSize)
        assertTrue(type.labelMedium.fontSize > type.labelSmall.fontSize)
    }

    @Test fun expressiveRockRadiusIsGenerousAndOrdered() {
        // Material 3 Expressive custom-card scale; built-in Material shapes
        // still scale with the user's Appearance shape preset.
        assertEquals(8.dp, RockRadius.xs)
        assertEquals(14.dp, RockRadius.sm)
        assertEquals(20.dp, RockRadius.md)
        assertEquals(28.dp, RockRadius.lg)
        assertEquals(36.dp, RockRadius.xl)
        val shapes = shapesFor(0.50f)
        assertEquals(RoundedCornerShape(6.dp), shapes.extraSmall)
        assertEquals(RoundedCornerShape(14.dp), shapes.medium)
        assertEquals(RoundedCornerShape(28.dp), shapes.extraLarge)
    }
}
