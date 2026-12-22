package com.pvlbndrnk.chat.auth.data.remote

import com.pvlbndrnk.chat.auth.data.AuthRepositoryImpl
import com.pvlbndrnk.chat.auth.data.FakeTokenStorage
import com.pvlbndrnk.chat.auth.domain.AuthState
import com.pvlbndrnk.chat.core.network.NetworkConfig
import com.pvlbndrnk.chat.core.network.createHttpClient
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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class AuthIntegrationTest {

    private class Setup(handler: MockRequestHandler) {
        private val engine = MockEngine(handler)
        private val config = NetworkConfig(
            baseUrl = Url("https://test/"),
            engineFactory = MockEngine,
            loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
        )
        val tokenStorage = FakeTokenStorage()
        val repository = AuthRepositoryImpl(AuthApiImpl(createHttpClient(config, engine)), tokenStorage)
        val client = createHttpClient(config, engine, listOf(BearerAuthConfigurer(config.baseUrl, repository)))

        fun requestsTo(path: String): List<HttpRequestData> =
            engine.requestHistory.filter { it.url.encodedPath == path }
    }

    private val HttpRequestData.authorization: String?
        get() = headers[HttpHeaders.Authorization]

    @Test
    fun parallel401_singleRefreshRequest_bothRetried() = runTest {
        val firstArrived = CompletableDeferred<Unit>()
        val secondArrived = CompletableDeferred<Unit>()
        val setup = Setup { request ->
            val path = request.url.encodedPath
            when {
                path == "/auth/login" -> respondLogin()
                path == "/auth/refresh" -> respondRefresh()
                request.headers[HttpHeaders.Authorization] == "Bearer new-access" -> respondOk()
                else -> {
                    val (own, other) =
                        if (path == "/first") firstArrived to secondArrived else secondArrived to firstArrived
                    own.complete(Unit)
                    other.await()
                    respondError(HttpStatusCode.Unauthorized)
                }
            }
        }
        setup.repository.login("alice", "secret")

        val responses = listOf(
            async { setup.client.get("first") },
            async { setup.client.get("second") },
        ).awaitAll()

        assertEquals(listOf(HttpStatusCode.OK, HttpStatusCode.OK), responses.map { it.status })
        assertEquals(1, setup.requestsTo("/auth/refresh").size, "refresh requests")
        listOf("/first", "/second").forEach { path ->
            assertEquals(
                listOf<String?>("Bearer access", "Bearer new-access"),
                setup.requestsTo(path).map { it.authorization },
            )
        }
        assertEquals("new-access", setup.repository.accessToken)
    }

    @Test
    fun refreshEndpoint401_noRecursiveRefresh_loggedOut() = runTest {
        val setup = Setup { request ->
            if (request.url.encodedPath == "/auth/login") respondLogin()
            else respondError(HttpStatusCode.Unauthorized)
        }
        setup.repository.login("alice", "secret")

        val response = setup.client.get("users/me")

        assertEquals(HttpStatusCode.Unauthorized, response.status)
        assertEquals(1, setup.requestsTo("/auth/refresh").size, "refresh requests")
        assertEquals(AuthState.LoggedOut, setup.repository.authState.value)
        assertNull(setup.tokenStorage.token)
    }

    @Test
    fun loginAfterFailedRestore_requestsCarryNewUserToken() = runTest {
        var loginToken = "first-user"
        val setup = Setup { request ->
            when (request.url.encodedPath) {
                "/auth/login" -> respondLogin(loginToken)
                "/auth/refresh" -> respondError(HttpStatusCode.Unauthorized)
                else -> respondOk()
            }
        }
        setup.repository.login("alice", "secret")
        setup.client.get("messages")
        setup.repository.restore()
        assertEquals(AuthState.LoggedOut, setup.repository.authState.value)

        loginToken = "second-user"
        setup.repository.login("bob", "secret")
        setup.client.get("messages")

        assertEquals(
            listOf<String?>("Bearer first-user", "Bearer second-user"),
            setup.requestsTo("/messages").map { it.authorization },
        )
    }

    @Test
    fun requestAfterLogout_carriesNoAuthorization() = runTest {
        val setup = Setup { request ->
            if (request.url.encodedPath == "/auth/login") respondLogin() else respondOk()
        }
        setup.repository.login("alice", "secret")
        setup.client.get("messages")

        setup.repository.logout()
        setup.client.get("messages")

        assertEquals(
            listOf("Bearer access", null),
            setup.requestsTo("/messages").map { it.authorization },
        )
    }

    @Test
    fun authEndpoints_carryNoAuthorization() = runTest {
        val setup = Setup { request ->
            when (request.url.encodedPath) {
                "/auth/login" -> respondLogin()
                "/auth/refresh" -> respondRefresh()
                else -> respondOk()
            }
        }
        setup.repository.login("alice", "secret")
        setup.repository.refresh()
        setup.repository.login("alice", "secret")
        setup.client.get("users/me")

        assertEquals("Bearer access", setup.requestsTo("/users/me").single().authorization)
        assertEquals(listOf<String?>(null, null), setup.requestsTo("/auth/login").map { it.authorization })
        assertNull(setup.requestsTo("/auth/refresh").single().authorization)
    }
}
