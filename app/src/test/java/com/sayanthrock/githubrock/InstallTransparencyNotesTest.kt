package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.ui.screens.releasePermissionsNote
import com.sayanthrock.githubrock.ui.screens.updateConfirmLimitNote
import org.junit.Assert.assertTrue
import org.junit.Test

class InstallTransparencyNotesTest {
    @Test fun updateNoteStatesApi31LimitAndFirstInstallAsk() {
        val note = updateConfirmLimitNote(34)
        assertTrue(note.contains("Android 12+"))
        assertTrue(note.contains("same installer installed"))
        assertTrue(note.contains("first install still asks once"))
        assertTrue(note.contains("tap Install on each"))
    }

    @Test fun updateNoteOnOlderAndroidSaysDialogSkipUnavailable() {
        val note = updateConfirmLimitNote(30)
        assertTrue(note.contains("needs Android 12 (API 31) or newer"))
        assertTrue(note.contains("first install still asks once"))
    }

    @Test fun releasePermissionsUnknownBeforeDownloadIsHonest() {
        val note = releasePermissionsNote(
            isAndroidApk = true, installedOnPhone = false, installedPermissionCount = null
        )
        assertTrue(note.contains("cannot be shown before download"))
        assertTrue(note.contains("Inspect APK"))
    }

    @Test fun releasePermissionsInstalledVersionIsLabelled() {
        val note = releasePermissionsNote(
            isAndroidApk = true, installedOnPhone = true, installedPermissionCount = 3
        )
        assertTrue(note.contains("version installed on this phone"))
        assertTrue(note.contains("may request different permissions"))
    }

    @Test fun releasePermissionsNonApkDoesNotInvent() {
        val note = releasePermissionsNote(
            isAndroidApk = false, installedOnPhone = true, installedPermissionCount = 3
        )
        assertTrue(note.contains("apply to Android APK files"))
    }
}
