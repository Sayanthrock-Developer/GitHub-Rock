package com.sayanthrock.githubrock

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sayanthrock.githubrock.data.local.DownloadEntity
import com.sayanthrock.githubrock.data.local.DownloadState
import com.sayanthrock.githubrock.ui.screens.DownloadListFilter
import com.sayanthrock.githubrock.ui.screens.DownloadsRedesignContent
import com.sayanthrock.githubrock.ui.theme.GitHubRockTheme
import org.junit.Rule
import org.junit.Test

class DownloadsScreenUiTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun downloadsOpenDirectlyToFiltersWithoutSummaryOrSourceCards() {
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                DownloadsRedesignContent(
                    downloads = emptyList(),
                    selectedFilter = DownloadListFilter.All,
                    onSelectFilter = {},
                    onPrimaryAction = {},
                    onOpenActions = {},
                    onOpenProfile = {}
                )
            }
        }

        compose.onNodeWithText("All").assertIsDisplayed()
        compose.onNodeWithText("No downloads yet").assertIsDisplayed()
        compose.onNodeWithText("Downloads").assertIsDisplayed()

        compose.onNodeWithText("Applications, build artifacts, images, and files in one clean workspace").assertDoesNotExist()
        compose.onNodeWithText("Download source").assertDoesNotExist()
        compose.onNodeWithText("Direct GitHub").assertDoesNotExist()
        compose.onNodeWithText("Change").assertDoesNotExist()
    }

    @Test
    fun everyDownloadCardShowsVisibleRemoveButton() {
        var removedId: Long? = null
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                DownloadsRedesignContent(
                    downloads = listOf(
                        DownloadEntity(
                            id = 7,
                            fileName = "example.apk",
                            sourceUrl = "https://example.com/example.apk",
                            status = DownloadState.COMPLETED.wireValue
                        )
                    ),
                    selectedFilter = DownloadListFilter.All,
                    onSelectFilter = {},
                    onPrimaryAction = {},
                    onOpenActions = {},
                    onRemoveDownload = { removedId = it.id },
                    onOpenProfile = {}
                )
            }
        }

        compose.onNodeWithText("Remove download")
            .performScrollTo()
            .assertIsDisplayed()
            .performClick()
        assert(removedId == 7L)
    }

    @Test
    fun activeDownloadCardShowsCancelAndRemoveButton() {
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                DownloadsRedesignContent(
                    downloads = listOf(
                        DownloadEntity(
                            id = 8,
                            fileName = "active.apk",
                            sourceUrl = "https://example.com/active.apk",
                            status = DownloadState.DOWNLOADING.wireValue,
                            totalBytes = 100,
                            downloadedBytes = 25
                        )
                    ),
                    selectedFilter = DownloadListFilter.All,
                    onSelectFilter = {},
                    onPrimaryAction = {},
                    onOpenActions = {},
                    onRemoveDownload = {},
                    onOpenProfile = {}
                )
            }
        }

        compose.onNodeWithText("Cancel and remove")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
