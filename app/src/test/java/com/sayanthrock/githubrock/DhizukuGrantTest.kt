package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.feature.installer.DhizukuGrantCheck
import com.sayanthrock.githubrock.feature.installer.DhizukuGrantStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DhizukuGrantTest {
    private val dhizuku = DhizukuGrantCheck.DHIZUKU_PACKAGE
    private val shizukuNext = DhizukuGrantCheck.SHIZUKU_PACKAGE

    @Test fun noProviderIsNotAvailable() {
        val grant = DhizukuGrantCheck.evaluate(emptySet(), emptySet(), false)
        assertEquals(DhizukuGrantStatus.NOT_AVAILABLE, grant.status)
        assertFalse(grant.granted)
    }

    @Test fun apiPermissionAloneIsNotAGrant() {
        // The old check called this "Allowed"; without a Device Owner
        // provider there is no Dhizuku access to use.
        val grant = DhizukuGrantCheck.evaluate(setOf(dhizuku), emptySet(), true)
        assertEquals(DhizukuGrantStatus.NOT_GRANTED, grant.status)
    }

    @Test fun shizukuInstalledAndPermittedIsStillNotDhizuku() {
        // Shizuku/Shizuku-Next present (and even the Dhizuku API permission
        // held) proves nothing until that package is the Device Owner.
        val grant = DhizukuGrantCheck.evaluate(setOf(shizukuNext), emptySet(), true)
        assertEquals(DhizukuGrantStatus.NOT_GRANTED, grant.status)
        assertTrue("does not count" in grant.detail)
    }

    @Test fun deviceOwnerWithoutApiPermissionIsNotGranted() {
        val grant = DhizukuGrantCheck.evaluate(setOf(dhizuku), setOf(dhizuku), false)
        assertEquals(DhizukuGrantStatus.NOT_GRANTED, grant.status)
        assertEquals(dhizuku, grant.deviceOwnerPackage)
    }

    @Test fun standaloneDhizukuGrant() {
        val grant = DhizukuGrantCheck.evaluate(setOf(dhizuku), setOf(dhizuku), true)
        assertEquals(DhizukuGrantStatus.GRANTED, grant.status)
        assertTrue(grant.granted)
    }

    @Test fun shizukuNextDeviceOwnerGrant() {
        val grant = DhizukuGrantCheck.evaluate(
            setOf(shizukuNext), setOf(shizukuNext), true
        )
        assertEquals(DhizukuGrantStatus.GRANTED, grant.status)
        assertEquals(shizukuNext, grant.deviceOwnerPackage)
    }
}
