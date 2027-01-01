package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.data.local.TrackedAppEntity
import com.sayanthrock.githubrock.data.repository.GitHubAppUpdateRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SameRepositoryAppsTest {
    private fun app(
        id: Long,
        sourceUrl: String = "https://github.com/example/apps",
        assetPattern: String? = null
    ) = TrackedAppEntity(
        id = id,
        sourceUrl = sourceUrl,
        owner = "example",
        repository = "apps",
        assetPattern = assetPattern
    )

    @Test
    fun secondAppWithDifferentFilterIsNotADuplicate() {
        val rows = listOf(app(1), app(2, assetPattern = "auth"))
        assertNull(
            GitHubAppUpdateRepository.findSameRepositoryApp(
                rows, "https://github.com/example/apps", "photos"
            )
        )
    }

    @Test
    fun sameFilterFromSameRepositoryIsADuplicate() {
        val rows = listOf(app(1), app(2, assetPattern = "*Photos*.apk"))
        assertEquals(
            2L,
            GitHubAppUpdateRepository.findSameRepositoryApp(
                rows, "https://github.com/Example/Apps", " *photos*.APK "
            )?.id
        )
    }

    @Test
    fun blankFilterAndOtherRepositoryNeverMatch() {
        val rows = listOf(
            app(1),
            app(2, sourceUrl = "https://codeberg.org/example/apps", assetPattern = "photos")
        )
        assertNull(
            GitHubAppUpdateRepository.findSameRepositoryApp(
                rows, "https://github.com/example/apps", "  "
            )
        )
        assertNull(
            GitHubAppUpdateRepository.findSameRepositoryApp(
                rows, "https://github.com/example/apps", "photos"
            )
        )
    }
}
