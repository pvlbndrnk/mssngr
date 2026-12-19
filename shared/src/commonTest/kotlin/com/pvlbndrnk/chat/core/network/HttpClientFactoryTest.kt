package com.pvlbndrnk.chat.core.network

import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.get
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class HttpClientFactoryTest {

    private val engine = MockEngine { respondOk() }
    private val config = NetworkConfig(
        baseUrl = Url("https://test/"),
        engineFactory = MockEngine,
        loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
    )
    private val headerConfigurer = HttpClientConfigurer {
        it.defaultRequest { headers.append("X-Test", "1") }
    }

    @Test
    fun configurer_isAppliedOnlyToItsClient() = runTest {
        val configured = createHttpClient(config, engine, listOf(headerConfigurer))
        val plain = createHttpClient(config, engine)

        configured.get("users/me")
        plain.get("users/me")

        assertEquals(listOf("1", null), engine.requestHistory.map { it.headers["X-Test"] })
    }

    @Test
    fun bothClients_resolveRelativePathAgainstBaseUrl() = runTest {
        val configured = createHttpClient(config, engine, listOf(headerConfigurer))
        val plain = createHttpClient(config, engine)

        configured.get("users/me")
        plain.get("users/me")

        assertEquals(
            listOf("https://test/users/me", "https://test/users/me"),
            engine.requestHistory.map { it.url.toString() },
        )
    }

    @Test
    fun closingClient_doesNotCloseSharedEngine() = runTest {
        val closed = createHttpClient(config, engine)
        val open = createHttpClient(config, engine)

        closed.close()

        assertEquals(HttpStatusCode.OK, open.get("users/me").status)
    }
}
