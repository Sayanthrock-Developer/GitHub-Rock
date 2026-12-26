package com.sayanthrock.githubrock.updates

import androidx.work.Constraints
import androidx.work.NetworkType
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import java.io.IOException

/** Scheduled background update checks. Discovery only: never downloads or installs. */
data class ScheduledUpdateCheckSettings(
    val enabled: Boolean = true,
    val intervalHours: Int = DEFAULT_INTERVAL_HOURS,
    val wifiOnly: Boolean = false
) {
    val normalizedIntervalHours: Int get() = intervalHours.takeIf { it in ALLOWED_INTERVALS } ?: DEFAULT_INTERVAL_HOURS

    companion object {
        const val DEFAULT_INTERVAL_HOURS = 24
        val ALLOWED_INTERVALS = listOf(12, 24, 48)
        fun fromStored(enabled: Boolean, intervalHours: Int?, wifiOnly: Boolean) =
            ScheduledUpdateCheckSettings(enabled, intervalHours ?: DEFAULT_INTERVAL_HOURS, wifiOnly)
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
     * Hold a periodic background check while the user is actively using
     * GitHub Rock; WorkManager retries it later. A manual check the user
     * asked for always runs.
     */
    fun shouldHoldBackgroundCheck(manual: Boolean, appInForeground: Boolean): Boolean =
        !manual && appInForeground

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
