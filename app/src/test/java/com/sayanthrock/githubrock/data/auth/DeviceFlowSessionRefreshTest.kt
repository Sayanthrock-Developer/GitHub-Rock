package com.sayanthrock.githubrock.data.auth

import com.sayanthrock.githubrock.core.model.DeviceCodeResponse
import com.sayanthrock.githubrock.core.model.DeviceTokenResponse
import com.sayanthrock.githubrock.core.network.GitHubAuthApi
import com.sayanthrock.githubrock.core.security.KeystoreTokenStore
import com.sayanthrock.githubrock.core.security.KeystoreTokenStoreTest
import com.sayanthrock.githubrock.core.security.StoredTokens
import com.sayanthrock.githubrock.data.backend.BackendEndpointStore
import com.sayanthrock.githubrock.data.backend.BackendGateway
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response

class DeviceFlowSessionRefreshTest {
    private class FakeAuthApi(
        private val onRefresh: suspend (String, String, String) -> DeviceTokenResponse
    ) : GitHubAuthApi {
        override suspend fun requestDeviceCode(clientId: String, scope: String): DeviceCodeResponse =
            error("unused")

        override suspend fun requestToken(
            clientId: String,
            deviceCode: String,
            grantType: String
        ): DeviceTokenResponse = error("unused")

        override suspend fun refreshToken(
            clientId: String,
            grantType: String,
            refreshToken: String
        ): DeviceTokenResponse = onRefresh(clientId, grantType, refreshToken)
    }

    private fun createRepo(
        initialTokens: StoredTokens?,
        onRefresh: suspend (String, String, String) -> DeviceTokenResponse = { _, _, _ -> DeviceTokenResponse() }
    ): Pair<DeviceFlowAuthRepository, KeystoreTokenStore> {
        val tokenPrefs = KeystoreTokenStoreTest.FakeSharedPreferences()
        val tokenStore = KeystoreTokenStore(tokenPrefs, "")
        if (initialTokens != null) {
            tokenStore.addAccount(initialTokens, login = "alice")
        }
        val backendPrefs = KeystoreTokenStoreTest.FakeSharedPreferences()
        val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
        val client = OkHttpClient()
        val gateway = BackendGateway(json, client, BackendEndpointStore(backendPrefs))
        val validator = GitHubPersonalAccessTokenValidator(client)
        val repo = DeviceFlowAuthRepository(FakeAuthApi(onRefresh), tokenStore, gateway, validator)
        return repo to tokenStore
    }

    @Test
    fun freshTokenReturnsValidWithoutCallingRefresh() = runBlocking {
        var refreshCalls = 0
        val now = Instant.now().epochSecond
        val (repo, _) = createRepo(
            StoredTokens("access-1", "refresh-1", now + 3600, now + 86400)
        ) { _, _, _ ->
            refreshCalls++
            DeviceTokenResponse(accessToken = "access-2")
        }

        assertEquals(SessionRefreshResult.Valid, repo.ensureValidSession())
        assertEquals(0, refreshCalls)
    }

    @Test
    fun expiringTokenWithNetworkFailureReturnsTransientFailureAndPreservesSession() = runBlocking {
        val now = Instant.now().epochSecond
        val initial = StoredTokens("access-1", "refresh-1", now - 10, now + 86400)
        val (repo, store) = createRepo(initial) { _, _, _ ->
            throw IOException("offline")
        }

        assertEquals(SessionRefreshResult.TransientFailure, repo.ensureValidSession())
        assertNotNull(store.read())
        assertEquals("access-1", store.read()?.accessToken)
    }

    @Test
    fun expiringTokenWithServer503ReturnsTransientFailureAndPreservesSession() = runBlocking {
        val now = Instant.now().epochSecond
        val initial = StoredTokens("access-1", "refresh-1", now - 10, now + 86400)
        val (repo, store) = createRepo(initial) { _, _, _ ->
            throw HttpException(Response.error<String>(503, "unavailable".toResponseBody("text/plain".toMediaType())))
        }

        assertEquals(SessionRefreshResult.TransientFailure, repo.ensureValidSession())
        assertEquals("access-1", store.read()?.accessToken)
    }

    @Test
    fun expiringTokenRefreshesSuccessfullyAndUpdatesStore() = runBlocking {
        val now = Instant.now().epochSecond
        val initial = StoredTokens("access-1", "refresh-1", now - 10, now + 86400)
        val (repo, store) = createRepo(initial) { _, _, _ ->
            DeviceTokenResponse(accessToken = "access-2", refreshToken = "refresh-2", expiresIn = 28800)
        }

        assertEquals(SessionRefreshResult.Refreshed, repo.ensureValidSession())
        assertEquals("access-2", store.read()?.accessToken)
        assertEquals("refresh-2", store.read()?.refreshToken)
    }

    @Test
    fun rejectedRefreshTokenReturnsExpired() = runBlocking {
        val now = Instant.now().epochSecond
        val initial = StoredTokens("access-1", "refresh-1", now - 10, now + 86400)
        val (repo, _) = createRepo(initial) { _, _, _ ->
            DeviceTokenResponse(error = "bad_refresh_token")
        }

        assertEquals(SessionRefreshResult.Expired, repo.ensureValidSession())
    }
}
