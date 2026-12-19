package com.pvlbndrnk.chat.core.network

import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.logging.ANDROID
import io.ktor.client.plugins.logging.Logger
import io.ktor.http.Url

fun networkConfig(baseUrl: String, isDebug: Boolean) = NetworkConfig(
    baseUrl = Url(baseUrl),
    engineFactory = OkHttp,
    loggingConfig = NetworkConfig.LoggingConfig.create(
        logger = Logger.ANDROID,
        isDebug = isDebug,
    ),
)
