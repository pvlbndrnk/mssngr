package com.pvlbndrnk.chat

import androidx.compose.ui.window.ComposeUIViewController
import com.pvlbndrnk.chat.core.network.networkConfig
import com.pvlbndrnk.chat.session.di.iosSessionModule

fun MainViewController(baseUrl: String, isDebug: Boolean) = ComposeUIViewController {
    App(
        additionalModules = listOf(iosSessionModule),
        networkConfig = networkConfig(baseUrl = baseUrl, isDebug = isDebug),
    )
}
