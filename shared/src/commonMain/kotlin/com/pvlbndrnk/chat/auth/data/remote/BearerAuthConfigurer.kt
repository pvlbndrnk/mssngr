package com.pvlbndrnk.chat.auth.data.remote

import com.pvlbndrnk.chat.auth.data.remote.model.TokenRequestDto
import com.pvlbndrnk.chat.auth.data.remote.model.TokenResponseDto
import com.pvlbndrnk.chat.core.network.HttpClientConfigurer
import com.pvlbndrnk.chat.session.SessionManager
import io.ktor.client.HttpClientConfig
import io.ktor.client.call.body
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.DEFAULT_PORT
import io.ktor.http.HttpStatusCode
import io.ktor.http.Url
import io.ktor.http.contentType

class BearerAuthConfigurer(
    private val baseUrl: Url,
    private val sessionManager: SessionManager,
) : HttpClientConfigurer {

    override fun configure(config: HttpClientConfig<*>) {
        config.install(Auth) {
            bearer {
                cacheTokens = false
                loadTokens {
                    val accessToken = sessionManager.accessToken
                        ?: return@loadTokens null
                    val refreshToken = sessionManager.readRefreshToken()
                        ?: return@loadTokens null
                    BearerTokens(accessToken, refreshToken)
                }
                sendWithoutRequest { request ->
                    val port = request.url.port.takeUnless { it == DEFAULT_PORT }
                        ?: request.url.protocol.defaultPort
                    request.url.host == baseUrl.host && port == baseUrl.port
                }
                refreshTokens {
                    val refreshToken = sessionManager.readRefreshToken()
                        ?: return@refreshTokens null
                    val response = client.post("auth/refresh") {
                        markAsRefreshTokenRequest()
                        contentType(ContentType.Application.Json)
                        setBody(TokenRequestDto(refreshToken))
                    }
                    when (response.status) {
                        HttpStatusCode.Created -> {
                            val tokens = response.body<TokenResponseDto>()
                            sessionManager.setAccessToken(
                                user = tokens.user.toUser(),
                                accessToken = tokens.token,
                            )
                            BearerTokens(tokens.token, refreshToken)
                        }
                        HttpStatusCode.Unauthorized -> {
                            sessionManager.clearSession()
                            null
                        }
                        else -> error("Token refresh failed: HTTP ${response.status}")
                    }
                }
            }
        }
    }
}
