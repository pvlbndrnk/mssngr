package com.pvlbndrnk.chat.auth.data.remote

import com.pvlbndrnk.chat.auth.data.TokenProvider
import com.pvlbndrnk.chat.core.network.HttpClientConfigurer
import io.ktor.client.HttpClientConfig
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BearerTokens
import io.ktor.client.plugins.auth.providers.bearer
import io.ktor.http.DEFAULT_PORT
import io.ktor.http.Url

class BearerAuthConfigurer(
    private val baseUrl: Url,
    private val tokenProvider: TokenProvider,
) : HttpClientConfigurer {

    override fun configure(config: HttpClientConfig<*>) {
        config.install(Auth) {
            bearer {
                cacheTokens = false
                loadTokens { tokenProvider.accessToken?.let { BearerTokens(it, null) } }
                sendWithoutRequest { request ->
                    val port = request.url.port.takeUnless { it == DEFAULT_PORT }
                        ?: request.url.protocol.defaultPort
                    request.url.host == baseUrl.host && port == baseUrl.port
                }
                refreshTokens { tokenProvider.refresh()?.let { BearerTokens(it, null) } }
            }
        }
    }
}
