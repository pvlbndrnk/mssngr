package com.pvlbndrnk.chat.core.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.http.HttpHeaders
import io.ktor.http.takeFrom
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

fun createHttpClient(
    config: NetworkConfig,
    engine: HttpClientEngine,
    configurers: List<HttpClientConfigurer> = emptyList(),
): HttpClient =
    HttpClient(engine) {
        defaultRequest { url { takeFrom(config.baseUrl) } }
        installLogging(config.loggingConfig)
        installWebSockets()
        installContentNegotiation()
        configurers.forEach { it.configure(this) }
    }

private fun HttpClientConfig<*>.installLogging(loggingConfig: NetworkConfig.LoggingConfig) {
    install(Logging) {
        logger = loggingConfig.logger
        level = loggingConfig.logLevel
        sanitizeHeader { header ->
            header.equals(HttpHeaders.Authorization, ignoreCase = true)
        }
    }
}

private fun HttpClientConfig<*>.installWebSockets() = install(WebSockets)

private fun HttpClientConfig<*>.installContentNegotiation() = install(ContentNegotiation) {
    json(Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    })
}
