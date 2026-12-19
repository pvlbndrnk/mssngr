package com.pvlbndrnk.chat.core.network

import io.ktor.client.engine.darwin.Darwin
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.http.Url

fun networkConfig(baseUrl: String, isDebug: Boolean) = NetworkConfig(
    baseUrl = Url(baseUrl),
    engineFactory = Darwin,
    loggingConfig = NetworkConfig.LoggingConfig.create(
        logger = Logger.SIMPLE,
        isDebug = isDebug,
    ),
)
