package com.pvlbndrnk.chat.core.network

import io.ktor.client.HttpClient
import io.ktor.client.engine.config
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respondError
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class HttpClientFactoryTest {

    private fun createClient(
        configurers: List<HttpClientConfigurer> = emptyList(),
        handler: MockRequestHandler = { respondOk() },
    ): HttpClient = createHttpClient(
        NetworkConfig(
            baseUrl = Url("https://test/"),
            engine = MockEngine.config { addHandler(handler) },
            loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
        ),
        configurers,
    )

    private val HttpClient.requests: List<HttpRequestData>
        get() = (engine as MockEngine).requestHistory

    @Test
    fun noConfigurers_doesNotCarryAuthorization() = runTest {
        val client = createClient { respondError(HttpStatusCode.Unauthorized) }

        val response = client.get("users/me")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertNull(client.requests.single().headers[HttpHeaders.Authorization])
    }

    @Test
    fun configurer_isApplied() = runTest {
        val configurer = HttpClientConfigurer { it.defaultRequest { headers.append("X-Test", "1") } }
        val client = createClient(configurers = listOf(configurer))

        client.get("users/me")

        assertEquals("1", client.requests.single().headers["X-Test"])
    }

    @Test
    fun noConfigurers_keepsBaseUrl() = runTest {
        val client = createClient()

        client.get("users/me")

        assertEquals("https://test/users/me", client.requests.single().url.toString())
    }
}
