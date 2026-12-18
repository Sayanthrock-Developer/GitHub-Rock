package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.AiScanEnablement
import com.sayanthrock.githubrock.core.model.AiScanLinks
import com.sayanthrock.githubrock.core.model.AiScanUpdateRequest
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Weekly AI Scan: documented fields, nullable weekly echo, links. */
class AiScanTest {
    private val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    @Test
    fun decodesEnablementWithWeeklySchedule() {
        val value = json.decodeFromString<AiScanEnablement>(
            """{"pr_scan":"enabled","repository_scan":"enabled","scheduled_repository_scan":"enabled"}"""
        )
        assertTrue(value.weeklyEnabled)
        assertTrue(value.repositoryScanEnabled)
    }

    @Test
    fun decodesEnablementWithoutWeeklyEcho() {
        val value = json.decodeFromString<AiScanEnablement>(
            """{"pr_scan":"disabled","repository_scan":"disabled"}"""
        )
        assertFalse(value.weeklyEnabled)
        assertNull(value.scheduledRepositoryScan)
    }

    @Test
    fun updateRequestUsesDocumentedField() {
        val encoded = json.encodeToString(
            AiScanUpdateRequest.serializer(),
            AiScanUpdateRequest("enabled")
        )
        assertEquals("""{"scheduled_repository_scan":"enabled"}""", encoded)
    }

    @Test
    fun codeScanningUrlIsExact() {
        assertEquals(
            "https://github.com/o/r/security/code-scanning",
            AiScanLinks.codeScanningUrl("o", "r")
        )
    }
}
