package com.sayanthrock.githubrock.core.network

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

class NetworkRetryInterceptorTest {
    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.close()
    }

    @Test
    fun retriesTransientServerFailureForGet() {
        server.enqueue(MockResponse.Builder().code(503).build())
        server.enqueue(MockResponse.Builder().code(200).body("ok").build())

        val client = OkHttpClient.Builder()
            .addInterceptor(NetworkRetryInterceptor(maxRetries = 1, retryDelayMillis = 1))
            .build()

        client.newCall(Request.Builder().url(server.url("/health")).get().build()).execute().use { response ->
            assertEquals(200, response.code)
        }
        assertEquals(2, server.requestCount)
    }

    @Test
    fun doesNotRetryPostAfterServerFailure() {
        server.enqueue(MockResponse.Builder().code(503).build())

        val client = OkHttpClient.Builder()
            .addInterceptor(NetworkRetryInterceptor(maxRetries = 2, retryDelayMillis = 1))
            .build()

        client.newCall(
            Request.Builder()
                .url(server.url("/write"))
                .post(ByteArray(0).toRequestBody(null))
                .build()
        ).execute().use { response ->
            assertEquals(503, response.code)
        }
        assertEquals(1, server.requestCount)
    }
}
