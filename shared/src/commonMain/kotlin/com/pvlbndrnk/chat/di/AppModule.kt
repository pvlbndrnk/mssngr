package com.pvlbndrnk.chat.di

import com.pvlbndrnk.chat.AppViewModel
import com.pvlbndrnk.chat.auth.di.authModule
import com.pvlbndrnk.chat.core.network.NetworkConfig
import com.pvlbndrnk.chat.core.network.di.networkModule
import com.pvlbndrnk.chat.data.remote.ChatSocketService
import com.pvlbndrnk.chat.data.remote.ChatSocketServiceImpl
import com.pvlbndrnk.chat.data.remote.MessageService
import com.pvlbndrnk.chat.data.remote.MessageServiceImpl
import com.pvlbndrnk.chat.presentation.chat.ChatViewModel
import com.pvlbndrnk.chat.session.di.sessionModule
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.module

fun appModule(networkConfig: NetworkConfig) = module {

    includes(authModule)
    includes(sessionModule)
    includes(networkModule(networkConfig))

    single<MessageService> {
        MessageServiceImpl(get())
    }

    single<ChatSocketService> {
        val baseUrl = networkConfig.baseUrl
        val webSocketBaseUrl = when {
            baseUrl.startsWith("https://") -> baseUrl.replaceFirst("https://", "wss://")
            baseUrl.startsWith("http://") -> baseUrl.replaceFirst("http://", "ws://")
            else -> error("Unsupported server URL: $baseUrl")
        }
        ChatSocketServiceImpl(get(), webSocketBaseUrl.trimEnd('/') + "/chat-socket")
    }

    viewModel { AppViewModel(get(), get()) }
    viewModel { ChatViewModel(get(), get()) }
}
