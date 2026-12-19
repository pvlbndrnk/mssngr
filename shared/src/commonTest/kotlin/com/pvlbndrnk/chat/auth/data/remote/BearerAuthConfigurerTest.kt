package com.pvlbndrnk.chat.auth.data.remote

import com.pvlbndrnk.chat.auth.data.TokenProvider
import com.pvlbndrnk.chat.core.network.NetworkConfig
import com.pvlbndrnk.chat.core.network.createHttpClient
import com.pvlbndrnk.chat.data.remote.ChatSocketServiceImpl
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class BearerAuthConfigurerTest {

    private class FakeTokenProvider(
        accessToken: String?,
        private val onRefresh: () -> String? = { null },
    ) : TokenProvider {
        override var accessToken: String? = accessToken
            private set
        var refreshCalls = 0
            private set

        override suspend fun refresh(): String? {
            refreshCalls++
            accessToken = onRefresh()
            return accessToken
        }
    }

    private fun createClient(
        baseUrl: Url = BASE_URL,
        tokenProvider: TokenProvider = FakeTokenProvider("access"),
        handler: MockRequestHandler = { request ->
            if (request.headers[HttpHeaders.Authorization] != null) respondOk()
            else respondError(HttpStatusCode.Unauthorized)
        },
    ): HttpClient = createHttpClient(
        NetworkConfig(
            baseUrl = baseUrl,
            engineFactory = MockEngine,
            loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
        ),
        MockEngine(handler),
        listOf(BearerAuthConfigurer(baseUrl, tokenProvider)),
    )

    private val HttpClient.requests: List<HttpRequestData>
        get() = (engine as MockEngine).requestHistory

    @Test
    fun ownServer_arbitraryPath_carriesAccessTokenOnFirstRequest() = runTest {
        val client = createClient()

        client.get("users/me")

        val request = client.requests.single()
        assertEquals("Bearer access", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun ownServer_absoluteUrlWithoutPort_carriesAccessToken() = runTest {
        val client = createClient()

        client.get("https://test/chats")

        assertEquals("Bearer access", client.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun devServer_arbitraryPath_carriesAccessToken() = runTest {
        val client = createClient(baseUrl = DEV_BASE_URL)

        client.get("users/me")

        assertEquals("Bearer access", client.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun chatSocket_carriesAccessToken() = runTest {
        val client = createClient()

        ChatSocketServiceImpl(client, BASE_URL).initSession()

        val request = client.requests.single()
        assertEquals("wss://test/chat-socket", request.url.toString())
        assertEquals("Bearer access", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun devServer_chatSocket_carriesAccessToken() = runTest {
        val client = createClient(baseUrl = DEV_BASE_URL)

        ChatSocketServiceImpl(client, DEV_BASE_URL).initSession()

        val request = client.requests.single()
        assertEquals("ws://10.0.2.2:8080/chat-socket", request.url.toString())
        assertEquals("Bearer access", request.headers[HttpHeaders.Authorization])
    }

    @Test
    fun foreignHost_doesNotCarryAuthorization() = runTest {
        val client = createClient { respondOk() }

        client.get("https://other.example/x")

        assertNull(client.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun ownHostOnOtherPort_doesNotCarryAuthorization() = runTest {
        val client = createClient { respondOk() }

        client.get("https://test:8443/messages")

        assertNull(client.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun noAccessToken_doesNotCarryAuthorization() = runTest {
        val client = createClient(tokenProvider = FakeTokenProvider(accessToken = null)) { respondOk() }

        client.get("users/me")

        assertNull(client.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun expiredToken_refreshesOnce_retriesWithNewToken() = runTest {
        val tokenProvider = FakeTokenProvider("access", onRefresh = { "new-access" })
        val client = createClient(tokenProvider = tokenProvider) { request ->
            if (request.headers[HttpHeaders.Authorization] == "Bearer new-access") respondOk()
            else respondError(HttpStatusCode.Unauthorized)
        }

        val response = client.get("users/me")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(1, tokenProvider.refreshCalls)
        assertEquals(
            listOf("/users/me" to "Bearer access", "/users/me" to "Bearer new-access"),
            client.requests.map { it.url.encodedPath to it.headers[HttpHeaders.Authorization] },
        )
    }

    @Test
    fun refreshReturnsNull_callerGets401() = runTest {
        val tokenProvider = FakeTokenProvider("access", onRefresh = { null })
        val client = createClient(tokenProvider = tokenProvider) { respondError(HttpStatusCode.Unauthorized) }

        val response = client.get("users/me")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(1, tokenProvider.refreshCalls)
        assertEquals(1, client.requests.size, "requests sent")
    }

    @Test
    fun refreshThrows_exceptionReachesCaller() = runTest {
        val tokenProvider = FakeTokenProvider("access", onRefresh = { throw IOException("connection reset") })
        val client = createClient(tokenProvider = tokenProvider) { respondError(HttpStatusCode.Unauthorized) }

        assertFailsWith<IOException> { client.get("users/me") }
    }

    private companion object {
        val BASE_URL = Url("https://test/")
        val DEV_BASE_URL = Url("http://10.0.2.2:8080/")
    }
}
