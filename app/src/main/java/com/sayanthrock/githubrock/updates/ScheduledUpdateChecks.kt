package com.sayanthrock.githubrock.updates

import androidx.work.Constraints
import androidx.work.NetworkType
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import java.io.IOException

/** Scheduled background update checks. Discovery only: never downloads or installs. */
data class ScheduledUpdateCheckSettings(
    val enabled: Boolean = true,
    val intervalMinutes: Int = DEFAULT_INTERVAL_MINUTES,
    val wifiOnly: Boolean = false
) {
    val normalizedIntervalMinutes: Int get() = intervalMinutes.takeIf { it in ALLOWED_INTERVALS_MINUTES } ?: DEFAULT_INTERVAL_MINUTES
    val intervalLabel: String get() = labelFor(normalizedIntervalMinutes)

    companion object {
        const val DEFAULT_INTERVAL_MINUTES = 15
        // 15 minutes is Android WorkManager's minimum periodic interval.
        val ALLOWED_INTERVALS_MINUTES = listOf(15, 30, 60, 12 * 60, 24 * 60, 48 * 60)
        fun labelFor(minutes: Int): String = when {
            minutes < 60 -> "$minutes min"
            minutes % 60 == 0 -> "${minutes / 60} h"
            else -> "$minutes min"
        }
        fun fromStored(enabled: Boolean, intervalMinutes: Int?, wifiOnly: Boolean, legacyIntervalHours: Int? = null) =
            ScheduledUpdateCheckSettings(
                enabled,
                intervalMinutes ?: legacyIntervalHours?.times(60) ?: DEFAULT_INTERVAL_MINUTES,
                wifiOnly
            )
    }
}

object ScheduledUpdateCheckPolicy {
    /** Network/battery aware: unmetered when Wi-Fi-only, never on a low battery. */
    fun constraints(settings: ScheduledUpdateCheckSettings): Constraints = Constraints.Builder()
        .setRequiredNetworkType(if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED)
        .setRequiresBatteryNotLow(true)
        .build()

    fun networkType(settings: ScheduledUpdateCheckSettings): NetworkType =
        if (settings.wifiOnly) NetworkType.UNMETERED else NetworkType.CONNECTED

    /**
     * Stable dedupe key: same app + same offered version notifies only once.
     * A rebuilt same-version file (#461) keys on its asset identity too, so a
     * different rebuild notifies again while the same rebuild does not.
     */
    fun notificationKey(app: TrackedAppEntity): String =
        "${app.sourceUrl.lowercase()}|${app.latestVersionName.orEmpty()}|${app.installedVersionName.orEmpty()}" +
            if (app.rebuiltUpdateAvailable) "|rebuilt:${GitHubAppUpdateRepository.assetIdentity(app).orEmpty()}" else ""

    fun shouldNotify(app: TrackedAppEntity, alreadyNotified: Set<String>): Boolean =
        app.enabled && !app.permanentlyIgnored &&
            !app.latestApkUrl.isNullOrBlank() &&
            app.latestVersionName != null &&
            !GitHubAppUpdateRepository.sameVersion(app.latestVersionName, app.ignoredVersion) &&
            (GitHubAppUpdateRepository.isNewerVersion(app.latestVersionName, app.installedVersionName) ||
                (app.rebuiltUpdateAvailable &&
                    GitHubAppUpdateRepository.sameVersion(app.latestVersionName, app.installedVersionName) &&
                    GitHubAppUpdateRepository.assetIdentity(app) != app.skippedAssetIdentity)) &&
            notificationKey(app) !in alreadyNotified

    /**
     * Never hold a check just because GitHub Rock is in the foreground:
     * the user asked for a new release to appear in-app at once, and the
     * Downloads badge/popup read the same database the worker updates.
     */
    fun shouldHoldBackgroundCheck(manual: Boolean, appInForeground: Boolean): Boolean = false

    fun isRateLimit(error: Throwable): Boolean {
        val message = generateSequence(error) { it.cause }.joinToString(" ") { it.message.orEmpty() }
        return "429" in message || "rate limit" in message.lowercase() ||
            "too many requests" in message.lowercase()
    }

    /** Transient = worth a WorkManager retry; permanent (no release, bad source) is not. */
    fun isTransient(error: Throwable): Boolean {
        if (isRateLimit(error)) return false // respect the limit; next period retries
        if (generateSequence(error) { it.cause }.any { it is IOException }) return true
        val message = error.message.orEmpty().lowercase()
        return listOf("timeout", "timed out", "502", "503", "504", "temporarily", "connection")
            .any { it in message }
    }

    /** Keep the dedupe set bounded; newest keys win. */
    fun pruneNotifiedKeys(keys: Set<String>, max: Int = 200): Set<String> =
        if (keys.size <= max) keys else keys.toList().takeLast(max).toSet()
}
