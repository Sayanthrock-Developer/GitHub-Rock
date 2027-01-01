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

    @Test fun coreReadinessMatchesCoreCardsAndOptionalIsSeparate() {
        // Everything core allowed, optional Shizuku/Dhizuku absent: fully
        // core-ready (the old single count could never reach its total).
        val coreOnly = AndroidCapabilityState(
            notificationsEnabled = true,
            apkInstallAllowed = true,
            batteryUnrestricted = false,
            deviceSdk = 35,
            targetSdk = 36,
            localNetworkAllowed = false
        )
        assertEquals(AndroidCapabilityState.CORE_TOTAL, coreOnly.coreReadyCount)
        assertEquals(0, coreOnly.optionalReadyCount)

        // Battery "System managed" (not unrestricted) and local network
        // not-required are ready states, matching their cards.
        assertTrue(coreOnly.batteryReady)
        assertTrue(coreOnly.localNetworkReady)

        val all = AndroidCapabilityState(
            notificationsEnabled = true,
            apkInstallAllowed = true,
            batteryUnrestricted = true,
            shizukuAllowed = true,
            dhizukuGrant = DhizukuGrant(DhizukuGrantStatus.GRANTED)
        )
        assertEquals(AndroidCapabilityState.CORE_TOTAL, all.coreReadyCount)
        assertEquals(AndroidCapabilityState.OPTIONAL_TOTAL, all.optionalReadyCount)

        // Only downloads + battery system-managed + local-network
        // not-required are ready when notifications/install are denied.
        val denied = AndroidCapabilityState(
            notificationsEnabled = false,
            apkInstallAllowed = false,
            batteryUnrestricted = false,
            deviceSdk = 35,
            targetSdk = 36,
            localNetworkAllowed = false
        )
        assertEquals(3, denied.coreReadyCount)
        assertEquals(0, denied.optionalReadyCount)
    }

    @Test fun localNetworkRequiredAndDeniedIsNotCoreReady() {
        val state = AndroidCapabilityState(
            notificationsEnabled = true,
            apkInstallAllowed = true,
            batteryUnrestricted = true,
            deviceSdk = 37,
            targetSdk = 37,
            localNetworkAllowed = false
        )
        assertFalse(state.localNetworkReady)
        assertEquals(AndroidCapabilityState.CORE_TOTAL - 1, state.coreReadyCount)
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
