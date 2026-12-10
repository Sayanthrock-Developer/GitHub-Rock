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
        assertNull(AppSourceProviders.provider("https://f-droid.org/packages/org.example.app/"))
    }
}
