package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import com.sayanthrock.githubrock.updates.ScheduledUpdateCheckPolicy
import com.sayanthrock.githubrock.updates.UpdateHealth
import com.sayanthrock.githubrock.updates.UpdateHealthIssue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Obtainium 1.7.6 audit additions: version parsing, health, background hold. */
class Obtainium176Test {
    @Test
    fun channelLabelBeforeVersionIsMatched() {
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("stable-1.2.4", "1.2.3"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("beta_v3", "2"))
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("release-2026.2", "2026.1"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("stable-1.2.3", "1.2.3"))
        assertTrue(GitHubAppUpdateRepository.sameVersion("stable-1.2.3", "v1.2.3"))
    }

    @Test
    fun realApkVersionNameSuffixesAreParsed() {
        assertTrue(GitHubAppUpdateRepository.isNewerVersion("1.2.4", "1.2.3 (45)"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("1.2.3+46", "1.2.3 (45)"))
        assertFalse(GitHubAppUpdateRepository.isNewerVersion("nightly-build", "1.0"))
    }

    private fun app(
        id: Long,
        pkg: String?,
        installed: String?,
        cert: String? = null
    ) = TrackedAppEntity(
        id = id,
        sourceUrl = "https://github.com/o/r$id",
        owner = "o",
        repository = "r$id",
        packageName = pkg,
        installedVersionName = installed,
        trustedCertificateSha256 = cert
    )

    @Test
    fun updateHealthChecksUseRealStoredState() {
        val apps = listOf(
            app(1, "com.example.a", "1.0", cert = "abc"),
            app(2, "com.example.b", null),
            app(3, "com.example.c", "2.0"),
            app(4, "com.example.a", "1.0", cert = "abc")
        )
        val summary = UpdateHealth.summarize(apps)
        assertEquals(4, summary.total)
        assertEquals(1, summary.notInstalled)
        assertEquals(1, summary.noCertificateHash)
        assertEquals(2, summary.multipleSources)
        assertEquals(0, summary.healthy)
        assertTrue(UpdateHealthIssue.NotInstalled in UpdateHealth.issuesFor(apps[1], apps))
        assertEquals(3, UpdateHealth.visible(apps, hideNonInstalled = true).size)
        assertEquals(4, UpdateHealth.visible(apps, hideNonInstalled = false).size)
    }

    @Test
    fun backgroundCheckHeldOnlyWhileAppInUse() {
        assertFalse(ScheduledUpdateCheckPolicy.shouldHoldBackgroundCheck(manual = false, appInForeground = true))
        assertFalse(ScheduledUpdateCheckPolicy.shouldHoldBackgroundCheck(manual = true, appInForeground = true))
        assertFalse(ScheduledUpdateCheckPolicy.shouldHoldBackgroundCheck(manual = false, appInForeground = false))
    }
}
