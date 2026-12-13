package com.sayanthrock.githubrock

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.security.StoredAccount
import com.sayanthrock.githubrock.core.security.StoredTokens
import com.sayanthrock.githubrock.ui.DeviceAuthState
import com.sayanthrock.githubrock.ui.screens.LoginScreen
import com.sayanthrock.githubrock.ui.screens.LoginScreenV2
import com.sayanthrock.githubrock.ui.theme.GitHubRockTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class LoginScreenTest {
    @get:Rule val compose = createComposeRule()

    @Test fun primaryLoginOptionsAndGuestNavigationAreVisible() {
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(),
                    onLogin = {},
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                )
            }
        }

        compose.onNodeWithText("Application Login").assertIsDisplayed()
        compose.onNodeWithText("Secure application login").assertIsDisplayed()
        compose.onNodeWithContentDescription("Continue with GitHub").assertIsDisplayed()
        compose.onNodeWithContentDescription("Sign in with a one-time code").assertIsDisplayed()
        compose.onNodeWithContentDescription("Continue with public repositories")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("GitHub Rock · secure developer access").performScrollTo().assertIsDisplayed()
    }

    @Test fun primaryButtonStartsGitHubDeviceFlow() {
        var deviceLoginStarted = false
        var loginStarted = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(),
                    onLogin = { loginStarted = true },
                    onDeviceCodeLogin = { deviceLoginStarted = true },
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                )
            }
        }

        compose.onNodeWithContentDescription("Continue with GitHub").performClick()
        compose.runOnIdle {
            assertTrue(deviceLoginStarted)
            assertFalse(loginStarted)
        }
    }

    @Test fun browserSignInStartsBrowserOAuthFlow() {
        var browserLoginStarted = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(),
                    onLogin = {},
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                    onBrowserLogin = { browserLoginStarted = true },
                    browserLoginConfigured = true,
                )
            }
        }

        compose.onNodeWithContentDescription("Sign in in browser").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(browserLoginStarted) }
    }

    @Test fun quickLoginStaysEnabledWhenBrowserBackendIsNotConfigured() {
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(),
                    onLogin = {},
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                    browserLoginConfigured = false,
                )
            }
        }

        compose.onNodeWithContentDescription("Continue with GitHub").assertIsEnabled()
        compose.onNodeWithContentDescription("Sign in in browser").assertDoesNotExist()
    }

    @Test fun oneTimeCodeOptionStartsGitHubDeviceFlow() {
        var deviceLoginStarted = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(),
                    onLogin = {},
                    onDeviceCodeLogin = { deviceLoginStarted = true },
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                )
            }
        }

        compose.onNodeWithContentDescription("Sign in with a one-time code").performClick()
        compose.runOnIdle { assertTrue(deviceLoginStarted) }
    }

    @Test fun unconfiguredBuildDisablesGitHubLoginButKeepsGuestAccess() {
        var guestContinued = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = false,
                    loading = false,
                    auth = DeviceAuthState(),
                    onLogin = {},
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = { guestContinued = true },
                )
            }
        }

        compose.onNodeWithContentDescription("Continue with GitHub").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Sign in with a one-time code").assertIsNotEnabled()
        compose.onNodeWithText(
            "GitHub authorization is not configured in this build. Public repository access remains available."
        ).performScrollTo().assertIsDisplayed()
        compose.onNodeWithContentDescription("Continue with public repositories")
            .performScrollTo()
            .performClick()
        compose.runOnIdle { assertTrue(guestContinued) }
    }

    @Test fun authorizationCardShowsDeviceCodeAndOpensGitHub() {
        val verificationUri = "https://github.com/login/device"
        var openedUrl: String? = null
        var checked = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(
                        code = DeviceCodeResponse(
                            deviceCode = "device-code",
                            userCode = "ABCD-EFGH",
                            verificationUri = verificationUri,
                            expiresIn = 900,
                            interval = 5
                        ),
                        status = "Waiting for approval on GitHub…"
                    ),
                    onLogin = {},
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = { openedUrl = it },
                    onCheckAuthorization = { checked = true },
                    onGuest = {},
                )
            }
        }

        compose.onNodeWithText("Authorize GitHub Rock").assertIsDisplayed()
        compose.onNodeWithText("ABCD-EFGH", substring = false).assertIsDisplayed()
        compose.onNodeWithContentDescription("Copy GitHub verification code").assertIsDisplayed()
        compose.onNodeWithContentDescription("Open GitHub authorization page")
            .performScrollTo()
            .performClick()
        compose.runOnIdle { assertEquals(verificationUri, openedUrl) }
        compose.onNodeWithContentDescription("Check GitHub authorization")
            .performScrollTo()
            .performClick()
        compose.runOnIdle { assertTrue(checked) }
        compose.onNodeWithText("Continue without an account")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test fun expiredCodeIsMarkedAndCanBeRestarted() {
        var restarted = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(
                        code = DeviceCodeResponse(
                            deviceCode = "expired-device-code",
                            userCode = "ABCD-EFGH",
                            verificationUri = "https://github.com/login/device",
                            expiresIn = 0,
                            interval = 5
                        )
                    ),
                    onLogin = { restarted = true },
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                )
            }
        }

        compose.onNodeWithText("Code expired").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Start over").performScrollTo().performClick()
        compose.runOnIdle { assertTrue(restarted) }
    }

    @Test fun authorizationErrorRetriesDeviceFlowNotBrowserOAuth() {
        var browserRetried = false
        var deviceFlowRetried = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreen(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(error = "GitHub authorization was denied."),
                    onLogin = { browserRetried = true },
                    onDeviceCodeLogin = { deviceFlowRetried = true },
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                )
            }
        }

        compose.onNodeWithText("Authorization needs another try").assertIsDisplayed()
        compose.onNodeWithContentDescription("Retry GitHub authorization")
            .performScrollTo()
            .performClick()
        compose.runOnIdle {
            assertTrue(deviceFlowRetried)
            assertFalse(browserRetried)
        }
    }

    @Test fun savedAccountsShowForOneTapQuickSignIn() {
        var switchedAccountId: String? = null
        val saved = listOf(
            StoredAccount(
                id = "sayanth",
                login = "sayanth",
                name = "Sayanth Rock",
                avatarUrl = null,
                tokens = StoredTokens("tok", null, null, null)
            )
        )
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreenV2(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(),
                    onLogin = {},
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = {},
                    onCheckAuthorization = {},
                    onGuest = {},
                    savedAccounts = saved,
                    onQuickSwitchAccount = { switchedAccountId = it }
                )
            }
        }

        compose.onNodeWithText("Saved accounts · 1-tap sign in").assertIsDisplayed()
        compose.onNodeWithContentDescription("Quick sign in as @sayanth").performClick()
        compose.runOnIdle { assertEquals("sayanth", switchedAccountId) }
    }

    @Test fun autoOpenVerificationUrlLaunchesDirectUriOnce() {
        var openedUrl: String? = null
        var consumed = false
        compose.setContent {
            GitHubRockTheme(dynamicColor = false) {
                LoginScreenV2(
                    configured = true,
                    loading = false,
                    auth = DeviceAuthState(
                        code = DeviceCodeResponse(
                            deviceCode = "dev-1",
                            userCode = "ABCD-EFGH",
                            verificationUri = "https://github.com/login/device",
                            expiresIn = 900,
                            interval = 5
                        ),
                        autoOpenVerificationUrl = true
                    ),
                    onLogin = {},
                    onDeviceCodeLogin = {},
                    onOpenGitHubUrl = { openedUrl = it },
                    onCheckAuthorization = {},
                    onGuest = {},
                    onConsumeAutoOpenVerificationUrl = { consumed = true }
                )
            }
        }

        compose.runOnIdle {
            assertEquals("https://github.com/login/device?user_code=ABCD-EFGH", openedUrl)
            assertTrue(consumed)
        }
    }
}
