package com.sayanthrock.githubrock

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import com.sayanthrock.githubrock.ui.screens.GitHubSettingsScreen
import com.sayanthrock.githubrock.ui.theme.GitHubRockTheme

class GitHubSettingsScreenTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun settingsOpenWithoutMobileExperienceCard() {
        var openedAppearance = false

        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                GitHubSettingsScreen(
                    profile = null,
                    onOpenProfile = {},
                    onOpenAccounts = {},
                    onOpenAppearance = { openedAppearance = true },
                    onOpenDownloads = {},
                    onOpenAbout = {},
                    onOpenGitHubUrl = {},
                    onBack = {}
                )
            }
        }

        compose.onNodeWithText("Account settings").assertIsDisplayed()
        compose.onNodeWithText("Share diagnostic logs").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Share diagnostic logs").performClick()
        compose.onNodeWithText("Logs stay on this device. Nothing is uploaded automatically. Crash traces and device details may contain app data, so review the report before sharing.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").performClick()
        assertTextDoesNotExist("Mobile settings experience")
        assertTextDoesNotExist("45 GitHub tools available in the app")
        assertTextDoesNotExist("Profile and repositories use native screens. Every other supported GitHub setting opens inside GitHub Rock instead of an external browser.")
        assertTextDoesNotExist("Password, passkey, token, session, authorization, and billing changes remain on GitHub's secure pages inside a protected in-app panel. GitHub Rock never injects your OAuth token into web content.")

        compose.onNodeWithText("App customization")
            .performScrollTo()
            .performClick()
        compose.runOnIdle { assertTrue(openedAppearance) }
    }

    private fun assertTextDoesNotExist(text: String) {
        assertTrue(compose.onAllNodesWithText(text).fetchSemanticsNodes().isEmpty())
    }
}
