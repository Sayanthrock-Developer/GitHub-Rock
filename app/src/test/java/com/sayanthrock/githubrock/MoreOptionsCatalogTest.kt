package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.MoreOptionGroup
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoreOptionsCatalogTest {
    @Test
    fun moreOptionGroupsCoverAllFeatureAreas() {
        assertEquals(
            listOf(
                "Design style",
                "Appearance",
                "Builds & Actions",
                "Downloads & notifications",
                "All features"
            ),
            MoreOptionGroup.entries.map { it.title }
        )
        assertTrue(MoreOptionGroup.entries.map { it.name }.distinct().size == MoreOptionGroup.entries.size)
    }
}
