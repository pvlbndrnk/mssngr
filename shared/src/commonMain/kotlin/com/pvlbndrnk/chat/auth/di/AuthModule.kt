package com.pvlbndrnk.chat.auth.di

import com.pvlbndrnk.chat.auth.data.AuthRepositoryImpl
import com.pvlbndrnk.chat.auth.data.TokenProvider
import com.pvlbndrnk.chat.auth.data.remote.AuthApi
import com.pvlbndrnk.chat.auth.data.remote.AuthApiImpl
import com.pvlbndrnk.chat.auth.domain.AuthRepository
import com.pvlbndrnk.chat.auth.presentation.AuthViewModel
import com.pvlbndrnk.chat.core.network.createHttpClient
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.dsl.onClose

private val AuthHttpClient = named("authHttpClient")

val authModule = module {
    single(AuthHttpClient) { createHttpClient(config = get(), engine = get()) } onClose { it?.close() }
    single<AuthApi> { AuthApiImpl(get(AuthHttpClient)) }
    single { AuthRepositoryImpl(get(), get()) } binds arrayOf(AuthRepository::class, TokenProvider::class)

    viewModel { AuthViewModel(get()) }
}
