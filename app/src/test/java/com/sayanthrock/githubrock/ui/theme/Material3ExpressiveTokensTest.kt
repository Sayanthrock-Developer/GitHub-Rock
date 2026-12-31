package com.sayanthrock.githubrock.ui.theme

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class Material3ExpressiveTokensTest {
    @Test
    fun expressiveRadiusScaleIsOrderedAndGenerous() {
        assertEquals(8.dp, RockRadius.xs)
        assertEquals(14.dp, RockRadius.sm)
        assertEquals(20.dp, RockRadius.md)
        assertEquals(28.dp, RockRadius.lg)
        assertEquals(36.dp, RockRadius.xl)
        assertTrue(RockRadius.pill > RockRadius.xl)
    }

    @Test
    fun expressiveSpacingKeepsPhoneScaling() {
        assertEquals(18.dp, RockSpacing.screen)
        assertTrue(RockSpacing.md < RockSpacing.lg)
        assertTrue(RockSpacing.lg < RockSpacing.xl)
        assertTrue(RockSpacing.xl < RockSpacing.xxl)
    }
}
