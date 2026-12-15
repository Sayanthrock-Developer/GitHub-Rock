package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.components.RockScrollbarLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RockScrollAreaTest {
    @Test fun noThumbWhenContentFitsViewport() {
        assertNull(RockScrollbarLogic.thumb(viewportPx = 400f, contentPx = 400f, scrollPx = 0f))
        assertNull(RockScrollbarLogic.thumb(viewportPx = 400f, contentPx = 200f, scrollPx = 0f))
        assertNull(RockScrollbarLogic.thumb(viewportPx = 0f, contentPx = 800f, scrollPx = 0f))
    }

    @Test fun thumbSizeMatchesVisibleFraction() {
        val thumb = RockScrollbarLogic.thumb(viewportPx = 400f, contentPx = 800f, scrollPx = 0f)!!
        assertEquals(0.5f, thumb.sizeFraction, 0.001f)
        assertEquals(0f, thumb.offsetFraction, 0.001f)
    }

    @Test fun thumbOffsetTracksScrollProgress() {
        val middle = RockScrollbarLogic.thumb(viewportPx = 400f, contentPx = 800f, scrollPx = 200f)!!
        assertEquals(0.25f, middle.offsetFraction, 0.001f)

        val end = RockScrollbarLogic.thumb(viewportPx = 400f, contentPx = 800f, scrollPx = 400f)!!
        assertEquals(1f - end.sizeFraction, end.offsetFraction, 0.001f)
    }

    @Test fun thumbProgressIsClampedWhenOverscrolled() {
        val thumb = RockScrollbarLogic.thumb(viewportPx = 400f, contentPx = 800f, scrollPx = 9999f)!!
        assertEquals(1f - thumb.sizeFraction, thumb.offsetFraction, 0.001f)
    }

    @Test fun veryLongContentKeepsMinimumThumb() {
        val thumb = RockScrollbarLogic.thumb(viewportPx = 400f, contentPx = 40000f, scrollPx = 0f)!!
        assertEquals(RockScrollbarLogic.MinThumbFraction, thumb.sizeFraction, 0.001f)
    }

    @Test fun lazyThumbEstimatesFromVisibleRows() {
        // 100 rows of 50px in a 500px viewport: a tenth visible at a time.
        val top = RockScrollbarLogic.lazyThumb(
            totalItems = 100,
            firstVisibleIndex = 0,
            firstVisibleOffsetPx = 0,
            averageItemPx = 50f,
            viewportPx = 500f,
        )!!
        assertEquals(0.1f, top.sizeFraction, 0.001f)
        assertEquals(0f, top.offsetFraction, 0.001f)

        val end = RockScrollbarLogic.lazyThumb(
            totalItems = 100,
            firstVisibleIndex = 90,
            firstVisibleOffsetPx = 0,
            averageItemPx = 50f,
            viewportPx = 500f,
        )!!
        assertEquals(1f - end.sizeFraction, end.offsetFraction, 0.001f)
    }

    @Test fun lazyThumbHiddenForShortOrEmptyLists() {
        assertNull(
            RockScrollbarLogic.lazyThumb(
                totalItems = 5,
                firstVisibleIndex = 0,
                firstVisibleOffsetPx = 0,
                averageItemPx = 50f,
                viewportPx = 500f,
            ),
        )
        assertNull(
            RockScrollbarLogic.lazyThumb(
                totalItems = 0,
                firstVisibleIndex = 0,
                firstVisibleOffsetPx = 0,
                averageItemPx = 50f,
                viewportPx = 500f,
            ),
        )
    }

    @Test fun fadeIsInstantWithReducedMotion() {
        assertEquals(0, RockScrollbarLogic.fadeDurationMillis(reduceMotion = true))
        assertTrue(RockScrollbarLogic.fadeDurationMillis(reduceMotion = false) > 0)
        assertTrue(RockScrollbarLogic.IdleDelayMillis > 0)
    }
}
