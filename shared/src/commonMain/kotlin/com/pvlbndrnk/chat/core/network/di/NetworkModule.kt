package com.pvlbndrnk.chat.core.network.di

import com.pvlbndrnk.chat.core.network.HttpClientConfigurer
import com.pvlbndrnk.chat.core.network.NetworkConfig
import com.pvlbndrnk.chat.core.network.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import org.koin.core.scope.Scope
import org.koin.dsl.module
import org.koin.dsl.onClose

fun networkModule(
    config: NetworkConfig,
    configurers: Scope.() -> List<HttpClientConfigurer>,
) = module {
    single { config }
    single<HttpClientEngine> { config.engineFactory.create() } onClose { it?.close() }
    single<HttpClient> {
        createHttpClient(config = config, engine = get(), configurers = configurers())
    } onClose { it?.close() }
}
