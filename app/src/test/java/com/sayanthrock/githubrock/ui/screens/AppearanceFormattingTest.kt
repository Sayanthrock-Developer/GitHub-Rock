package com.sayanthrock.githubrock.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceFormattingTest {
    @Test
    fun oneDecimalFormatsFloatValuesWithoutThrowing() {
        assertEquals("0.0", 0f.oneDecimal())
        assertEquals("2.0", 2f.oneDecimal())
        assertEquals("12.3", 12.34f.oneDecimal())
        assertEquals("24.0", 24f.oneDecimal())
        assertEquals("0.0", Float.NaN.oneDecimal())
        assertEquals("0.0", Float.POSITIVE_INFINITY.oneDecimal())
        assertEquals("0.0", Float.NEGATIVE_INFINITY.oneDecimal())
    }
}
