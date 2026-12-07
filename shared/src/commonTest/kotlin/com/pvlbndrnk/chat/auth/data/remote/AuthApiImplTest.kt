package com.pvlbndrnk.chat.auth.data.remote

import com.pvlbndrnk.chat.auth.data.remote.model.UserRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.UserResponseDto
import com.pvlbndrnk.chat.auth.domain.error.AuthException
import com.pvlbndrnk.chat.core.network.NetworkConfig
import com.pvlbndrnk.chat.core.network.createHttpClient
import com.pvlbndrnk.chat.session.FakeSessionManager
import io.ktor.client.HttpClient
import io.ktor.client.engine.config
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.MockRequestHandler
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.respondError
import io.ktor.client.plugins.logging.EMPTY
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.request.HttpRequestData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AuthApiImplTest {

    private val sessionManager = FakeSessionManager()

    private fun createClient(handler: MockRequestHandler): HttpClient = createHttpClient(
        NetworkConfig(
            baseUrl = Url("https://test/"),
            engine = MockEngine.config { addHandler(handler) },
            loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
        ),
        sessionManager,
    )

    private val HttpClient.requests: List<HttpRequestData>
        get() = (engine as MockEngine).requestHistory

    @Test
    fun register_201_returnsUser() = runTest {
        val client = createClient { respondJson(USER_JSON, HttpStatusCode.Created) }

        val result = AuthApiImpl(client).register(UserRequestDto("alice", "secret"))

        assertEquals(UserResponseDto(id = "42", username = "alice"), result)
    }

    @Test
    fun register_409_throwsUserAlreadyExists() = runTest {
        val client = createClient { respondError(HttpStatusCode.Conflict) }

        assertFailsWith<AuthException.UserAlreadyExists> {
            AuthApiImpl(client).register(UserRequestDto("alice", "secret"))
        }
    }

    @Test
    fun register_unexpectedStatus_throws() = runTest {
        val client = createClient { respondError(HttpStatusCode.InternalServerError) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).register(UserRequestDto("alice", "secret"))
        }
    }

    @Test
    fun register_sendsJsonPostToAuthRegister() = runTest {
        val client = createClient { respondJson(USER_JSON, HttpStatusCode.Created) }

        AuthApiImpl(client).register(UserRequestDto("alice", "secret"))

        client.requests.single().assertJsonPost(
            path = "/auth/register",
            body = """{"username":"alice","password":"secret"}""",
        )
    }

    @Test
    fun register_200_throws() = runTest {
        val client = createClient { respondJson(USER_JSON, HttpStatusCode.OK) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).register(UserRequestDto("alice", "secret"))
        }
    }

    @Test
    fun register_401_isNotMappedToDomainError() = runTest {
        val client = createClient { respondError(HttpStatusCode.Unauthorized) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).register(UserRequestDto("alice", "secret"))
        }
    }

    private fun MockRequestHandleScope.respondJson(json: String, status: HttpStatusCode) =
        respond(json, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))

    private fun HttpRequestData.assertJsonPost(path: String, body: String) {
        assertEquals(HttpMethod.Post, method)
        assertEquals(path, url.encodedPath)
        val content = this.body as TextContent
        assertEquals(ContentType.Application.Json, content.contentType)
        assertEquals(Json.parseToJsonElement(body), Json.parseToJsonElement(content.text))
    }

    private companion object {
        const val USER_JSON = """{"id":"42","username":"alice"}"""
    }
}
