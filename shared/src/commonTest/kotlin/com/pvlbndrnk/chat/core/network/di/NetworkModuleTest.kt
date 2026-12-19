package com.pvlbndrnk.chat.core.network.di

import com.pvlbndrnk.chat.core.network.NetworkConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.config
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.http.Url
import kotlinx.coroutines.job
import org.koin.dsl.koinApplication
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertSame
import kotlin.test.assertTrue

class NetworkModuleTest {

    private val config = NetworkConfig(
        baseUrl = Url("https://test/"),
        engineFactory = MockEngine.config { addHandler { respondOk() } },
        loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
    )

    @Test
    fun closingKoin_closesSharedEngine() {
        val application = koinApplication {
            modules(networkModule(config) { emptyList() })
        }
        val engine = application.koin.get<HttpClientEngine>()
        assertSame(engine, application.koin.get<HttpClient>().engine)
        val engineJob = engine.coroutineContext.job
        assertFalse(engineJob.isCompleted)

        application.close()

        assertTrue(engineJob.isCompleted)
    }
}
