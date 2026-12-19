package com.pvlbndrnk.chat

import androidx.compose.ui.window.ComposeUIViewController
import com.pvlbndrnk.chat.auth.di.iosAuthModule
import com.pvlbndrnk.chat.core.network.networkConfig

fun MainViewController(baseUrl: String, isDebug: Boolean) = ComposeUIViewController {
    App(
        additionalModules = listOf(iosAuthModule),
        networkConfig = networkConfig(baseUrl = baseUrl, isDebug = isDebug),
    )
}
