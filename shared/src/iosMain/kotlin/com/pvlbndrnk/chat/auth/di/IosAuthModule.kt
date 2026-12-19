package com.pvlbndrnk.chat.auth.di

import com.pvlbndrnk.chat.auth.data.local.IosTokenStorage
import com.pvlbndrnk.chat.auth.data.local.TokenStorage
import org.koin.dsl.module

val iosAuthModule = module {
    single<TokenStorage> { IosTokenStorage() }
}