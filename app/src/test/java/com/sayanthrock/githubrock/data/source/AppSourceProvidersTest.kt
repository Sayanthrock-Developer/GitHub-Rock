package com.sayanthrock.githubrock.data.source

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppSourceProvidersTest {
    @Test
    fun detectsSupportedReleaseHosts() {
        assertEquals(AppSourceKind.GITHUB_RELEASES, AppSourceProviders.detect("https://github.com/owner/app"))
        assertEquals(AppSourceKind.GITLAB_RELEASES, AppSourceProviders.detect("https://gitlab.com/group/subgroup/app"))
        assertEquals(AppSourceKind.FORGEJO_RELEASES, AppSourceProviders.detect("https://codeberg.org/owner/app"))
    }

    @Test
    fun detectsDirectApkLinks() {
        assertEquals(AppSourceKind.DIRECT_APK, AppSourceProviders.detect("https://downloads.example.org/releases/app.apk"))
    }

    @Test
    fun rejectsUnsupportedAndInsecureSources() {
        assertEquals(AppSourceKind.UNSUPPORTED, AppSourceProviders.detect("http://github.com/owner/app"))
        assertEquals(AppSourceKind.UNSUPPORTED, AppSourceProviders.detect("https://example.org/app"))
        assertNull(AppSourceProviders.normalize("http://github.com/owner/app"))
    }

    @Test
    fun normalizesRepositoryUrlsAndRemovesGitSuffix() {
        assertEquals("https://github.com/owner/app", AppSourceProviders.normalize("https://github.com/owner/app.git/releases"))
        assertEquals("https://codeberg.org/owner/app", AppSourceProviders.normalize("https://codeberg.org/owner/app/issues"))
        assertEquals("https://gitlab.com/group/subgroup/app", AppSourceProviders.normalize("https://gitlab.com/group/subgroup/app/-/releases"))
    }

    @Test
    fun providerIsAvailableOnlyForImplementedAdapters() {
        assertTrue(AppSourceProviders.provider("https://gitlab.com/group/app") != null)
        assertTrue(AppSourceProviders.provider("https://f-droid.org/packages/org.example.app/") != null)
        assertNull(AppSourceProviders.provider("https://example.org/app"))
    }

    @Test
    fun detectsFdroidAndIzzyOnDroidPackagePages() {
        assertEquals(
            AppSourceKind.FDROID,
            AppSourceProviders.detect("https://f-droid.org/packages/org.example.app/")
        )
        assertEquals(
            AppSourceKind.FDROID,
            AppSourceProviders.detect("https://f-droid.org/en/packages/org.example.app/")
        )
        assertEquals(
            AppSourceKind.IZZYONDROID,
            AppSourceProviders.detect("https://apt.izzysoft.de/fdroid/index/apk/org.example.app")
        )
        assertEquals(
            "org.example.app",
            AppSourceProviders.packageName("https://f-droid.org/packages/org.example.app/")
        )
        assertEquals(
            "org.example.app",
            AppSourceProviders.packageName("https://apt.izzysoft.de/fdroid/index/apk/org.example.app")
        )
        assertEquals(
            "https://f-droid.org/packages/org.example.app/",
            AppSourceProviders.normalize("https://f-droid.org/en/packages/org.example.app/")
        )
        assertEquals(
            "https://apt.izzysoft.de/fdroid/index/apk/org.example.app",
            AppSourceProviders.normalize("https://apt.izzysoft.de/fdroid/index/apk/org.example.app")
        )
        // A bare domain or a non-package path is not a package page.
        assertEquals(AppSourceKind.UNSUPPORTED, AppSourceProviders.detect("https://f-droid.org/"))
        assertNull(AppSourceProviders.packageName("https://github.com/owner/app"))
    }

    @Test
    fun parsesFdroidIndexChoosingSuggestedVersionWithHash() {
        val hash = "a".repeat(64)
        val index = """
            {"apps":[{"packageName":"org.example.app","suggestedVersionCode":200}],
             "packages":{"org.example.app":[
               {"versionName":"2.1","versionCode":210,"apkName":"org.example.app_210.apk",
                "hash":"${"b".repeat(64)}","hashType":"sha256","size":3000,"added":1700000000000},
               {"versionName":"2.0","versionCode":200,"apkName":"org.example.app_200.apk",
                "hash":"$hash","hashType":"sha256","size":2000,"added":1690000000000}
             ]}}
        """.trimIndent()
        val release = parseFdroidRepoIndex(
            index, "org.example.app", "https://f-droid.org/repo",
            "https://f-droid.org/packages/org.example.app/", "F-Droid"
        )
        assertEquals("2.0", release?.version)
        assertEquals("https://f-droid.org/repo/org.example.app_200.apk", release?.apkUrl)
        assertEquals("org.example.app_200.apk", release?.apkName)
        assertEquals(2000L, release?.apkSize)
        assertEquals("sha256:$hash", release?.digest)
        assertNull(
            parseFdroidRepoIndex(index, "org.missing.app", "https://f-droid.org/repo", "x", "F-Droid")
        )
    }
}
