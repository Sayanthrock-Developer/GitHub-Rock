package com.sayanthrock.githubrock.data.backend

import org.junit.Assert.assertTrue
import org.junit.Test

class BackendGatewayOAuthTest {

    @Test
    fun `web oauth start url requests github account chooser`() {
        val url = webOAuthStartUrl(
            endpoint = "https://backend.example.com/",
            state = "state value",
            codeChallenge = "challenge-value"
        )
        assertTrue(url.startsWith("https://backend.example.com/v1/auth/github/start?"))
        assertTrue(url.contains("state=state+value"))
        assertTrue(url.contains("code_challenge=challenge-value"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("prompt=select_account"))
    }
}
