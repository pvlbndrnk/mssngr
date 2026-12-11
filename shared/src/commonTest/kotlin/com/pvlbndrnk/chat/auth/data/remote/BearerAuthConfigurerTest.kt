package com.pvlbndrnk.chat.auth.data.remote

import com.pvlbndrnk.chat.core.network.NetworkConfig
import com.pvlbndrnk.chat.core.network.createHttpClient
import com.pvlbndrnk.chat.data.remote.ChatSocketServiceImpl
import com.pvlbndrnk.chat.session.FakeSessionManager
import com.pvlbndrnk.chat.session.SessionManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.config
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.get
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class BearerAuthConfigurerTest {

    private val sessionManager = FakeSessionManager(accessToken = "access", refreshToken = "refresh")

    private fun createClient(
        baseUrl: Url = BASE_URL,
        session: SessionManager = sessionManager,
        handler: MockRequestHandler = { request ->
            if (request.headers[HttpHeaders.Authorization] != null) respondOk()
            else respondError(HttpStatusCode.Unauthorized)
        },
    ): HttpClient = createHttpClient(
        NetworkConfig(
            baseUrl = baseUrl,
            engine = MockEngine.config { addHandler(handler) },
            loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
        ),
        listOf(BearerAuthConfigurer(baseUrl, session)),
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
    fun ownServer_expiredAccessToken_refreshesAndRetries() = runTest {
        val client = createClient { request ->
            when {
                request.url.encodedPath == "/auth/refresh" ->
                    respond(
                        TOKEN_JSON,
                        HttpStatusCode.Created,
                        headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
                    )
                request.headers[HttpHeaders.Authorization] == "Bearer new-access" -> respondOk()
                else -> respondError(HttpStatusCode.Unauthorized)
            }
        }

        val response = client.get("users/me")

        assertEquals(HttpStatusCode.OK, response.status)
        assertEquals(
            listOf(
                "/users/me" to "Bearer access",
                "/auth/refresh" to null,
                "/users/me" to "Bearer new-access",
            ),
            client.requests.map { it.url.encodedPath to it.headers[HttpHeaders.Authorization] },
        )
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
    fun noSession_doesNotCarryAuthorization() = runTest {
        val client = createClient(session = FakeSessionManager()) { respondOk() }

        client.get("users/me")

        assertNull(client.requests.single().headers[HttpHeaders.Authorization])
    }

    private companion object {
        val BASE_URL = Url("https://test/")
        val DEV_BASE_URL = Url("http://10.0.2.2:8080/")
        const val TOKEN_JSON = """{"user":{"id":"42","username":"alice"},"token":"new-access","expiresIn":900}"""
    }
}
