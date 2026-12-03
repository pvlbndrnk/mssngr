package com.pvlbndrnk.chat.core.network

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger

data class NetworkConfig(
    val baseUrl: String,
    val engine: HttpClientEngineFactory<*>,
    val loggingConfig: LoggingConfig,
) {
    data class LoggingConfig(
        val logger: Logger,
        val logLevel: LogLevel,
    )
}
