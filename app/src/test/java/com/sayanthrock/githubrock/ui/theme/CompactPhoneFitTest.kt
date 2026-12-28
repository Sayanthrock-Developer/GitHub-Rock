package com.sayanthrock.githubrock.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sayanthrock.githubrock.ui.components.StandardScreenPadding
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompactPhoneFitTest {
    @Test fun spacingScaleIsCompactAndOrdered() {
        assertEquals(16.dp, RockSpacing.screen)
        assertEquals(16.dp, RockSpacing.md)
        assertEquals(18.dp, RockSpacing.lg)
        assertEquals(20.dp, RockSpacing.xl)
        assertEquals(24.dp, RockSpacing.xxl)
        assertTrue(RockSpacing.xxs < RockSpacing.xs)
        assertTrue(RockSpacing.xs < RockSpacing.sm)
        assertTrue(RockSpacing.sm < RockSpacing.md)
        assertTrue(RockSpacing.md < RockSpacing.lg)
        assertTrue(RockSpacing.lg < RockSpacing.xl)
        assertTrue(RockSpacing.xl < RockSpacing.xxl)
    }

    @Test fun standardScreenPaddingUsesCompactGutter() {
        assertEquals(16.dp, StandardScreenPadding.calculateLeftPadding(androidx.compose.ui.unit.LayoutDirection.Ltr))
        assertEquals(16.dp, StandardScreenPadding.calculateRightPadding(androidx.compose.ui.unit.LayoutDirection.Ltr))
        assertEquals(12.dp, StandardScreenPadding.calculateTopPadding())
        assertEquals(24.dp, StandardScreenPadding.calculateBottomPadding())
    }

    @Test fun typographyIsTighterButBodyStaysReadable() {
        val type = rockTypography()
        assertEquals(27.sp, type.displaySmall.fontSize)
        assertEquals(24.sp, type.headlineLarge.fontSize)
        assertEquals(21.sp, type.headlineMedium.fontSize)
        assertEquals(14.sp, type.bodyMedium.fontSize)
        assertEquals(12.5.sp, type.bodySmall.fontSize)
    }
}
