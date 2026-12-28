package com.sayanthrock.githubrock.feature.installer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallPermissionsNoteTest {

    @Test fun freshInstallStartsWithNoRuntimePermissions() {
        val note = InstallPermissionsNote.forInstall(wasInstalledBeforeInstall = false)
        assertEquals(InstallPermissionsNote.FRESH_INSTALL, note)
        assertTrue(note.contains("no runtime permissions"))
        assertTrue(note.contains("not granted automatically"))
    }

    @Test fun updateKeepsAlreadyGrantedPermissions() {
        val note = InstallPermissionsNote.forInstall(wasInstalledBeforeInstall = true)
        assertEquals(InstallPermissionsNote.UPDATE, note)
        assertTrue(note.contains("keeps the runtime permissions"))
        assertFalse(note.contains("no runtime permissions"))
    }

    @Test fun unknownIsConditionalNotFakeDetection() {
        val note = InstallPermissionsNote.forInstall(wasInstalledBeforeInstall = null)
        assertEquals(InstallPermissionsNote.UNKNOWN, note)
        assertTrue(note.contains("If this is a new install"))
        assertTrue(note.contains("If it is an update"))
    }

    @Test fun startedDefaultsToUnknownFreshOrUpdate() {
        // Existing Started constructions stay valid and honestly unknown
        // until InstallerService captures the pre-install state.
        val started = InstallOutcome.Started(InstallerMode.SHIZUKU, sessionId = 1)
        assertEquals(null, started.wasInstalledBeforeInstall)
        assertEquals(
            InstallPermissionsNote.UNKNOWN,
            InstallPermissionsNote.forInstall(started.wasInstalledBeforeInstall))
    }
}
