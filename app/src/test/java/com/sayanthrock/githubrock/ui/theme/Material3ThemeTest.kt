package com.sayanthrock.githubrock.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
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

        // No baseline container/inverse/fixed role is left unrelated to the
        // selected key colours and canvas.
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

    @Test fun defaultMaterialShapesMatchRockRadiusScale() {
        // Rounded preset scale is 0.50; built-in Material components and
        // custom Rock cards must land on the same radii at that default.
        val shapes = shapesFor(0.50f)
        assertEquals(RoundedCornerShape(RockRadius.xs), shapes.extraSmall)
        assertEquals(RoundedCornerShape(RockRadius.sm), shapes.small)
        assertEquals(RoundedCornerShape(RockRadius.md), shapes.medium)
        assertEquals(RoundedCornerShape(RockRadius.lg), shapes.large)
        assertEquals(RoundedCornerShape(RockRadius.xl), shapes.extraLarge)
    }
}
