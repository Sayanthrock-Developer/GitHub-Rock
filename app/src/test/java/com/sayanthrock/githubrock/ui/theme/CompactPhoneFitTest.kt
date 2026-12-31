package com.sayanthrock.githubrock.ui.theme

import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CompactPhoneFitTest {

    @Test fun spacingScaleIsExpressiveAndOrdered() {
        assertEquals(18.dp, RockSpacing.screen)
        assertEquals(16.dp, RockSpacing.md)
        assertEquals(22.dp, RockSpacing.lg)
        assertEquals(28.dp, RockSpacing.xl)
        assertEquals(36.dp, RockSpacing.xxl)
        assertTrue(RockSpacing.xxs < RockSpacing.xs)
        assertTrue(RockSpacing.xs < RockSpacing.sm)
        assertTrue(RockSpacing.sm < RockSpacing.md)
        assertTrue(RockSpacing.md < RockSpacing.lg)
        assertTrue(RockSpacing.lg < RockSpacing.xl)
        assertTrue(RockSpacing.xl < RockSpacing.xxl)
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
