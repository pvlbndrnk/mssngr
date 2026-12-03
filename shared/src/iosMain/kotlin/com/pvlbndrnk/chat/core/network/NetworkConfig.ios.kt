package com.pvlbndrnk.chat.core.network

import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.SIMPLE

fun networkConfig(baseUrl: String) = NetworkConfig(
    baseUrl = baseUrl,
    engine = Darwin,
    loggingConfig = NetworkConfig.LoggingConfig(
        logger = Logger.SIMPLE,
        logLevel = LogLevel.ALL,
    ),
)