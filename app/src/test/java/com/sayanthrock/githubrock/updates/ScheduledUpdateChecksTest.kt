package com.sayanthrock.githubrock.updates

import androidx.work.NetworkType
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduledUpdateChecksTest {
    private fun app(
        installed: String? = "1.0.0",
        latest: String? = "1.1.0",
        ignored: String? = null,
        apk: String? = "https://github.com/o/r/releases/download/v1.1.0/app.apk",
        enabled: Boolean = true
    ) = TrackedAppEntity(
        id = 1, sourceUrl = "https://github.com/o/r", owner = "o", repository = "r",
        installedVersionName = installed, latestVersionName = latest,
        latestApkUrl = apk, ignoredVersion = ignored, enabled = enabled
    )

    @Test fun defaultsAndIntervalNormalization() {
        val defaults = ScheduledUpdateCheckSettings()
        assertTrue(defaults.enabled)
        // Fastest free background path: Android WorkManager minimum is 15 min.
        assertEquals(15, defaults.normalizedIntervalMinutes)
        assertEquals(15, ScheduledUpdateCheckSettings(true, 15).normalizedIntervalMinutes)
        assertEquals(30, ScheduledUpdateCheckSettings(true, 30).normalizedIntervalMinutes)
        assertEquals(48 * 60, ScheduledUpdateCheckSettings(true, 48 * 60).normalizedIntervalMinutes)
        assertEquals(15, ScheduledUpdateCheckSettings(true, 7).normalizedIntervalMinutes)
        assertEquals(15, ScheduledUpdateCheckSettings.fromStored(true, null, false).intervalMinutes)
        // Legacy hour settings migrate (24 h -> 1440 min).
        assertEquals(24 * 60, ScheduledUpdateCheckSettings.fromStored(true, null, false, legacyIntervalHours = 24).intervalMinutes)
        assertEquals("15 min", ScheduledUpdateCheckSettings.labelFor(15))
        assertEquals("12 h", ScheduledUpdateCheckSettings.labelFor(12 * 60))
        // Foreground must not hold the check: badge/popup update live.
        assertFalse(ScheduledUpdateCheckPolicy.shouldHoldBackgroundCheck(manual = false, appInForeground = true))
    }

    @Test fun wifiOnlyUsesUnmeteredAndBatteryConstraint() {
        assertEquals(NetworkType.UNMETERED, ScheduledUpdateCheckPolicy.networkType(ScheduledUpdateCheckSettings(true, 15, wifiOnly = true)))
        assertEquals(NetworkType.CONNECTED, ScheduledUpdateCheckPolicy.networkType(ScheduledUpdateCheckSettings(true, 15, wifiOnly = false)))
        val constraints = ScheduledUpdateCheckPolicy.constraints(ScheduledUpdateCheckSettings(true, 15, wifiOnly = true))
        assertEquals(NetworkType.UNMETERED, constraints.requiredNetworkType)
        assertTrue(constraints.requiresBatteryNotLow())
    }

    @Test fun notifyOnlyForRealNewerUnignoredVersionWithApk() {
        assertTrue(ScheduledUpdateCheckPolicy.shouldNotify(app(), emptySet()))
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(latest = "1.0.0"), emptySet()))
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(latest = "0.9.0"), emptySet()))
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(ignored = "1.1.0"), emptySet()))
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(apk = null), emptySet()))
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(enabled = false), emptySet()))
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(installed = null), emptySet()))
    }

    @Test fun skippedVersionNeverNotifiesButNewerDoes() {
        // Notification "Skip this version" stores ignoredVersion; v-prefix
        // differences must still count as the same skipped release.
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(ignored = "v1.1.0"), emptySet()))
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(ignored = "1.1"), emptySet()))
        // A newer release after the skipped one is offered again.
        assertTrue(ScheduledUpdateCheckPolicy.shouldNotify(
            app(latest = "1.2.0", ignored = "1.1.0"), emptySet()))
    }

    @Test fun dedupeSameVersionNotifiesOnce() {
        val key = ScheduledUpdateCheckPolicy.notificationKey(app())
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(app(), setOf(key)))
        // A still-newer release is a new key and notifies again.
        assertTrue(ScheduledUpdateCheckPolicy.shouldNotify(app(latest = "1.2.0"), setOf(key)))
        assertEquals(2, ScheduledUpdateCheckPolicy.pruneNotifiedKeys(setOf("a", "b", "c"), max = 2).size)
    }

    @Test fun rebuiltSameVersionNotifiesOncePerAsset() {
        val rebuilt = app(latest = "1.0.0").copy(
            rebuiltUpdateAvailable = true, latestAssetId = 11L,
            latestAssetName = "app.apk", latestAssetDigest = "sha256:bbbb"
        )
        assertTrue(ScheduledUpdateCheckPolicy.shouldNotify(rebuilt, emptySet()))
        val key = ScheduledUpdateCheckPolicy.notificationKey(rebuilt)
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(rebuilt, setOf(key)))
        // A different rebuild of the same version is a new key.
        assertTrue(ScheduledUpdateCheckPolicy.shouldNotify(
            rebuilt.copy(latestAssetId = 12L, latestAssetDigest = "sha256:dddd"), setOf(key)))
        // A skipped rebuilt file never notifies.
        assertFalse(ScheduledUpdateCheckPolicy.shouldNotify(
            rebuilt.copy(skippedAssetIdentity =
                com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository.assetIdentity(rebuilt)),
            emptySet()))
    }

    @Test fun rateLimitRespectedAndTransientClassified() {
        assertTrue(ScheduledUpdateCheckPolicy.isRateLimit(RuntimeException("HTTP 429 too many requests")))
        assertTrue(ScheduledUpdateCheckPolicy.isRateLimit(RuntimeException("API rate limit exceeded")))
        assertFalse(ScheduledUpdateCheckPolicy.isTransient(RuntimeException("HTTP 429")))
        assertTrue(ScheduledUpdateCheckPolicy.isTransient(IOException("connection reset")))
        assertTrue(ScheduledUpdateCheckPolicy.isTransient(RuntimeException("503 Service Unavailable")))
        assertFalse(ScheduledUpdateCheckPolicy.isTransient(IllegalStateException("No stable release found")))
    }
}
