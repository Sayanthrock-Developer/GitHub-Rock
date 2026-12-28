package com.sayanthrock.githubrock.core.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeveloperVerificationGuidanceTest {
    @Test fun stepsCoverAdvancedFlowAndStayConditional() {
        val all = (listOf(DeveloperVerificationGuidance.INTRO) +
            DeveloperVerificationGuidance.STEPS +
            DeveloperVerificationGuidance.ANTI_SCAM_WARNING +
            DeveloperVerificationGuidance.TWO_PERMISSIONS_NOTE)
            .joinToString(" ")
        assertTrue("24 hours" in all)
        assertTrue("one-time" in all)
        assertTrue("7 days" in all)
        assertTrue("Install anyway" in all)
        assertTrue("Updates need this unlock" in all)
        assertTrue("someone on a call" in all)
        assertTrue("cannot bypass" in all)
        assertTrue("cannot tell whether a specific app is registered" in all)
        assertTrue("may not apply on your phone yet" in all)
    }

    @Test fun settingsActionsTryDeveloperOptionsThenGeneralSettings() {
        assertEquals(
            listOf(
                "android.settings.APPLICATION_DEVELOPMENT_SETTINGS",
                "android.settings.SETTINGS"
            ),
            DeveloperVerificationGuidance.SETTINGS_ACTIONS
        )
    }

    @Test fun failureHintOnlyForUnexplainedInstallFailures() {
        val hint = DeveloperVerificationGuidance.failureHint(
            "Android package installer could not be opened on this device."
        )
        assertTrue(hint != null && "If Android blocked this" in hint)
        // Already-explained failures keep only their own explanation.
        assertNull(DeveloperVerificationGuidance.failureHint(
            "Enable Install unknown apps for GitHub Rock, then tap Install again."))
        assertNull(DeveloperVerificationGuidance.failureHint(
            "Android does not allow downgrading; uninstall the app first."))
        assertNull(DeveloperVerificationGuidance.failureHint(
            "This APK is signed with a different key than the installed app."))
        assertNull(DeveloperVerificationGuidance.failureHint(
            "Install cancelled: no user confirmation."))
        assertNull(DeveloperVerificationGuidance.failureHint("Download failed."))
        assertNull(DeveloperVerificationGuidance.failureHint(null))
        assertNull(DeveloperVerificationGuidance.failureHint(""))
    }
}
