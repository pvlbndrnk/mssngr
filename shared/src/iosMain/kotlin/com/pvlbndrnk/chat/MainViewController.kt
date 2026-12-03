package com.pvlbndrnk.chat

import androidx.compose.ui.window.ComposeUIViewController
import com.pvlbndrnk.chat.core.network.networkConfig
import com.pvlbndrnk.chat.session.di.iosSessionModule

fun MainViewController() = ComposeUIViewController {
    App(
        additionalModules = listOf(iosSessionModule),
        networkConfig = networkConfig(
            baseUrl = "https://pvlbndrnk.duckdns.org/",
            isDebug = false,
        )
    )
}
