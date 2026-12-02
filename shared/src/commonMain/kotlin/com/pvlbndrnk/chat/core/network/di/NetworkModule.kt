package com.pvlbndrnk.chat.core.network.di

import com.pvlbndrnk.chat.core.network.createHttpClient
import org.koin.dsl.module
import org.koin.dsl.onClose

fun networkModule(baseUrl: String) = module {
    single {
        createHttpClient(
            baseUrl = baseUrl,
            sessionManager = get(),
        )
    } onClose {
        it?.close()
    }
}