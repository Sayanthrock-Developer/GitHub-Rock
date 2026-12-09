package com.sayanthrock.githubrock.core.copilot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CopilotFusionTest {
    @Test fun storedChoiceRoundTripsAndDefaultsToFusionStandard() {
        CopilotModelChoice.entries.forEach { choice ->
            assertEquals(choice, CopilotModelChoice.fromStored(choice.storedValue))
        }
        assertEquals(CopilotModelChoice.FusionStandard, CopilotModelChoice.fromStored(null))
        assertEquals(CopilotModelChoice.FusionStandard, CopilotModelChoice.fromStored("unknown"))
    }

    @Test fun pickerOffersAllFusionEffortsAndOfficialModelChoice() {
        val labels = CopilotModelChoice.entries.map { it.label }
        assertTrue(labels.contains("Copilot Fusion · Standard"))
        assertTrue(labels.contains("Copilot Fusion · High"))
        assertTrue(labels.contains("Copilot Fusion · Max"))
        assertTrue(labels.contains("Choose a model in official Copilot"))
    }

    @Test fun promptCopyIsTrimmedAndOfficialUrlIsUsed() {
        assertEquals("Fix this build", copilotPromptForClipboard("  Fix this build  "))
        assertEquals("https://github.com/copilot", OFFICIAL_COPILOT_URL)
        assertTrue(copilotChoiceSummary(CopilotModelChoice.FusionHigh).contains("Fusion High"))
    }
}
