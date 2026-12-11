package com.pvlbndrnk.chat.core.network

import io.ktor.client.HttpClientConfig

fun interface HttpClientConfigurer {
    fun configure(config: HttpClientConfig<*>)
}
