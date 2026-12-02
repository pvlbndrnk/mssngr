package com.pvlbndrnk.chat.core.network

import io.ktor.client.plugins.logging.ANDROID
import io.ktor.client.plugins.logging.Logger

actual val httpLogger: Logger = Logger.ANDROID