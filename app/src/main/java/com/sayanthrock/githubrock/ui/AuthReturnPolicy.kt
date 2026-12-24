package com.sayanthrock.githubrock.ui

internal object AuthReturnPolicy {
    fun shouldCheckAuthorization(
        awaitingVerificationBrowserReturn: Boolean,
        hasPendingDeviceCode: Boolean
    ): Boolean = awaitingVerificationBrowserReturn && hasPendingDeviceCode
}

/**
 * Cold-start session restore: log in once, then reopening the app goes
 * straight back into the saved account. A saved session therefore wins
 * over a stale guest flag (for example Guest was tapped, then the user
 * signed in through a path that left the flag set, or the process was
 * killed before the flag was cleared). Guest still works within a
 * session via switchToGuest, and with no saved account a persisted
 * guest choice is restored as before.
 */
internal object SessionRestorePolicy {
    fun initialMode(hasSavedSession: Boolean, guestMode: Boolean): AppMode? = when {
        hasSavedSession -> AppMode.Connected
        guestMode -> AppMode.Guest
        else -> null
    }
}
