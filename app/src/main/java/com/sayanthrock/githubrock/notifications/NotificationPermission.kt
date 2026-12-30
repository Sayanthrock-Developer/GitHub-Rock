package com.sayanthrock.githubrock.notifications

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat

/**
 * Single source of truth for whether GitHub Rock may actually post a system
 * notification, and for what an "Allow notifications" tap should do next.
 *
 * Android has three separate switches and every one of them can silently
 * swallow a notification:
 * 1. the Android 13+ runtime permission
 *    (`android.permission.POST_NOTIFICATIONS`, declared in the manifest);
 * 2. the per-app notification toggle in system settings
 *    ([NotificationManagerCompat.areNotificationsEnabled]);
 * 3. a single notification channel turned off by the user
 *    (importance [NotificationManager.IMPORTANCE_NONE]).
 *
 * Checking only the runtime permission (as several screens used to) reports
 * "Allowed" while nothing can be delivered, and re-launching the runtime
 * request after a permanent denial shows no dialog at all, so the button
 * looks dead. [decideAction] sends those cases to the real system
 * notification settings instead.
 */
object NotificationPermission {

    enum class State {
        /** A notification posted now will be shown. */
        ALLOWED,

        /** Android 13+ runtime permission not granted yet. */
        PERMISSION_NOT_GRANTED,

        /** Permission granted (or not needed), but notifications are off for the app. */
        APP_NOTIFICATIONS_OFF,

        /** App notifications on, but this channel is turned off. */
        CHANNEL_OFF
    }

    enum class Action {
        NONE,
        REQUEST_PERMISSION,
        OPEN_SETTINGS
    }

    fun state(context: Context, channelId: String? = null): State {
        val permissionGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        val channelImportance = if (channelId != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val system = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            system?.getNotificationChannel(channelId)?.importance
        } else {
            null
        }
        return stateFrom(
            permissionGranted = permissionGranted,
            appNotificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled(),
            channelImportance = channelImportance
        )
    }

    /** Pure state logic, kept separate so it is unit-testable without Android. */
    fun stateFrom(
        permissionGranted: Boolean,
        appNotificationsEnabled: Boolean,
        channelImportance: Int?
    ): State = when {
        !permissionGranted -> State.PERMISSION_NOT_GRANTED
        !appNotificationsEnabled -> State.APP_NOTIFICATIONS_OFF
        channelImportance == NotificationManager.IMPORTANCE_NONE -> State.CHANNEL_OFF
        else -> State.ALLOWED
    }

    fun canPost(context: Context, channelId: String? = null): Boolean =
        state(context, channelId) == State.ALLOWED

    /**
     * What an "Allow notifications" tap should do.
     *
     * [deniedInSession] means the runtime request already came back denied in
     * this screen session. Combined with Android reporting no rationale, that
     * is a permanent denial: launching the request again shows nothing, so
     * the only real path is system settings. App-level or channel-level off
     * can never be fixed by the runtime request either.
     */
    fun decideAction(state: State, deniedInSession: Boolean, showRationale: Boolean): Action =
        when (state) {
            State.ALLOWED -> Action.NONE
            State.APP_NOTIFICATIONS_OFF, State.CHANNEL_OFF -> Action.OPEN_SETTINGS
            State.PERMISSION_NOT_GRANTED ->
                if (deniedInSession && !showRationale) Action.OPEN_SETTINGS
                else Action.REQUEST_PERMISSION
        }

    fun showRationale(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return false
        val activity = findActivity(context) ?: return false
        return ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.POST_NOTIFICATIONS
        )
    }

    /** Opens this app's system notification settings, with an app-details fallback. */
    fun openSettings(context: Context): Boolean {
        val opened = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        }.isSuccess
        if (opened) return true
        return runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
    }

    /**
     * True when Android battery optimisation will not delay this app's
     * background WorkManager checks. WorkManager periodic work is inexact
     * by design (15-minute minimum, Doze may delay it); there is no exact
     * alarm here, so exemption is guidance, never a promise of instant
     * delivery.
     */
    fun isIgnoringBatteryOptimizations(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return true
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return power?.isIgnoringBatteryOptimizations(context.packageName) == true
    }

    /** Opens the system battery-optimisation list so the user can exempt GitHub Rock. */
    fun openBatterySettings(context: Context): Boolean {
        val opened = runCatching {
            context.startActivity(
                Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
        if (opened) return true
        return runCatching {
            context.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", context.packageName, null)
                ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.isSuccess
    }

    private fun findActivity(context: Context): Activity? {
        var current: Context? = context
        while (current is ContextWrapper) {
            if (current is Activity) return current
            current = current.baseContext
        }
        return current as? Activity
    }
}
