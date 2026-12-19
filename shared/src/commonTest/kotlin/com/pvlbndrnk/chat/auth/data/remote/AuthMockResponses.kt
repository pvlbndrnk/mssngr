package com.pvlbndrnk.chat.auth.data.remote

import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf

private const val USER_JSON = """{"id":"42","username":"alice"}"""

internal fun MockRequestHandleScope.respondLogin(accessToken: String = "access"): HttpResponseData = respondCreated(
    """{"user":$USER_JSON,"accessToken":"$accessToken","refreshToken":"refresh","accessTokenExpiresInSeconds":900}""",
)

internal fun MockRequestHandleScope.respondRefresh(): HttpResponseData = respondCreated(
    """{"user":$USER_JSON,"token":"new-access","expiresIn":900}""",
)

private fun MockRequestHandleScope.respondCreated(json: String) = respond(
    json,
    HttpStatusCode.Created,
    headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()),
)
