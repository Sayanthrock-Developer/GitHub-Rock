package com.sayanthrock.githubrock.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthReturnPolicyTest {
    @Test fun browserReturnWithPendingCodeTriggersAuthorizationCheck() {
        assertTrue(
            AuthReturnPolicy.shouldCheckAuthorization(
                awaitingVerificationBrowserReturn = true,
                hasPendingDeviceCode = true
            )
        )
    }

    @Test fun ordinaryResumeDoesNotTriggerAuthorizationCheck() {
        assertFalse(
            AuthReturnPolicy.shouldCheckAuthorization(
                awaitingVerificationBrowserReturn = false,
                hasPendingDeviceCode = true
            )
        )
    }

    @Test fun completedOrCancelledFlowDoesNotTriggerAuthorizationCheck() {
        assertFalse(
            AuthReturnPolicy.shouldCheckAuthorization(
                awaitingVerificationBrowserReturn = true,
                hasPendingDeviceCode = false
            )
        )
    }

    @Test fun savedSessionAutoLogsInOnReopen() {
        assertEquals(AppMode.Connected, SessionRestorePolicy.initialMode(hasSavedSession = true, guestMode = false))
    }

    @Test fun savedSessionWinsOverStaleGuestFlag() {
        assertEquals(AppMode.Connected, SessionRestorePolicy.initialMode(hasSavedSession = true, guestMode = true))
    }

    @Test fun guestWithoutSavedSessionRestoresGuest() {
        assertEquals(AppMode.Guest, SessionRestorePolicy.initialMode(hasSavedSession = false, guestMode = true))
    }

    @Test fun noSessionNoGuestShowsLogin() {
        assertNull(SessionRestorePolicy.initialMode(hasSavedSession = false, guestMode = false))
    }
}
