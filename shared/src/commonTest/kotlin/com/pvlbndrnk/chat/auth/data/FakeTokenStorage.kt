package com.pvlbndrnk.chat.auth.data

import com.pvlbndrnk.chat.auth.data.local.TokenStorage

class FakeTokenStorage(var token: String? = null) : TokenStorage {

    var onClear: () -> Unit = {}
    var readCalls = 0
        private set

    override suspend fun read(): String? {
        readCalls++
        return token
    }

    override suspend fun write(token: String) {
        this.token = token
    }

    override suspend fun clear() {
        onClear()
        token = null
    }
}
