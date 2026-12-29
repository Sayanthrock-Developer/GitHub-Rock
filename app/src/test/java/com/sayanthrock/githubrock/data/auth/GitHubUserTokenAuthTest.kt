package com.sayanthrock.githubrock.data.auth

import com.sayanthrock.githubrock.core.network.BackendDeviceTokenResponse
import com.sayanthrock.githubrock.core.network.GitHubAuthApi
import com.sayanthrock.githubrock.core.network.isGitHubTokenHost
import com.sayanthrock.githubrock.core.network.shouldAttachGitHubToken
import com.sayanthrock.githubrock.data.backend.toDeviceTokenResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.Query

class GitHubUserTokenAuthTest {
    @Test fun tokenEndpointsSendCredentialsInFormBodyNotUrl() {
        listOf("requestDeviceCode", "requestToken", "refreshToken").forEach { name ->
            val method = GitHubAuthApi::class.java.methods.first { it.name == name }
            assertTrue(name, method.isAnnotationPresent(FormUrlEncoded::class.java))
            method.parameterAnnotations.flatten().forEach { annotation ->
                assertFalse(name, annotation is Query)
            }
            assertTrue(name, method.parameterAnnotations.flatten().any { it is Field })
        }
    }

    @Test fun refreshUsabilityRespectsExpirySkew() {
        assertTrue(isRefreshTokenUsable("ghr_x", 10_000L, 1_000L))
        assertFalse(isRefreshTokenUsable("ghr_x", 1_030L, 1_000L))
        assertFalse(isRefreshTokenUsable("", null, 1_000L))
        assertFalse(isRefreshTokenUsable(null, null, 1_000L))
        assertTrue(isRefreshTokenUsable("ghr_x", null, 1_000L))
    }

    @Test fun backendBadRefreshTokenIsPreserved() {
        assertEquals(
            "bad_refresh_token",
            BackendDeviceTokenResponse(state = "bad_refresh_token").toDeviceTokenResponse().error
        )
        assertEquals(
            "bad_refresh_token",
            BackendDeviceTokenResponse(state = "error", message = "bad_refresh_token")
                .toDeviceTokenResponse().error
        )
    }

    @Test fun errorClassificationDistinguishesThreeLimits() {
        assertEquals(
            GitHubAuthFailure.SessionExpiredOrRevoked,
            classifyGitHubAuthError(401, """{"message":"Bad credentials"}""").failure
        )
        val sso = classifyGitHubAuthError(
            403,
            """{"message":"Resource protected by organization SAML enforcement"}""",
            ssoHeader = "required; url=https://github.com/orgs/acme/sso?authorization_request=abc"
        )
        assertEquals(GitHubAuthFailure.SsoAuthorizationRequired, sso.failure)
        assertEquals("https://github.com/orgs/acme/sso?authorization_request=abc", sso.ssoUrl)
        assertEquals(
            GitHubAuthFailure.AppPermissionOrInstallation,
            classifyGitHubAuthError(
                403, """{"message":"Resource not accessible by integration"}"""
            ).failure
        )
        assertEquals(
            GitHubAuthFailure.RateLimited,
            classifyGitHubAuthError(403, """{"message":"API rate limit exceeded"}""").failure
        )
        assertEquals(
            GitHubAuthFailure.NotFoundOrNoAccess,
            classifyGitHubAuthError(404, """{"message":"Not Found"}""").failure
        )
    }

    @Test fun notificationsHonestForGitHubAppTokenOnly() {
        assertEquals(
            GitHubAuthFailure.NotificationsUnavailableForAppToken,
            classifyGitHubAuthError(
                403, "{}", accessToken = "ghu_example", notificationsEndpoint = true
            ).failure
        )
        // A PAT/OAuth token failure is not blamed on the GitHub App limit.
        assertEquals(
            GitHubAuthFailure.AppPermissionOrInstallation,
            classifyGitHubAuthError(
                403, "{}", accessToken = "ghp_example", notificationsEndpoint = true
            ).failure
        )
        assertTrue(isGitHubAppUserToken("ghu_example"))
        assertFalse(isGitHubAppUserToken("gho_example"))
    }

