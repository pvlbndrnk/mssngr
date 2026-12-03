package com.pvlbndrnk.chat.core.network

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger

data class NetworkConfig(
    val baseUrl: String,
    val engine: HttpClientEngineFactory<*>,
    val loggingConfig: LoggingConfig,
) {
    class LoggingConfig private constructor(
        val logger: Logger,
        val logLevel: LogLevel,
    ) {
        companion object {
            fun create(logger: Logger, isDebug: Boolean) = LoggingConfig(
                logger = logger,
                logLevel = if (isDebug) LogLevel.HEADERS else LogLevel.NONE,
            )
        }
    }
}
