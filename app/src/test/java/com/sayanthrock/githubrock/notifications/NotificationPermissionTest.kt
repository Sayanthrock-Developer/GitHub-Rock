package com.sayanthrock.githubrock.notifications

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationPermissionTest {

    @Test fun allowedOnlyWhenPermissionAppAndChannelAllOn() {
        assertEquals(
            NotificationPermission.State.ALLOWED,
            NotificationPermission.stateFrom(
                permissionGranted = true,
                appNotificationsEnabled = true,
                channelImportance = NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        // Channel not created yet: it will be created with default importance.
        assertEquals(
            NotificationPermission.State.ALLOWED,
            NotificationPermission.stateFrom(
                permissionGranted = true,
                appNotificationsEnabled = true,
                channelImportance = null
            )
        )
    }

    @Test fun missingRuntimePermissionIsReportedFirst() {
        assertEquals(
            NotificationPermission.State.PERMISSION_NOT_GRANTED,
            NotificationPermission.stateFrom(
                permissionGranted = false,
                appNotificationsEnabled = false,
                channelImportance = NotificationManager.IMPORTANCE_NONE
            )
        )
    }

    @Test fun grantedPermissionButAppNotificationsOffIsNotAllowed() {
        assertEquals(
            NotificationPermission.State.APP_NOTIFICATIONS_OFF,
            NotificationPermission.stateFrom(
                permissionGranted = true,
                appNotificationsEnabled = false,
                channelImportance = NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    @Test fun turnedOffChannelIsNotAllowed() {
        assertEquals(
            NotificationPermission.State.CHANNEL_OFF,
            NotificationPermission.stateFrom(
                permissionGranted = true,
                appNotificationsEnabled = true,
                channelImportance = NotificationManager.IMPORTANCE_NONE
            )
        )
    }

    @Test fun firstAskUsesRuntimeRequest() {
        assertEquals(
            NotificationPermission.Action.REQUEST_PERMISSION,
            NotificationPermission.decideAction(
                NotificationPermission.State.PERMISSION_NOT_GRANTED,
                deniedInSession = false,
                showRationale = false
            )
        )
    }

    @Test fun deniedOnceWithRationaleAsksAgain() {
        assertEquals(
            NotificationPermission.Action.REQUEST_PERMISSION,
            NotificationPermission.decideAction(
                NotificationPermission.State.PERMISSION_NOT_GRANTED,
                deniedInSession = true,
                showRationale = true
            )
        )
    }

    @Test fun permanentlyDeniedGoesToSystemSettings() {
        assertEquals(
            NotificationPermission.Action.OPEN_SETTINGS,
            NotificationPermission.decideAction(
                NotificationPermission.State.PERMISSION_NOT_GRANTED,
                deniedInSession = true,
                showRationale = false
            )
        )
    }

    @Test fun appOrChannelOffGoesToSystemSettingsNotRuntimeRequest() {
        assertEquals(
            NotificationPermission.Action.OPEN_SETTINGS,
            NotificationPermission.decideAction(
                NotificationPermission.State.APP_NOTIFICATIONS_OFF,
                deniedInSession = false,
                showRationale = false
            )
        )
        assertEquals(
            NotificationPermission.Action.OPEN_SETTINGS,
            NotificationPermission.decideAction(
                NotificationPermission.State.CHANNEL_OFF,
                deniedInSession = false,
                showRationale = true
            )
        )
    }

    @Test fun allowedNeedsNoAction() {
        assertEquals(
            NotificationPermission.Action.NONE,
            NotificationPermission.decideAction(
                NotificationPermission.State.ALLOWED,
                deniedInSession = true,
                showRationale = false
            )
        )
    }
}
