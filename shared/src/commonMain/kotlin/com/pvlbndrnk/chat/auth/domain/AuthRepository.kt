package com.pvlbndrnk.chat.auth.domain

import kotlinx.coroutines.flow.StateFlow

interface AuthRepository {
    val authState: StateFlow<AuthState>

    suspend fun register(username: String, password: String)
    suspend fun login(username: String, password: String)
    suspend fun logout()
    suspend fun restore()
}
