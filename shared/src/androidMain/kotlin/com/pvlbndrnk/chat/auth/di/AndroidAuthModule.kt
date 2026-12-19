package com.pvlbndrnk.chat.auth.di

import android.content.Context
import com.pvlbndrnk.chat.auth.data.local.AndroidTokenStorage
import com.pvlbndrnk.chat.auth.data.local.TokenStorage
import org.koin.dsl.module

fun androidAuthModule(context: Context) = module {
    val applicationContext = context.applicationContext
    single<TokenStorage> { AndroidTokenStorage(applicationContext) }
}