package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.Release
import com.sayanthrock.githubrock.core.model.ReleaseAsset
import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.updates.ExodusPrivacy
import com.sayanthrock.githubrock.updates.OlderVersions
import com.sayanthrock.githubrock.updates.VersionRelation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Aurora Store audit additions: Exodus tracker link + older versions. */
class AuroraEquivalentsTest {
    @Test
    fun exodusReportUrlOnlyForRealPackageNames() {
        assertEquals(
            "https://reports.exodus-privacy.eu.org/en/reports/org.videolan.vlc/latest/",
            ExodusPrivacy.reportUrl("org.videolan.vlc")
        )
        assertNull(ExodusPrivacy.reportUrl(null))
        assertNull(ExodusPrivacy.reportUrl(""))
        assertNull(ExodusPrivacy.reportUrl("not a package"))
        assertNull(ExodusPrivacy.reportUrl("https://example.com/app"))
    }

    private fun asset(id: Long, name: String) = ReleaseAsset(
        id = id,
        name = name,
        size = 1_000L,
        downloadUrl = "https://api.github.com/assets/$id",
        browserDownloadUrl = "https://github.com/o/r/releases/download/$name"
    )

    private fun app(installed: String?, pattern: String? = null) = TrackedAppEntity(
        id = 1,
        sourceUrl = "https://github.com/o/r",
        owner = "o",
        repository = "r",
        packageName = "com.example.app",
        installedVersionName = installed,
        assetPattern = pattern
    )

    @Test
    fun olderVersionsUseRealReleasesAndFlagDowngrades() {
        val releases = listOf(
            Release(id = 3, tagName = "v2.0", assets = listOf(asset(3, "app-2.0.apk"))),
            Release(id = 2, tagName = "v1.5", assets = listOf(asset(2, "app-1.5.apk"))),
            Release(id = 1, tagName = "v1.0", draft = true, assets = listOf(asset(1, "app-1.0.apk"))),
            Release(id = 0, tagName = "v0.9", assets = listOf(asset(0, "notes.txt")))
        )
        val options = OlderVersions.options(releases, app(installed = "1.5"))
        assertEquals(listOf("v2.0", "v1.5"), options.map { it.tag })
        assertFalse(options[0].isDowngradeOrSame)
        assertTrue(options[1].isDowngradeOrSame)
    }

    @Test
    fun downgradeOptionsOnlyStrictlyOlder() {
        val releases = listOf(
            Release(id = 4, tagName = "v2.0", assets = listOf(asset(4, "app-2.0.apk"))),
            Release(id = 3, tagName = "v1.5", assets = listOf(asset(3, "app-1.5.apk"))),
            Release(id = 2, tagName = "v1.4", assets = listOf(asset(2, "app-1.4.apk"))),
            Release(id = 1, tagName = "v1.0", assets = listOf(asset(1, "app-1.0.apk")))
        )
        val all = OlderVersions.options(releases, app(installed = "1.5"))
        assertEquals(
            listOf(VersionRelation.NEWER, VersionRelation.SAME,
                VersionRelation.DOWNGRADE, VersionRelation.DOWNGRADE),
            all.map { it.relation }
        )
        val downgrades = OlderVersions.downgradeOptions(releases, app(installed = "1.5"))
        assertEquals(listOf("v1.4", "v1.0"), downgrades.map { it.tag })
        // No installed version: nothing is offered as a downgrade.
        assertTrue(OlderVersions.downgradeOptions(releases, app(installed = null)).isEmpty())
        assertEquals(VersionRelation.UNKNOWN, OlderVersions.relation("nightly", "1.5"))
    }

    @Test
    fun olderVersionsHonourApkFileFilter() {
        val releases = listOf(
            Release(
                id = 1,
                tagName = "v1.0",
                assets = listOf(asset(1, "app-x86_64.apk"), asset(2, "app-arm64.apk"))
            )
        )
        val options = OlderVersions.options(releases, app(installed = null, pattern = "arm64"))
        assertEquals("app-arm64.apk", options.single().assetName)
        assertFalse(options.single().isDowngradeOrSame)
    }
}
