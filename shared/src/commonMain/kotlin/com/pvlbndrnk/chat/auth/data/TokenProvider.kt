package com.pvlbndrnk.chat.auth.data

interface TokenProvider {
    val accessToken: String?

    suspend fun refresh(): String?
}
