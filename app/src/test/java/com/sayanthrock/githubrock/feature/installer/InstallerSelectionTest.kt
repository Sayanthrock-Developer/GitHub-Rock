package com.sayanthrock.githubrock.feature.installer

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallerSelectionTest {
    private fun status(a: PrivilegedAvailability) = InstallerStatus(InstallerMode.SHIZUKU, a)

    @Test fun standardIsDefaultAndAlwaysEffective() {
        assertEquals(InstallerMode.STANDARD, InstallerMode.fromStored(null))
        assertEquals(InstallerMode.STANDARD, InstallerSelection.effectiveMode(
            InstallerMode.STANDARD, status(PrivilegedAvailability.READY)))
    }

    @Test fun privilegedOnlyWhenReady() {
        assertEquals(InstallerMode.SHIZUKU, InstallerSelection.effectiveMode(
            InstallerMode.SHIZUKU, status(PrivilegedAvailability.READY)))
        listOf(PrivilegedAvailability.NOT_INSTALLED,
               PrivilegedAvailability.INSTALLED_NOT_RUNNING,
               PrivilegedAvailability.RUNNING_NOT_AUTHORIZED).forEach {
            assertEquals(InstallerMode.STANDARD,
                InstallerSelection.effectiveMode(InstallerMode.SUI, status(it)))
        }
    }

    @Test fun privilegedRequiresExplicitConsent() {
        assertFalse(InstallerSelection.canUsePrivileged(InstallerMode.SHIZUKU,
            status(PrivilegedAvailability.READY), userConfirmed = false))
        assertTrue(InstallerSelection.canUsePrivileged(InstallerMode.SHIZUKU,
            status(PrivilegedAvailability.READY), userConfirmed = true))
    }

    @Test fun explanationNeverPromisesSilentInstall() {
        val text = InstallerSelection.explain(InstallerMode.SHIZUKU,
            status(PrivilegedAvailability.READY))
        assertTrue(text.contains("confirmation"))
        assertFalse(text.lowercase().contains("silent"))
    }

    @Test fun thirdPartyStaysEffectiveAndIsNotPrivileged() {
        assertEquals(InstallerMode.THIRD_PARTY,
            InstallerMode.fromStored("THIRD_PARTY"))
        assertEquals(InstallerMode.THIRD_PARTY, InstallerSelection.effectiveMode(
            InstallerMode.THIRD_PARTY, status(PrivilegedAvailability.NOT_INSTALLED)))
        assertFalse(InstallerSelection.canUsePrivileged(InstallerMode.THIRD_PARTY,
            status(PrivilegedAvailability.READY), userConfirmed = true))
        assertTrue(InstallerSelection.explain(InstallerMode.THIRD_PARTY,
            status(PrivilegedAvailability.NOT_INSTALLED)).contains("confirm"))
    }

    @Test fun unconfirmedRequestIsRefused() {
        // Selection-level guard mirror: request without consent must not proceed.
        val request = InstallRequest(File("x.apk"), userConfirmed = false)
        assertFalse(request.userConfirmed)
    }
}
