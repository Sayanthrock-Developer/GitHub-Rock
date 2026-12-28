package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.CopilotCodeReviewOptions
import com.sayanthrock.githubrock.core.model.CopilotCodeReviewSettings
import com.sayanthrock.githubrock.core.model.CopilotCodeReviewUpdateRequest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Copilot code review repository settings: documented fields/enums. */
class CopilotCodeReviewTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false; encodeDefaults = true }

    @Test
    fun decodesDocumentedSettings() {
        val value = json.decodeFromString<CopilotCodeReviewSettings>(
            """{"review_effort":{"configured":null,"effective":"balanced"},
               "available_review_efforts":["lite","balanced"],
               "severity_filter":"low","custom_instructions_enabled":true,
               "mcp_enabled":true,"cross_repo_context_enabled":true}"""
        )
        assertNull(value.reviewEffort.configured)
        assertEquals("balanced", value.reviewEffort.effective)
        assertEquals(listOf("lite", "balanced"), value.availableReviewEfforts)
        assertEquals("low", value.severityFilter)
        assertEquals(true, value.customInstructionsEnabled)
        assertEquals(true, value.mcpEnabled)
        assertEquals(true, value.crossRepoContextEnabled)
    }

    @Test
    fun unavailableOptionalSettingsStayNull() {
        val value = json.decodeFromString<CopilotCodeReviewSettings>(
            """{"review_effort":{"configured":"lite","effective":"lite"},
               "available_review_efforts":["lite"]}"""
        )
        assertNull(value.severityFilter)
        assertNull(value.crossRepoContextEnabled)
    }

    @Test
    fun partialUpdateOmitsUnchangedSettings() {
        val encoded = json.encodeToString(
            CopilotCodeReviewUpdateRequest.serializer(),
            CopilotCodeReviewUpdateRequest(reviewEffort = "inherit")
        )
        assertEquals("""{"review_effort":"inherit"}""", encoded)
    }

    @Test
    fun severityFilterValuesMeanLeftOut() {
        // API value names what Copilot leaves out, not what it shows.
        assertEquals("Show all severities", CopilotCodeReviewOptions.severityLabel("no_filter"))
        assertEquals("Hide low severity", CopilotCodeReviewOptions.severityLabel("low"))
        assertEquals(
            "Hide low and medium severity",
            CopilotCodeReviewOptions.severityLabel("low_and_medium")
        )
        assertTrue(CopilotCodeReviewOptions.effortLabel("inherit").startsWith("Inherit"))
        assertEquals(
            "https://github.com/o/r/settings/copilot/code-review",
            CopilotCodeReviewOptions.settingsUrl("o", "r")
        )
    }
}
