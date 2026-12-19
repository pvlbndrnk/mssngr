package com.pvlbndrnk.chat.di

import com.pvlbndrnk.chat.auth.data.FakeTokenStorage
import com.pvlbndrnk.chat.auth.data.local.TokenStorage
import com.pvlbndrnk.chat.auth.data.remote.AuthApi
import com.pvlbndrnk.chat.auth.data.remote.model.LoginRequestDto
import com.pvlbndrnk.chat.auth.data.remote.respondLogin
import com.pvlbndrnk.chat.auth.domain.AuthRepository
import com.pvlbndrnk.chat.core.network.NetworkConfig
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.engine.config
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respondOk
import io.ktor.client.plugins.auth.authProviders
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.get
import io.ktor.http.HttpHeaders
import io.ktor.http.Url
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import org.koin.dsl.koinApplication
import org.koin.dsl.module
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AppModuleGraphTest {

    private val networkConfig = NetworkConfig(
        baseUrl = Url("https://test/"),
        engineFactory = MockEngine.config {
            addHandler { request ->
                if (request.url.encodedPath == "/auth/login") respondLogin() else respondOk()
            }
        },
        loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
    )
    private val application = koinApplication {
        modules(
            appModule(networkConfig),
            module { single<TokenStorage> { FakeTokenStorage() } },
        )
    }
    private val koin = application.koin

    @Test
    fun defaultClient_hasBearerProvider_authApiClient_hasNone() = runTest {
        val client = koin.get<HttpClient>()
        assertEquals(1, client.authProviders.size)
        koin.get<AuthRepository>().login("alice", "secret")

        client.get("users/me")
        koin.get<AuthApi>().login(LoginRequestDto("alice", "secret"))

        val requests = (koin.get<HttpClientEngine>() as MockEngine).requestHistory
        assertEquals(
            listOf("/auth/login" to null, "/users/me" to "Bearer access", "/auth/login" to null),
            requests.map { it.url.encodedPath to it.headers[HttpHeaders.Authorization] },
        )
    }

    @Test
    fun closingKoin_closesEngine() {
        koin.get<HttpClient>()
        koin.get<AuthApi>()
        val engineJob = koin.get<HttpClientEngine>().coroutineContext.job
        assertFalse(engineJob.isCompleted)

        application.close()

        assertTrue(engineJob.isCompleted)
    }
}
