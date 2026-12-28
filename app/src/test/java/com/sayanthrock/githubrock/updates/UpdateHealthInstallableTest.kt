package com.sayanthrock.githubrock.updates

import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.hasPendingAppUpdate
import com.sayanthrock.githubrock.data.repository.isInstallableDownload
import com.sayanthrock.githubrock.ui.screens.normalizeAppName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateHealthInstallableTest {
    private fun app(
        pkg: String? = null, installed: String? = null,
        latest: String? = "v1.2", apk: String? = "https://example.com/a.apk"
    ) = TrackedAppEntity(
        sourceUrl = "https://github.com/o/r", owner = "o", repository = "r",
        packageName = pkg, installedVersionName = installed,
        latestVersionName = latest, latestApkUrl = apk
    )

    @Test fun unlinkedWithApkIsInstallableNotUpdate() {
        val a = app()
        assertTrue(isInstallableDownload(a))
        assertFalse(hasPendingAppUpdate(a))
    }

    @Test fun installedNewerIsUpdateNotInstallable() {
        val a = app(pkg = "com.example.r", installed = "1.1")
        assertTrue(hasPendingAppUpdate(a))
        assertFalse(isInstallableDownload(a))
    }

    @Test fun healthDistinguishesNotLinkedFromNotInstalled() {
        val summary = UpdateHealth.summarize(
            listOf(app(), app(pkg = "com.example.r"), app(pkg = "com.example.x", installed = "1.0"))
        )
        assertEquals(1, summary.notLinked)
        assertEquals(1, summary.notInstalled)
    }

    @Test fun normalizeMatchesRepoAndLabel() {
        assertEquals(normalizeAppName("GitHub-Rock"), normalizeAppName("GitHub Rock"))
        assertEquals("githubrock", normalizeAppName("github_rock"))
    }
}