    @Test fun ssoHeaderUrlMustBeGitHubOrgSso() {
        assertNull(parseSsoAuthorizationUrl("required; url=https://evil.example/orgs/acme/sso"))
        assertNull(parseSsoAuthorizationUrl("partial-results; organizations=123"))
        assertNull(parseSsoAuthorizationUrl(null))
    }

    @Test fun tokenHostsExcludeSignedDownloadHosts() {
        assertTrue(isGitHubTokenHost("api.github.com"))
        assertTrue(isGitHubTokenHost("raw.githubusercontent.com"))
        assertFalse(isGitHubTokenHost("objects.githubusercontent.com"))
        assertFalse(isGitHubTokenHost("release-assets.githubusercontent.com"))
        assertFalse(isGitHubTokenHost("anything.github.com"))
        assertFalse(isGitHubTokenHost("github.com.evil.example"))
    }

    @Test fun organizationSsoUrlRejectsCraftedLogins() {
        assertEquals(
            "https://github.com/orgs/acme/sso",
            GitHubAppConfig.organizationSsoUrl("@acme")
        )
        assertEquals(
            "https://github.com/settings/security",
            GitHubAppConfig.organizationSsoUrl("../../settings")
        )
    }

    @Test fun acceptedPermissionsHeaderParsesSetsAndAlternatives() {
        assertEquals(
            listOf(listOf("pull_requests: write", "contents: read")),
            parseAcceptedGitHubPermissions("pull_requests=write,contents=read")
        )
        assertEquals(
            listOf(
                listOf("contents: write"),
                listOf("contents: write", "workflows: write")
            ),
            parseAcceptedGitHubPermissions("contents=write; contents=write,workflows=write")
        )
        assertEquals(emptyList<List<String>>(), parseAcceptedGitHubPermissions(null))
        assertEquals(emptyList<List<String>>(), parseAcceptedGitHubPermissions("garbage"))
        assertEquals(
            listOf(listOf("metadata: read")),
            parseAcceptedGitHubPermissions("metadata=read,evil=<script>")
        )
    }

    @Test fun permissionErrorNamesAcceptedPermission() {
        val info = classifyGitHubAuthError(
            403,
            """{"message":"Resource not accessible by integration"}""",
            acceptedPermissionsHeader = "issues=write"
        )
        assertEquals(listOf(listOf("issues: write")), info.requiredPermissions)
        assertTrue(info.message.contains("GitHub says this needs: issues: write"))
        val metadataOnly = classifyGitHubAuthError(
            404,
            """{"message":"Not Found"}""",
            acceptedPermissionsHeader = "metadata=read"
        )
        assertTrue(metadataOnly.message.contains("metadata: read"))
        assertTrue(metadataOnly.message.contains("not installed"))
    }

    @Test fun accessControlUrlsAreRealGitHubSettingsPages() {
        assertEquals("https://github.com/settings/applications", GitHubAppConfig.authorizedAppsUrl)
        assertEquals("https://github.com/settings/tokens", GitHubAppConfig.personalAccessTokensUrl)
        assertEquals("https://github.com/settings/keys", GitHubAppConfig.sshAndGpgKeysUrl)
        assertEquals("https://github.com/settings/security", GitHubAppConfig.securitySettingsUrl)
        assertTrue(GitHubAppConfig.requiredPermissions.contains("contents:write"))
        assertTrue(GitHubAppConfig.requiredPermissions.contains("pull_requests:write"))
        assertFalse(GitHubAppConfig.requiredPermissions.any { it.contains("delete") })
    }

    @Test fun guestModeNeverAttachesSavedToken() {
        assertFalse(shouldAttachGitHubToken("api.github.com", isHttps = true, guestMode = true))
        assertTrue(shouldAttachGitHubToken("api.github.com", isHttps = true, guestMode = false))
        assertFalse(shouldAttachGitHubToken("api.github.com", isHttps = false, guestMode = false))
        assertFalse(shouldAttachGitHubToken("objects.githubusercontent.com", isHttps = true, guestMode = false))
    }
}
