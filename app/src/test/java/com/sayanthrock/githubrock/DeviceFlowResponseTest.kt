package com.sayanthrock.githubrock

import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.model.DeviceTokenResponse
import com.sayanthrock.githubrock.core.navigation.GitHubUrlPolicy
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceFlowResponseTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test fun decodesPendingResponseWithoutInventingToken() {
        val response = json.decodeFromString<DeviceTokenResponse>("""{"error":"authorization_pending","interval":5}""")
        assertEquals("authorization_pending", response.error)
        assertEquals(5, response.interval)
        assertNull(response.accessToken)
    }

    @Test fun decodesExpiringGitHubAppToken() {
        val response = json.decodeFromString<DeviceTokenResponse>(
            """{"access_token":"token","expires_in":28800,"refresh_token":"refresh","refresh_token_expires_in":15897600}"""
        )
        assertEquals("token", response.accessToken)
        assertEquals(28_800L, response.expiresIn)
        assertEquals("refresh", response.refreshToken)
    }

    @Test fun decodesErrorDescriptionAndSlowDownInterval() {
        val response = json.decodeFromString<DeviceTokenResponse>(
            """{"error":"slow_down","error_description":"Too many requests","interval":10}"""
        )
        assertEquals("slow_down", response.error)
        assertEquals("Too many requests", response.errorDescription)
        assertEquals(10, response.interval)
    }

    @Test fun directVerificationUriUsesCompleteUrlFromGitHub() {
        val response = json.decodeFromString<DeviceCodeResponse>(
            """{"device_code":"d","user_code":"ABCD-EFGH","verification_uri":"https://github.com/login/device","verification_uri_complete":"https://github.com/login/device?user_code=ABCD-EFGH","expires_in":900,"interval":5}"""
        )
        assertEquals("https://github.com/login/device?user_code=ABCD-EFGH", response.directVerificationUri)
    }

    @Test fun directVerificationUriPrefillsCodeWhenCompleteUrlMissing() {
        val response = DeviceCodeResponse("d", "ABCD-EFGH", "https://github.com/login/device", 900, 5)
        assertEquals("https://github.com/login/device?user_code=ABCD-EFGH", response.directVerificationUri)
    }

    @Test fun deviceVerificationUrlPolicyAcceptsOnlyGitHubDevicePage() {
        assertTrue(GitHubUrlPolicy.isGitHubDeviceVerificationUrl("https://github.com/login/device"))
        assertTrue(GitHubUrlPolicy.isGitHubDeviceVerificationUrl("https://github.com/login/device?user_code=ABCD-EFGH"))
        assertFalse(GitHubUrlPolicy.isGitHubDeviceVerificationUrl("https://github.com/login/device?next=/settings"))
        assertFalse(GitHubUrlPolicy.isGitHubDeviceVerificationUrl("https://evil.example/login/device?user_code=ABCD-EFGH"))
        assertFalse(GitHubUrlPolicy.isGitHubDeviceVerificationUrl("http://github.com/login/device"))
    }
}
