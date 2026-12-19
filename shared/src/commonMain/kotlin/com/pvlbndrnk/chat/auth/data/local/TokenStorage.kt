package com.pvlbndrnk.chat.auth.data.local

interface TokenStorage {
    suspend fun read(): String?
    suspend fun write(token: String)
    suspend fun clear()
}