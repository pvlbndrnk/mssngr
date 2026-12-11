package com.pvlbndrnk.chat.core.network.di

import com.pvlbndrnk.chat.core.network.HttpClientConfigurer
import com.pvlbndrnk.chat.core.network.NetworkConfig
import com.pvlbndrnk.chat.core.network.createHttpClient
import org.koin.core.scope.Scope
import org.koin.dsl.module
import org.koin.dsl.onClose

fun networkModule(
    config: NetworkConfig,
    configurers: Scope.() -> List<HttpClientConfigurer>,
) = module {
    single {
        createHttpClient(config = config, configurers = configurers())
    } onClose { it?.close() }
}
