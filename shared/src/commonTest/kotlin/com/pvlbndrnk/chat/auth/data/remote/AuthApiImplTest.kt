package com.pvlbndrnk.chat.auth.data.remote

import com.pvlbndrnk.chat.auth.data.remote.model.LoginRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.LoginResponseDto
import com.pvlbndrnk.chat.auth.data.remote.model.TokenRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.TokenResponseDto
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
import io.ktor.serialization.JsonConvertException
import kotlinx.coroutines.test.runTest
import kotlinx.io.IOException
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull

class AuthApiImplTest {

    private val sessionManager = FakeSessionManager()

    private fun createClient(handler: MockRequestHandler): HttpClient = createHttpClient(
        NetworkConfig(
            baseUrl = Url("https://test/"),
            engine = MockEngine.config { addHandler(handler) },
            loggingConfig = NetworkConfig.LoggingConfig.create(Logger.EMPTY, isDebug = false),
        ),
        listOf(BearerAuthConfigurer(Url("https://test/"), sessionManager)),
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

    @Test
    fun login_201_returnsTokensAndUser() = runTest {
        val client = createClient { respondJson(LOGIN_JSON, HttpStatusCode.Created) }

        val result = AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))

        assertEquals(
            LoginResponseDto(
                user = UserResponseDto(id = "42", username = "alice"),
                accessToken = "access",
                refreshToken = "refresh",
                accessTokenExpiresInSeconds = 900,
            ),
            result,
        )
    }

    @Test
    fun login_401_throwsInvalidCredentials() = runTest {
        val client = createClient { respondError(HttpStatusCode.Unauthorized) }

        assertFailsWith<AuthException.InvalidCredentials> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "wrong"))
        }
    }

    @Test
    fun login_unexpectedStatus_throws() = runTest {
        val client = createClient { respondError(HttpStatusCode.InternalServerError) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))
        }
    }

    @Test
    fun login_sendsJsonPostToAuthLogin() = runTest {
        val client = createClient { respondJson(LOGIN_JSON, HttpStatusCode.Created) }

        AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))

        client.requests.single().assertJsonPost(
            path = "/auth/login",
            body = """{"username":"alice","password":"secret"}""",
        )
    }

    @Test
    fun login_200_throws() = runTest {
        val client = createClient { respondJson(LOGIN_JSON, HttpStatusCode.OK) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))
        }
    }

    @Test
    fun login_409_isNotMappedToDomainError() = runTest {
        val client = createClient { respondError(HttpStatusCode.Conflict) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))
        }
    }

    @Test
    fun login_201WithMissingField_throwsJsonConvertException() = runTest {
        val client = createClient {
            respondJson("""{"user":$USER_JSON,"accessToken":"access"}""", HttpStatusCode.Created)
        }

        assertFailsWith<JsonConvertException> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))
        }
    }

    @Test
    fun login_201WithNonJsonBody_throwsJsonConvertException() = runTest {
        val client = createClient { respondJson("<html>oops</html>", HttpStatusCode.Created) }

        assertFailsWith<JsonConvertException> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))
        }
    }

    @Test
    fun login_networkFailure_propagatesIOException() = runTest {
        val client = createClient { throw IOException("connection reset") }

        assertFailsWith<IOException> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))
        }
    }

    @Test
    fun login_401_isSentExactlyOnce() = runTest {
        val client = createClient { respondError(HttpStatusCode.Unauthorized) }

        assertFailsWith<AuthException.InvalidCredentials> {
            AuthApiImpl(client).login(LoginRequestDto("alice", "wrong"))
        }

        assertEquals(1, client.requests.size, "requests sent")
    }

    @Test
    fun login_ignoresUnknownFieldsInResponse() = runTest {
        val client = createClient {
            respondJson(
                """{"user":{"id":"42","username":"alice","avatarUrl":null},"accessToken":"access",""" +
                        """"refreshToken":"refresh","accessTokenExpiresInSeconds":900,"tokenType":"Bearer"}""",
                HttpStatusCode.Created,
            )
        }

        val result = AuthApiImpl(client).login(LoginRequestDto("alice", "secret"))

        assertEquals("access", result.accessToken)
    }

    @Test
    fun refresh_201_returnsNewAccessToken() = runTest {
        val client = createClient { respondJson(TOKEN_JSON, HttpStatusCode.Created) }

        val result = AuthApiImpl(client).refreshAccessToken(TokenRequestDto("refresh"))

        assertEquals(
            TokenResponseDto(
                user = UserResponseDto(id = "42", username = "alice"),
                token = "new-access",
                expiresIn = 900,
            ),
            result,
        )
    }

    @Test
    fun refresh_401_throwsInvalidToken() = runTest {
        val client = createClient { respondError(HttpStatusCode.Unauthorized) }

        assertFailsWith<AuthException.InvalidToken> {
            AuthApiImpl(client).refreshAccessToken(TokenRequestDto("expired"))
        }
    }

    @Test
    fun refresh_unexpectedStatus_throws() = runTest {
        val client = createClient { respondError(HttpStatusCode.InternalServerError) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).refreshAccessToken(TokenRequestDto("refresh"))
        }
    }

    @Test
    fun refresh_sendsJsonPostToAuthRefresh() = runTest {
        val client = createClient { respondJson(TOKEN_JSON, HttpStatusCode.Created) }

        AuthApiImpl(client).refreshAccessToken(TokenRequestDto("refresh"))

        client.requests.single().assertJsonPost(
            path = "/auth/refresh",
            body = """{"refreshToken":"refresh"}""",
        )
    }

    @Test
    fun refresh_200_throws() = runTest {
        val client = createClient { respondJson(TOKEN_JSON, HttpStatusCode.OK) }

        assertFailsWith<IllegalStateException> {
            AuthApiImpl(client).refreshAccessToken(TokenRequestDto("refresh"))
        }
    }

    @Test
    fun authRequests_doNotCarryAuthorization_evenWithActiveSession() = runTest {
        sessionManager.accessToken = "stale-access"
        sessionManager.refreshToken = "refresh"
        val client = createClient { respondError(HttpStatusCode.Unauthorized) }

        assertFailsWith<AuthException.InvalidCredentials> {
            AuthApiImpl(client).login(LoginRequestDto("bob", "secret"))
        }

        client.requests.forEach { request ->
            assertNull(request.headers[HttpHeaders.Authorization], "Authorization on ${request.url}")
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
        const val LOGIN_JSON =
            """{"user":$USER_JSON,"accessToken":"access","refreshToken":"refresh","accessTokenExpiresInSeconds":900}"""
        const val TOKEN_JSON = """{"user":$USER_JSON,"token":"new-access","expiresIn":900}"""
    }
}
