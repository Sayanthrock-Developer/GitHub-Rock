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
        assertFalse(defaults.enabled)
        assertEquals(24, defaults.normalizedIntervalHours)
        assertEquals(12, ScheduledUpdateCheckSettings(true, 12).normalizedIntervalHours)
        assertEquals(48, ScheduledUpdateCheckSettings(true, 48).normalizedIntervalHours)
        assertEquals(24, ScheduledUpdateCheckSettings(true, 7).normalizedIntervalHours)
        assertEquals(24, ScheduledUpdateCheckSettings.fromStored(true, null, false).intervalHours)
    }

    @Test fun wifiOnlyUsesUnmeteredAndBatteryConstraint() {
        assertEquals(NetworkType.UNMETERED, ScheduledUpdateCheckPolicy.networkType(ScheduledUpdateCheckSettings(true, 24, wifiOnly = true)))
        assertEquals(NetworkType.CONNECTED, ScheduledUpdateCheckPolicy.networkType(ScheduledUpdateCheckSettings(true, 24, wifiOnly = false)))
        val constraints = ScheduledUpdateCheckPolicy.constraints(ScheduledUpdateCheckSettings(true, 24, wifiOnly = true))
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
