package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.feature.installer.DhizukuGrant
import com.sayanthrock.githubrock.feature.installer.DhizukuGrantStatus
import com.sayanthrock.githubrock.ui.screens.AndroidCapabilityState
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidCapabilityContractTest {
    @Test fun manifestIncludesOnlyPermissionsUsedByImplementedCapabilities() {
        val manifest = androidManifestText()

        assertTrue("android.permission.INTERNET" in manifest)
        assertTrue("android.permission.ACCESS_NETWORK_STATE" in manifest)
        assertTrue("android.permission.POST_NOTIFICATIONS" in manifest)
        assertTrue("android.permission.WAKE_LOCK" in manifest)
        assertTrue("android.permission.FOREGROUND_SERVICE" in manifest)
        assertTrue("android.permission.FOREGROUND_SERVICE_DATA_SYNC" in manifest)
        assertTrue("android.permission.RECEIVE_BOOT_COMPLETED" in manifest)
        assertTrue("android.permission.REQUEST_INSTALL_PACKAGES" in manifest)
        assertTrue("android.permission.REQUEST_DELETE_PACKAGES" in manifest)
        // Not declared until targetSdk 37: on older Android it shows as
        // an "Unknown" permission and cannot be granted.
        assertFalse("android.permission.ACCESS_LOCAL_NETWORK" in manifest)
        assertTrue("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" in manifest)
        assertTrue("android.permission.QUERY_ALL_PACKAGES" in manifest)
        assertTrue("moe.shizuku.manager.permission.API_V23" in manifest)
        assertTrue("com.rosan.dhizuku.permission.API" in manifest)
        assertTrue("<package android:name=\"com.rosan.dhizuku\" />" in manifest)
        assertTrue("@xml/network_security_config" in manifest)
        assertFalse("android:usesCleartextTraffic" in manifest)
        assertFalse("com.termux.permission.RUN_COMMAND" in manifest)
    }

    @Test fun installedAppControlsUseTargetedLauncherVisibility() {
        val manifest = androidManifestText()

        assertTrue("android.intent.action.MAIN" in manifest)
        assertTrue("android.intent.category.LAUNCHER" in manifest)
        assertTrue("android.permission.QUERY_ALL_PACKAGES" in manifest)
        assertFalse("<package android:name=\"com.termux\" />" in manifest)
    }

    @Test fun requestedBroadPermissionsAreDeclared() {
        val manifest = androidManifestText()

        assertTrue("android.permission.QUERY_ALL_PACKAGES" in manifest)
        assertTrue("android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS" in manifest)
    }

    @Test fun capabilityReadinessCountsCoreDownloadSupportAndGrantedOptions() {
        assertEquals(
            7,
            AndroidCapabilityState(
                notificationsEnabled = true,
                apkInstallAllowed = true,
                batteryUnrestricted = true,
                shizukuAllowed = true,
                dhizukuGrant = DhizukuGrant(DhizukuGrantStatus.GRANTED)
            ).readyCount
        )
        assertEquals(
            1,
            AndroidCapabilityState(
                notificationsEnabled = false,
                apkInstallAllowed = false,
                batteryUnrestricted = false,
                localNetworkAllowed = false
            ).readyCount
        )
    }

    @Test fun localNetworkOnlyRequiredOnAndroid17Target() {
        assertFalse(
            AndroidCapabilityState(
                notificationsEnabled = true, apkInstallAllowed = true,
                batteryUnrestricted = true, deviceSdk = 35, targetSdk = 36
            ).localNetworkRequired
        )
        assertFalse(
            AndroidCapabilityState(
                notificationsEnabled = true, apkInstallAllowed = true,
                batteryUnrestricted = true, deviceSdk = 37, targetSdk = 36
            ).localNetworkRequired
        )
        assertTrue(
            AndroidCapabilityState(
                notificationsEnabled = true, apkInstallAllowed = true,
                batteryUnrestricted = true, deviceSdk = 37, targetSdk = 37
            ).localNetworkRequired
        )
    }

    private fun androidManifestText(): String {
        val candidates = listOf(
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml")
        )
        return candidates.firstOrNull(File::isFile)?.readText()
            ?: error("AndroidManifest.xml was not found from ${File(".").absolutePath}")
    }
}
